package kr.ac.mjc.codemarket.ai.service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import kr.ac.mjc.codemarket.ai.dto.Recommendations;
import kr.ac.mjc.codemarket.ai.dto.Recommendations.CreatorPick;
import kr.ac.mjc.codemarket.ai.dto.Recommendations.ProductPick;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.service.SellerQueryService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 견적의 추천(스펙 7.4). MySQL에는 벡터 검색이 없으므로 임베딩 없이 카테고리와 기술 태그 일치로 고른다.
 * <ul>
 *   <li>상품: 공개 상품 중 카테고리가 같거나 태그가 겹치는 것을 평점순으로 3개.</li>
 *   <li>제작자: 외주를 받는 활동 중인 판매자 중 태그가 겹치는 사람을 평점순으로 3명. 모자라면 같은 카테고리 상품의 판매자로 채운다.
 *       탈퇴한 판매자와 외주를 받지 않는 판매자, 보는 사람 자신은 빠진다.</li>
 * </ul>
 * 저장된 견적을 다시 열 때마다 지금의 상품과 판매자로 다시 고른다.
 */
@Service
public class AiRecommendationService {

    public static final int LIMIT = 3;

    private final ProductRepository products;
    private final MarketQueryService market;
    private final SellerQueryService sellers;

    public AiRecommendationService(ProductRepository products, MarketQueryService market, SellerQueryService sellers) {
        this.products = products;
        this.market = market;
        this.sellers = sellers;
    }

    @Transactional(readOnly = true)
    public Recommendations recommend(ProductCategory category, List<String> tags, Long viewerId) {
        return new Recommendations(products(category, tags), creators(category, tags, viewerId));
    }

    private List<ProductPick> products(ProductCategory category, List<String> tags) {
        List<Product> found = products.findRecommended(category, tags, PageRequest.of(0, LIMIT));
        List<ProductCard> cards = market.cards(found);
        return IntStream.range(0, found.size())
                .mapToObj(i -> new ProductPick(cards.get(i), reason(found.get(i).getCategory() == category ? category : null,
                        matched(found.get(i).getTechStack(), tags))))
                .toList();
    }

    private List<CreatorPick> creators(ProductCategory category, List<String> tags, Long viewerId) {
        List<Long> excluded = new ArrayList<>();
        if (viewerId != null) {
            excluded.add(viewerId);
        }
        List<CreatorPick> picks = new ArrayList<>();
        for (SellerCard card : sellers.recommendedByTags(tags, excluded, LIMIT)) {
            picks.add(new CreatorPick(card, reason(null, matched(card.techStack(), tags))));
            excluded.add(card.userId());
        }
        for (SellerCard card : sellers.recommendedByCategory(category, excluded, LIMIT - picks.size())) {
            picks.add(new CreatorPick(card, reason(category, List.of())));
        }
        return List.copyOf(picks);
    }

    /** 상품이나 판매자의 기술 중 견적 태그와 겹치는 것(대소문자 무시). 이름은 상품·판매자가 쓴 그대로 보인다. */
    private static List<String> matched(List<String> techStack, List<String> tags) {
        return techStack.stream().filter(tech -> tags.stream().anyMatch(tech::equalsIgnoreCase)).toList();
    }

    private static String reason(ProductCategory category, List<String> matchedTags) {
        List<String> parts = new ArrayList<>();
        if (category != null) {
            parts.add("카테고리 일치: " + category.getLabel());
        }
        if (!matchedTags.isEmpty()) {
            parts.add("태그 일치: " + String.join(", ", matchedTags));
        }
        return String.join(" · ", parts);
    }
}
