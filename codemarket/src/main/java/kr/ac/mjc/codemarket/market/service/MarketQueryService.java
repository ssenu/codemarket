package kr.ac.mjc.codemarket.market.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.market.dto.MarketPage;
import kr.ac.mjc.codemarket.market.dto.MarketQuery;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductSearch;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공개 상품 목록. 홈과 마켓 화면이 쓴다. */
@Service
public class MarketQueryService {

    private static final int POPULAR_TECH = 10;

    private final ProductRepository products;
    private final ProductVersionRepository versions;
    private final LicenseTierRepository tiers;
    private final Clock clock;

    public MarketQueryService(ProductRepository products, ProductVersionRepository versions, LicenseTierRepository tiers, Clock clock) {
        this.products = products;
        this.versions = versions;
        this.tiers = tiers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MarketPage search(MarketQuery query) {
        Page<Product> page = products.findAll(ProductSearch.matching(query),
                PageRequest.of(query.page() - 1, MarketQuery.PAGE_SIZE, query.sort().getSort()));
        List<String> popularTech = products.countByTech(ProductStatus.PUBLISHED, PageRequest.of(0, POPULAR_TECH)).stream()
                .map(ProductRepository.TechCount::getTech).toList();
        return MarketPage.of(query, cards(page.getContent()), page.getTotalElements(), page.getTotalPages(), categoryCounts(), popularTech);
    }

    /** 홈의 카테고리 칸. */
    @Transactional(readOnly = true)
    public List<MarketPage.FacetOption> categories() {
        return MarketPage.categoryOptions(categoryCounts(), List.of());
    }

    /** 최근 7일 판매가 많은 공개 상품. */
    @Transactional(readOnly = true)
    public List<ProductCard> popularThisWeek(int limit) {
        LocalDateTime since = LocalDateTime.now(clock).minusDays(7);
        return cards(products.findPopularSince(List.of(OrderStatus.PAID, OrderStatus.CONFIRMED), since, PageRequest.of(0, limit)));
    }

    /** 카드에 필요한 최신 버전과 판매 중인 등급 수를 상품마다 한 번씩이 아니라 한 번에 읽는다. */
    @Transactional(readOnly = true)
    public List<ProductCard> cards(List<Product> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Product::getId).toList();
        Map<Long, String> latest = versions.findLatestApprovedByProductIds(ids).stream()
                .collect(Collectors.toMap(v -> v.getProduct().getId(), ProductVersion::getVersion));
        Map<Long, Long> tierCounts = tiers.countActiveByProductIds(ids).stream()
                .collect(Collectors.toMap(LicenseTierRepository.ProductTierCount::getProductId, LicenseTierRepository.ProductTierCount::getCount));
        return list.stream().map(product -> card(product, latest.get(product.getId()), tierCounts.getOrDefault(product.getId(), 0L))).toList();
    }

    private ProductCard card(Product product, String latestVersion, long activeTiers) {
        String meta = product.getSeller().getNickname() + (latestVersion == null ? "" : " · v" + latestVersion);
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        return new ProductCard(product.getId(), product.getTitle(), ProductOptions.typeLabel(product.getType()),
                product.getType() == ProductType.EXECUTABLE, meta, thumbUrl, "th-" + (product.getId() % 6 + 1),
                ProductOptions.categoryIcon(product.getCategory()), product.getRatingAvg(), product.getRatingCount(),
                product.getMinPrice(), activeTiers > 1);
    }

    private Map<ProductCategory, Long> categoryCounts() {
        Map<ProductCategory, Long> counts = new EnumMap<>(ProductCategory.class);
        products.countByCategory(ProductStatus.PUBLISHED).forEach(c -> counts.put(c.getCategory(), c.getCount()));
        return counts;
    }
}
