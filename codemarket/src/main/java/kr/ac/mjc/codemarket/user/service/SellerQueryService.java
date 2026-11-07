package kr.ac.mjc.codemarket.user.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository.SellerStats;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SellerQueryService {

    private final SellerProfileRepository sellers;

    public SellerQueryService(SellerProfileRepository sellers) {
        this.sellers = sellers;
    }

    /** 외주를 받는 인기 판매자. 홈 화면에 쓴다. */
    @Transactional(readOnly = true)
    public List<SellerCard> popular(int limit) {
        List<SellerStats> stats = sellers.findPopularOutsourcingSellers(PageRequest.of(0, limit));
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
}
