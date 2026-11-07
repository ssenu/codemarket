package kr.ac.mjc.codemarket.ai.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.ai.model.Difficulty;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 견적 금액과 기간 계산(스펙 7.4). AI는 기능과 난이도만 정하고, 돈과 기간은 서버가 이 클래스로 계산한다.
 * <ul>
 *   <li>총 공수 = 기능별 난이도 공수의 합. 기본 금액 = 총 공수 × 1일 단가.</li>
 *   <li>최소 금액 = 기본 금액 × 0.8을 10만 원 단위로 내림. 최대 금액 = 기본 금액 × 1.4를 10만 원 단위로 올림.</li>
 *   <li>기간 = 총 공수 ÷ 5에 0.8과 1.4를 곱해 각각 주 단위로 올림.</li>
 *   <li>비용 비중 = 기능 공수 ÷ 총 공수. 화면에 보이는 정수 퍼센트로 반올림한다.</li>
 * </ul>
 * 예: 공수 24일, 단가 30만 원이면 기본 720만 원, 범위 570만~1,010만 원, 기간 4~7주.
 */
@Component
public class EstimateCalculator {

    private static final BigDecimal LOW_RATE = new BigDecimal("0.8");
    private static final BigDecimal HIGH_RATE = new BigDecimal("1.4");
    private static final BigDecimal PRICE_UNIT = BigDecimal.valueOf(100_000);
    private static final BigDecimal DAYS_PER_WEEK = BigDecimal.valueOf(5);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** 계산 결과. shares는 입력한 기능 순서대로의 비용 비중(%)이다. */
    public record Estimate(int totalDays, long basePrice, long minPrice, long maxPrice, int minWeeks, int maxWeeks,
            List<Integer> shares) {
    }

    private final long dayRate;
    private final Map<Difficulty, Integer> days = new EnumMap<>(Difficulty.class);

    @Autowired
    public EstimateCalculator(AppProperties properties) {
        this(properties.ai());
    }

    public EstimateCalculator(AppProperties.Ai ai) {
        if (ai.dayRate() <= 0 || ai.days().low() <= 0 || ai.days().medium() <= 0 || ai.days().high() <= 0) {
            throw new IllegalStateException("app.ai.day-rate와 app.ai.days는 0보다 커야 합니다.");
        }
        this.dayRate = ai.dayRate();
        days.put(Difficulty.LOW, ai.days().low());
        days.put(Difficulty.MEDIUM, ai.days().medium());
        days.put(Difficulty.HIGH, ai.days().high());
    }

    public long dayRate() {
        return dayRate;
    }

    public int days(Difficulty difficulty) {
        return days.get(difficulty);
    }

    public Estimate calculate(List<Difficulty> difficulties) {
        if (difficulties.isEmpty()) {
            throw new IllegalArgumentException("기능이 하나 이상 있어야 계산할 수 있습니다.");
        }
        int totalDays = difficulties.stream().mapToInt(this::days).sum();
        BigDecimal total = BigDecimal.valueOf(totalDays);
        BigDecimal base = total.multiply(BigDecimal.valueOf(dayRate));
        long minPrice = base.multiply(LOW_RATE).divide(PRICE_UNIT, 0, RoundingMode.FLOOR).multiply(PRICE_UNIT).longValueExact();
        long maxPrice = base.multiply(HIGH_RATE).divide(PRICE_UNIT, 0, RoundingMode.CEILING).multiply(PRICE_UNIT).longValueExact();
        int minWeeks = total.multiply(LOW_RATE).divide(DAYS_PER_WEEK, 0, RoundingMode.CEILING).intValueExact();
        int maxWeeks = total.multiply(HIGH_RATE).divide(DAYS_PER_WEEK, 0, RoundingMode.CEILING).intValueExact();
        List<Integer> shares = difficulties.stream()
                .map(d -> BigDecimal.valueOf(days(d)).multiply(HUNDRED).divide(total, 0, RoundingMode.HALF_UP).intValueExact())
                .toList();
        return new Estimate(totalDays, base.longValueExact(), minPrice, maxPrice, minWeeks, maxWeeks, shares);
    }
}
