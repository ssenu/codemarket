package kr.ac.mjc.codemarket.market.service;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.dto.ProductDetail;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductDetailService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ProductRepository products;
    private final ProductVersionRepository versions;
    private final LicenseTierRepository tiers;
    private final SellerProfileRepository sellers;
    private final OrderQueryService orderQueries;
    private final MarketQueryService market;
    private final MarkdownRenderer markdown;
    private final IssueStatsService issueStats;

    public ProductDetailService(ProductRepository products, ProductVersionRepository versions, LicenseTierRepository tiers,
            SellerProfileRepository sellers, OrderQueryService orderQueries, MarketQueryService market, MarkdownRenderer markdown,
            IssueStatsService issueStats) {
        this.products = products;
        this.versions = versions;
        this.tiers = tiers;
        this.sellers = sellers;
        this.orderQueries = orderQueries;
        this.market = market;
        this.markdown = markdown;
        this.issueStats = issueStats;
    }

    /** 공개 상품은 누구나, 공개되지 않은 상품은 판매자와 관리자만 본다. 그 밖에는 있는지조차 알리지 않는다(404). */
    @Transactional(readOnly = true)
    public ProductDetail detail(long productId, Long viewerId, boolean admin) {
        Product product = products.findById(productId).orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
        boolean owner = viewerId != null && product.isOwnedBy(viewerId);
        boolean published = product.getStatus() == ProductStatus.PUBLISHED;
        if (!published && !owner && !admin) {
            throw BusinessException.notFound("상품을 찾을 수 없습니다.");
        }

        // 심사 전 버전은 판매자와 관리자에게만 보인다. 최신 버전은 누구에게나 승인된 것 중에서 고른다.
        List<ProductVersion> versionList = versions.findByProductIdOrderByIdDesc(productId).stream()
                .filter(v -> v.isApproved() || owner || admin).toList();
        ProductVersion latest = versionList.stream().filter(ProductVersion::isApproved).findFirst().orElse(null);
        List<ProductDetail.Tier> tierList = tiers.findByProductId(productId).stream()
                .filter(LicenseTier::isActive)
                .sorted(Comparator.comparingLong(LicenseTier::getPrice))
                .map(t -> new ProductDetail.Tier(t.getId(), ProductOptions.tierLabel(t.getTier(), t.getDeviceLimit()),
                        ProductOptions.tierDescription(t.getTier(), t.getDeviceLimit()), t.getPrice()))
                .toList();

        User seller = product.getSeller();
        String headline = sellers.findByUserId(seller.getId()).map(SellerProfile::getHeadline).orElse("");
        ProductDetail.Seller sellerCard = new ProductDetail.Seller(seller.getId(), seller.getNickname(), SellerCard.initialOf(seller.getNickname()),
                headline, products.countBySellerIdAndStatus(seller.getId(), ProductStatus.PUBLISHED), seller.isActive(),
                issueStats.forSeller(seller.getId()));

        boolean purchased = viewerId != null && orderQueries.hasPurchased(viewerId, productId);
        List<String> shots = product.getScreenshotFileIds().stream().map(id -> "/files/" + id).toList();
        String updated = (latest != null ? latest.getCreatedAt() : product.getUpdatedAt()).format(DATE);

        return new ProductDetail(product.getId(), product.getTitle(), product.getSummary(), ProductOptions.typeLabel(product.getType()),
                product.getType() == ProductType.EXECUTABLE, product.getCategory().name(), product.getCategory().getLabel(),
                product.getStatus().name(), ProductOptions.statusLabel(product.getStatus()), published,
                latest == null ? null : latest.getVersion(), product.getRatingAvg(), product.getRatingCount(), product.getSalesCount(),
                updated, shots, ProductOptions.categoryIcon(product.getCategory()), "th-" + (product.getId() % 6 + 1),
                markdown.render(product.getDescription()), List.copyOf(product.getOperatingSystems()), List.copyOf(product.getTechStack()),
                product.getDemoUrl(), latest == null ? null : fileSize(latest.getFile().getSizeBytes()),
                versionList.stream().map(v -> new ProductDetail.Version(v.getId(), v.getVersion(), v.getCreatedAt().format(DATE), v.getChangelog(), !v.isApproved())).toList(),
                tierList, sellerCard, ProductDetail.buyState(owner, viewerId != null, purchased, published, !tierList.isEmpty()),
                owner || admin, related(product), issueStats.openCount(productId, viewerId, owner || admin));
    }

    private List<ProductCard> related(Product product) {
        return market.cards(products.findTop4ByStatusAndCategoryAndIdNotOrderBySalesCountDescIdDesc(
                ProductStatus.PUBLISHED, product.getCategory(), product.getId()));
    }

    static String fileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + "B";
        }
        if (bytes < 1024 * 1024) {
            return "%.1fKB".formatted(bytes / 1024.0);
        }
        return "%.1fMB".formatted(bytes / (1024.0 * 1024));
    }
}
