package kr.ac.mjc.codemarket.issue.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository.SellerIssueNumbers;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository.SellerResponseNumbers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판매자의 이슈 대응 지표. M02 판매자 카드, M03 상품 머리, O01 프로필이 쓰고, 팀원 2의 대시보드도 이 메서드로 읽는다.
 * 이슈 응답률 = 등록 후 72시간 안에 판매자가 답한 이슈 수 ÷ (판매자가 답했거나 등록 후 72시간이 지난 이슈 수)(스펙 7.3).
 * "답했다"는 판매자의 첫 댓글이다. 상태 변경만으로는 답한 것으로 세지 않는다.
 */
@Service
public class IssueStatsService {

    static final Duration RESPONSE_WINDOW = Duration.ofHours(72);
    static final Duration RESOLVE_PERIOD = Duration.ofDays(90);
    private static final BigDecimal SECONDS_PER_DAY = BigDecimal.valueOf(Duration.ofDays(1).toSeconds());

    private final IssueRepository issues;
    private final Clock clock;

    public IssueStatsService(IssueRepository issues, Clock clock) {
        this.issues = issues;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public IssueStats forSeller(long sellerId) {
        LocalDateTime now = LocalDateTime.now(clock);
        SellerIssueNumbers numbers = issues.sellerNumbers(sellerId, RESPONSE_WINDOW.toSeconds(), now.minus(RESPONSE_WINDOW),
                now.minus(RESOLVE_PERIOD), IssueLabels.OPEN_STATUSES);
        long answered = count(numbers.getAnswered());
        long eligible = count(numbers.getEligible());
        Integer rate = eligible == 0 ? null : (int) (answered * 100 / eligible);
        BigDecimal days = numbers.getAvgResolveSeconds() == null ? null
                : new BigDecimal(numbers.getAvgResolveSeconds().toString()).divide(SECONDS_PER_DAY, 1, RoundingMode.HALF_UP);
        return new IssueStats(rate, answered, eligible, days, count(numbers.getOpenCount()));
    }

    /**
     * 여러 판매자의 72시간 응답률(%, 버림)을 한 번의 쿼리로. 홈의 "외주 가능한 인기 제작자" 카드가 쓴다.
     * forSeller(id).responseRate()와 같은 값이고, 집계할 이슈가 없는 판매자는 결과에 없다.
     */
    @Transactional(readOnly = true)
    public Map<Long, Integer> responseRates(Collection<Long> sellerIds) {
        if (sellerIds.isEmpty()) {
            return Map.of();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, Integer> rates = new HashMap<>();
        for (SellerResponseNumbers numbers : issues.sellerResponseNumbers(sellerIds, RESPONSE_WINDOW.toSeconds(), now.minus(RESPONSE_WINDOW))) {
            long eligible = count(numbers.getEligible());
            if (eligible > 0) {
                rates.put(numbers.getSellerId(), (int) (count(numbers.getAnswered()) * 100 / eligible));
            }
        }
        return rates;
    }

    /**
     * 상품의 열린 이슈 수. M02와 M03의 이슈 탭에 쓴다. 비공개 이슈는 seeAll(판매자, 관리자)이거나 보는 사람이 쓴 것만 센다.
     * 비회원은 viewerId가 null이다.
     */
    @Transactional(readOnly = true)
    public long openCount(long productId, Long viewerId, boolean seeAll) {
        return issues.countVisible(productId, IssueLabels.OPEN_STATUSES, seeAll, viewerId == null ? -1 : viewerId);
    }

    private static long count(Number value) {
        return value == null ? 0 : value.longValue();
    }
}
