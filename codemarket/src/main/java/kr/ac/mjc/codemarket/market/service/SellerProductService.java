package kr.ac.mjc.codemarket.market.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.TierRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionCreated;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판매자의 상품 등록, 수정, 새 버전, 심사 요청, 숨기기, 다시 공개.
 * 남의 상품은 존재 여부를 숨기도록 404로 응답한다.
 */
@Service
public class SellerProductService {

    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final StoredFileRepository files;
    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final AppProperties properties;
    private final ProductVersionApprover versionApprover;
    private final Clock clock;

    public SellerProductService(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, UserRepository users, SellerProfileRepository sellers, AppProperties properties,
            ProductVersionApprover versionApprover, Clock clock) {
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.files = files;
        this.users = users;
        this.sellers = sellers;
        this.properties = properties;
        this.versionApprover = versionApprover;
        this.clock = clock;
    }

    @Transactional
    public long create(long sellerId, ProductRequest request) {
        // 세션의 권한이 아니라 DB로 확인한다. 다른 브라우저에서 판매자로 등록한 직후에도 등록할 수 있다.
        if (!sellers.existsByUserId(sellerId)) {
            throw BusinessException.forbidden("판매자로 등록한 뒤 상품을 올릴 수 있습니다.");
        }
        if (request.type() == null) {
            throw BusinessException.badRequest("상품 유형을 선택해 주세요.");
        }
        Product product = new Product(users.getReferenceById(sellerId), request.type(), request.category(),
                request.title(), request.summary(), request.description());
        applyDetails(product, request, sellerId);
        products.save(product);
        syncTiers(product, request.tiers());
        return product.getId();
    }

