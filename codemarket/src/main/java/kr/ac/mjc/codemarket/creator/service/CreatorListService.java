package kr.ac.mjc.codemarket.creator.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.creator.dto.CreatorCard;
import kr.ac.mjc.codemarket.creator.dto.CreatorListView;
import kr.ac.mjc.codemarket.creator.dto.CreatorQuery;
import kr.ac.mjc.codemarket.creator.dto.PageLink;
import kr.ac.mjc.codemarket.creator.repository.CreatorProductRepository;
import kr.ac.mjc.codemarket.creator.repository.CreatorProductRepository.SellerRating;
import kr.ac.mjc.codemarket.creator.repository.CreatorRepository;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

/** 제작자 목록(O05). 누구나 본다. 활동 중인 판매자만 보이고, 평점은 공개 상품의 평점을 리뷰 수로 가중 평균한다. */
@Service
@Transactional(readOnly = true)
public class CreatorListService {

    static final int PER_PAGE = 12;
    private static final int PAGE_WINDOW = 5;

    private final CreatorRepository creators;
    private final CreatorProductRepository products;

    public CreatorListService(CreatorRepository creators, CreatorProductRepository products) {
        this.creators = creators;
        this.products = products;
    }

    public CreatorListView list(String q, String tech, boolean available, int page) {
        String keyword = blankToNull(q);
        String techFilter = blankToNull(tech);
        Page<SellerProfile> result = creators.search(keyword == null ? null : escapeLike(keyword), techFilter, available,
                PageRequest.of(Math.max(page, 1) - 1, PER_PAGE));
        // 페이지 번호가 너무 크면 마지막 페이지를 보여 준다.
        if (result.getContent().isEmpty() && result.getTotalPages() > 0 && page > result.getTotalPages()) {
            return list(q, tech, available, result.getTotalPages());
        }
        int current = result.getNumber() + 1;
        CreatorQuery query = new CreatorQuery(keyword, techFilter, available, current);

        List<Long> userIds = result.getContent().stream().map(p -> p.getUser().getId()).toList();
        Map<Long, SellerRating> ratings = userIds.isEmpty() ? Map.of()
                : products.findRatings(userIds).stream().collect(Collectors.toMap(SellerRating::getUserId, Function.identity()));
        List<CreatorCard> cards = result.getContent().stream().map(p -> card(p, ratings.get(p.getUser().getId()))).toList();

        int totalPages = Math.max(1, result.getTotalPages());
        List<PageLink> pages = new ArrayList<>();
        if (totalPages > 1) {
            int start = Math.max(1, Math.min(current - PAGE_WINDOW / 2, totalPages - PAGE_WINDOW + 1));
            int end = Math.min(totalPages, start + PAGE_WINDOW - 1);
            for (int n = start; n <= end; n++) {
                pages.add(new PageLink(n, url(query, n), n == current));
            }
        }
        return new CreatorListView(query, cards, result.getTotalElements(), creators.findTechOptions(), pages,
                current > 1 ? url(query, current - 1) : null, current < totalPages ? url(query, current + 1) : null);
    }

    private static CreatorCard card(SellerProfile profile, SellerRating rating) {
        User user = profile.getUser();
        long ratingCount = rating == null ? 0 : rating.getRatingCount().longValue();
        BigDecimal ratingAvg = ratingCount == 0 ? null
                : new BigDecimal(rating.getRatingSum().toString()).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
        return new CreatorCard(user.getId(), user.getNickname(), SellerCard.initialOf(user.getNickname()), profile.getHeadline(),
                List.copyOf(profile.getTechStack()), profile.isOutsourcingAvailable(), ratingAvg, ratingCount,
                rating == null ? 0 : rating.getProductCount().longValue());
    }

    /** 검색 조건을 유지한 목록 주소. 첫 페이지는 page를 붙이지 않는다. */
    static String url(CreatorQuery query, int page) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/creators");
        if (query.q() != null) {
            builder.queryParam("q", query.q());
        }
        if (query.tech() != null) {
            builder.queryParam("tech", query.tech());
        }
        if (query.available()) {
            builder.queryParam("available", true);
        }
        if (page > 1) {
            builder.queryParam("page", page);
        }
        return builder.encode().build().toUriString();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** 사용자가 쓴 %, _가 와일드카드로 쓰이지 않게 한다. 쿼리는 escape '!'를 쓴다. */
    static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
