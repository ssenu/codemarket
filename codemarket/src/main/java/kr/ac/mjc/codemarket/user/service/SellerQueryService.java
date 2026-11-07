package kr.ac.mjc.codemarket.user.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository.SellerStats;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SellerQueryService {

    /** JPQL의 not in에 빈 목록을 넘기지 않도록 쓰는, 있을 수 없는 회원 id. */
    private static final List<Long> NOBODY = List.of(-1L);

    private final SellerProfileRepository sellers;

    public SellerQueryService(SellerProfileRepository sellers) {
        this.sellers = sellers;
    }

    /** 외주를 받는 인기 판매자. 홈 화면에 쓴다. */
    @Transactional(readOnly = true)
    public List<SellerCard> popular(int limit) {
        return cards(sellers.findPopularOutsourcingSellers(PageRequest.of(0, limit)));
    }

    /**
     * AI 견적의 추천 제작자: 기술 태그가 겹치는, 외주를 받는 판매자를 평점순으로(스펙 7.4). 탈퇴한 판매자는 회원 상태로,
     * 외주를 받지 않는 판매자는 외주 가능 여부로 빠진다(스펙 6.4). excludedUserIds(보는 사람 자신, 이미 고른 사람)는 뺀다.
     */
    @Transactional(readOnly = true)
    public List<SellerCard> recommendedByTags(Collection<String> tags, Collection<Long> excludedUserIds, int limit) {
        if (tags.isEmpty() || limit <= 0) {
            return List.of();
        }
        return cards(sellers.findRecommendedByTags(tags, excludedOrNobody(excludedUserIds), PageRequest.of(0, limit)));
    }

    /** 태그로 다 채우지 못했을 때: 그 카테고리의 공개 상품을 파는, 외주를 받는 판매자를 평점순으로. */
    @Transactional(readOnly = true)
    public List<SellerCard> recommendedByCategory(ProductCategory category, Collection<Long> excludedUserIds, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return cards(sellers.findRecommendedByCategory(category, excludedOrNobody(excludedUserIds), PageRequest.of(0, limit)));
    }

    private List<SellerCard> cards(List<SellerStats> stats) {
        if (stats.isEmpty()) {
            return List.of();
        }
        Map<Long, SellerProfile> profiles = sellers.findByUserIdIn(stats.stream().map(SellerStats::getUserId).toList()).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity()));
        return stats.stream().map(s -> card(profiles.get(s.getUserId()), s)).toList();
    }

    private SellerCard card(SellerProfile profile, SellerStats stats) {
        long ratingCount = stats.getRatingCount().longValue();
        BigDecimal ratingAvg = ratingCount == 0 ? null
                : new BigDecimal(stats.getRatingSum().toString()).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
        String nickname = profile.getUser().getNickname();
        return new SellerCard(profile.getUser().getId(), nickname, SellerCard.initialOf(nickname), profile.getHeadline(),
                List.copyOf(profile.getTechStack()), stats.getProductCount().longValue(), stats.getSalesCount().longValue(), ratingAvg);
    }

    private static Collection<Long> excludedOrNobody(Collection<Long> excludedUserIds) {
        return excludedUserIds.isEmpty() ? NOBODY : excludedUserIds;
    }
}