    /** 심사 중이면 409. 반려 상품은 임시 저장으로, 공개·숨김 상품은 재심사로 돌아간다. */
    @Transactional
    public void update(long productId, long sellerId, ProductRequest request) {
        Product product = ownProduct(productId, sellerId);
        if (request.type() != null && request.type() != product.getType()) {
            throw BusinessException.badRequest("상품 유형은 바꿀 수 없습니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        product.markEdited(autoApprove(), now);
        applyDetails(product, request, sellerId);
        syncTiers(product, request.tiers());
        // 자동 승인으로 바로 공개되면 심사를 기다리던 버전도 함께 승인된다.
        versionApprover.approvePendingIfPublished(product, now);
    }

    @Transactional
    public VersionCreated addVersion(long productId, long sellerId, VersionRequest request) {
        Product product = ownProduct(productId, sellerId);
        StoredFile file = files.findById(request.fileId())
                .filter(f -> f.getOwner().getId() == sellerId)
                .filter(f -> !f.isPublicFile())
                .orElseThrow(() -> BusinessException.badRequest("상품 파일을 다시 올려 주세요."));
        if (versions.existsByProductIdAndVersion(productId, request.version())) {
            throw BusinessException.conflict("이미 올린 버전입니다: " + request.version());
        }
        LocalDateTime now = LocalDateTime.now(clock);
        product.markEdited(autoApprove(), now);
        ProductVersion version = versions.save(new ProductVersion(product, request.version(), request.changelog(), file));
        versionApprover.approvePendingIfPublished(product, now);
        return new VersionCreated(version.getId(), version.getVersion());
    }

    @Transactional
    public void submit(long productId, long sellerId) {
        Product product = ownProduct(productId, sellerId);
        if (product.getStatus() == ProductStatus.DRAFT) {
            if (product.getScreenshotFileIds().isEmpty()) {
                throw BusinessException.badRequest("스크린샷을 1장 이상 올려 주세요.");
            }
            if (tiers.findByProductId(productId).stream().noneMatch(LicenseTier::isActive)) {
                throw BusinessException.badRequest("판매할 라이선스를 하나 이상 정해 주세요.");
            }
            if (versions.countByProductId(productId) == 0) {
                throw BusinessException.badRequest("상품 파일을 올려 주세요.");
            }
        }
        LocalDateTime now = LocalDateTime.now(clock);
        product.submit(autoApprove(), now);
        versionApprover.approvePendingIfPublished(product, now);
    }

    @Transactional
    public void hide(long productId, long sellerId) {
        ownProduct(productId, sellerId).hide();
    }

    @Transactional
    public void publish(long productId, long sellerId) {
        Product product = ownProduct(productId, sellerId);
        product.publish();
        versionApprover.approvePendingIfPublished(product, LocalDateTime.now(clock));
    }

    private Product ownProduct(long productId, long sellerId) {
        return products.findById(productId)
                .filter(product -> product.isOwnedBy(sellerId))
                .orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
    }

    private void applyDetails(Product product, ProductRequest request, long sellerId) {
        for (String os : request.operatingSystems()) {
            if (!ProductOptions.OPERATING_SYSTEMS.contains(os)) {
                throw BusinessException.badRequest("지원하지 않는 OS입니다: " + os);
            }
        }
        product.updateDetails(request.category(), request.title(), request.summary(), request.description(), request.demoUrl(),
                ownScreenshots(request.screenshotFileIds(), sellerId), request.operatingSystems(), request.techStack());
    }

    /** 스크린샷은 본인이 올린 공개 이미지여야 한다. stored_file에는 용도 컬럼이 없어 소유자, 공개 여부, 형식으로 확인한다. */
    private List<Long> ownScreenshots(List<Long> ids, long sellerId) {
        if (new HashSet<>(ids).size() != ids.size()) {
            throw BusinessException.badRequest("같은 스크린샷이 두 번 들어 있습니다.");
        }
        Map<Long, StoredFile> found = files.findAllById(ids).stream().collect(Collectors.toMap(StoredFile::getId, Function.identity()));
        for (Long id : ids) {
            StoredFile file = found.get(id);
            if (file == null || file.getOwner().getId() != sellerId || !file.isPublicFile() || !file.getContentType().startsWith("image/")) {
                throw BusinessException.badRequest("스크린샷을 다시 올려 주세요.");
            }
        }
        return ids;
    }

    /** 요청에 없는 등급은 지우지 않고 비활성화한다. 주문이 등급을 참조하므로 판매된 등급도 안전하다. */
    private void syncTiers(Product product, List<TierRequest> requested) {
        Set<String> seen = new HashSet<>();
        for (TierRequest tier : requested) {
            if (tier.tier() != LicenseTierType.KEY && tier.deviceLimit() != null) {
                throw BusinessException.badRequest("개인용·상업용·확장 라이선스에는 기기 수를 정하지 않습니다.");
            }
            if (!seen.add(tier.tier() + ":" + tier.deviceLimit())) {
                throw BusinessException.badRequest("같은 라이선스가 두 번 들어 있습니다.");
            }
        }
        List<LicenseTier> existing = tiers.findByProductId(product.getId());
        for (LicenseTier tier : existing) {
            Optional<TierRequest> match = requested.stream()
                    .filter(r -> r.tier() == tier.getTier() && Objects.equals(r.deviceLimit(), tier.getDeviceLimit()))
                    .findFirst();
            if (match.isPresent()) {
                tier.changePrice(match.get().price());
                tier.activate();
            } else {
                tier.deactivate();
            }
        }
        for (TierRequest request : requested) {
            boolean exists = existing.stream()
                    .anyMatch(t -> t.getTier() == request.tier() && Objects.equals(t.getDeviceLimit(), request.deviceLimit()));
            if (!exists) {
                tiers.save(new LicenseTier(product, request.tier(), request.price(), request.deviceLimit()));
            }
        }
        product.updateMinPrice(requested.stream().mapToLong(TierRequest::price).min().orElseThrow());
    }

    private boolean autoApprove() {
        return properties.product().autoApprove();
    }
}
