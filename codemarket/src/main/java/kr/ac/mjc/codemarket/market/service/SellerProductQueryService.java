package kr.ac.mjc.codemarket.market.service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.dto.ProductForm;
import kr.ac.mjc.codemarket.market.dto.ProductForm.Choice;
import kr.ac.mjc.codemarket.market.dto.ProductForm.Screenshot;
import kr.ac.mjc.codemarket.market.dto.ProductForm.TierGroup;
import kr.ac.mjc.codemarket.market.dto.ProductForm.TierRow;
import kr.ac.mjc.codemarket.market.dto.ProductForm.VersionRow;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.dto.SellerProductPage;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 판매자 화면(P04, P02)에 보여 줄 값. 판매자 본인의 상품만 읽는다. */
@Service
public class SellerProductQueryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final AppProperties properties;

    public SellerProductQueryService(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            AppProperties properties) {
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public SellerProductPage list(long sellerId, String status) {
        ProductStatus filter = parseStatus(status);
        List<Product> mine = new ArrayList<>(products.findBySellerIdAndStatusIn(sellerId, EnumSet.allOf(ProductStatus.class)));
        mine.sort(Comparator.comparing(Product::getId).reversed());

        List<SellerProductPage.StatusTab> tabs = new ArrayList<>();
        tabs.add(new SellerProductPage.StatusTab("", "전체", mine.size(), filter == null));
        for (ProductStatus value : ProductStatus.values()) {
            long count = mine.stream().filter(p -> p.getStatus() == value).count();
            tabs.add(new SellerProductPage.StatusTab(value.name(), ProductOptions.statusLabel(value), count, value == filter));
        }
        List<SellerProductPage.Row> rows = mine.stream()
                .filter(p -> filter == null || p.getStatus() == filter)
                .map(this::row)
                .toList();
        return new SellerProductPage(filter == null ? "" : filter.name(), tabs, rows);
    }

    private SellerProductPage.Row row(Product p) {
        ProductStatus status = p.getStatus();
        return new SellerProductPage.Row(p.getId(), p.getTitle(), ProductOptions.typeLabel(p.getType()), p.getType() == ProductType.EXECUTABLE,
                p.getMinPrice(), p.getSalesCount(), status.name(), ProductOptions.statusLabel(status), p.getRejectReason(),
                status != ProductStatus.IN_REVIEW, status == ProductStatus.DRAFT, status == ProductStatus.PUBLISHED, status == ProductStatus.HIDDEN);
    }

    /** 새 상품 화면. 실행파일이 기본이다. */
    public ProductForm newForm() {
        List<TierGroup> groups = new ArrayList<>();
        for (ProductType type : ProductType.values()) {
            groups.add(tierGroup(type, List.of(), type == ProductType.EXECUTABLE));
        }
        return new ProductForm(null, null, null, null, true, ProductType.EXECUTABLE.name(), ProductCategory.AUTOMATION.name(),
                "", "", "", "", List.of(), categories(ProductCategory.AUTOMATION), operatingSystems(List.of()), List.of(), groups,
                List.of(), feePercent());
    }

    @Transactional(readOnly = true)
    public ProductForm editForm(long productId, long sellerId) {
        Product product = products.findById(productId)
                .filter(p -> p.isOwnedBy(sellerId))
                .orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
        List<Screenshot> shots = product.getScreenshotFileIds().stream().map(id -> new Screenshot(id, "/files/" + id)).toList();
        List<VersionRow> versionRows = versions.findByProductIdOrderByIdDesc(productId).stream()
                .map(v -> new VersionRow(v.getVersion(), v.getCreatedAt().format(DATE), v.getChangelog(), v.getFile().getOriginalName(), !v.isApproved()))
                .toList();
        ProductStatus status = product.getStatus();
        return new ProductForm(product.getId(), status.name(), ProductOptions.statusLabel(status), product.getRejectReason(),
                status != ProductStatus.IN_REVIEW, product.getType().name(), product.getCategory().name(), product.getTitle(),
                product.getSummary(), product.getDescription(), product.getDemoUrl() == null ? "" : product.getDemoUrl(), shots,
                categories(product.getCategory()), operatingSystems(product.getOperatingSystems()), List.copyOf(product.getTechStack()),
                List.of(tierGroup(product.getType(), tiers.findByProductId(productId), true)), versionRows, feePercent());
    }

    /** 고를 수 있는 등급과 이미 있는 등급을 합친다. 화면에 없는 기기 수로 만든 등급도 빠뜨리지 않는다. */
    private TierGroup tierGroup(ProductType type, List<LicenseTier> existing, boolean visible) {
        List<TierRow> rows = new ArrayList<>();
        for (ProductOptions.TierOption option : ProductOptions.tiersFor(type)) {
            LicenseTier match = existing.stream()
                    .filter(t -> t.getTier() == option.tier() && Objects.equals(t.getDeviceLimit(), option.deviceLimit()))
                    .findFirst().orElse(null);
            rows.add(new TierRow(option.tier().name(), option.deviceLimit(), option.label(), option.description(),
                    match != null && match.isActive(), match == null ? null : match.getPrice()));
        }
        for (LicenseTier tier : existing) {
            boolean listed = ProductOptions.tiersFor(type).stream()
                    .anyMatch(o -> o.tier() == tier.getTier() && Objects.equals(o.deviceLimit(), tier.getDeviceLimit()));
            if (!listed) {
                rows.add(new TierRow(tier.getTier().name(), tier.getDeviceLimit(), ProductOptions.tierLabel(tier.getTier(), tier.getDeviceLimit()),
                        ProductOptions.tierDescription(tier.getTier(), tier.getDeviceLimit()), tier.isActive(), tier.getPrice()));
            }
        }
        return new TierGroup(type.name(), ProductOptions.typeLabel(type), visible, rows);
    }

    private static List<Choice> categories(ProductCategory selected) {
        List<Choice> choices = new ArrayList<>();
        for (ProductCategory category : ProductCategory.values()) {
            choices.add(new Choice(category.name(), category.getLabel(), category == selected));
        }
        return choices;
    }

    private static List<Choice> operatingSystems(List<String> selected) {
        return ProductOptions.OPERATING_SYSTEMS.stream().map(os -> new Choice(os, os, selected.contains(os))).toList();
    }

    private String feePercent() {
        return properties.fee().market().multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString();
    }

    private static ProductStatus parseStatus(String status) {
        for (ProductStatus value : ProductStatus.values()) {
            if (value.name().equals(status)) {
                return value;
            }
        }
        return null;
    }
}
