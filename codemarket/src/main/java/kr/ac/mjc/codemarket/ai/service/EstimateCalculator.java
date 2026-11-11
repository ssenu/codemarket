package kr.ac.mjc.codemarket.ai.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.ai.model.DeveloperLevel;
import kr.ac.mjc.codemarket.ai.model.Difficulty;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 견적 금액과 기간 계산(스펙 7.4). AI는 기능과 난이도만 정하고, 돈과 기간은 서버가 이 클래스로 계산한다.
 * <ul>
 *   <li>총 작업 시간 = 기능별 난이도 시간의 합(아주 쉬움 2, 하 4, 중 8, 상 24시간이 기본).</li>
 *   <li>개발자 수준(대학생·초급, 중급, 전문)마다 기본 금액 = 총 시간 × 시급(12,000 / 25,000 / 45,000원이 기본).</li>
 *   <li>최소 금액 = 기본 금액 × 0.8을 1만 원 단위로 내림. 최대 금액 = 기본 금액 × 1.2를 1만 원 단위로 올림.</li>
 *   <li>기간 = 총 시간 ÷ 8(하루)을 올림한 일수. 주 단위 범위는 총 시간 ÷ 40에 0.8과 1.2를 곱해 각각 올림.</li>
 *   <li>추천 수준: 상 기능이 3개 이상이거나 320시간 이상이면 전문, 상이 1개 이상이거나 160시간 이상이면 중급, 그 밖은 대학생·초급.</li>
 *   <li>비용 비중 = 기능 시간 ÷ 총 시간. 화면에 보이는 정수 퍼센트로 반올림한다.</li>
 * </ul>
 * 예: 18시간이면 초급 17만~26만 원, 중급 36만~54만 원, 전문 64만~98만 원, 기간 약 3일.
 * 저장되는 금액 범위(AiEstimate.minPrice·maxPrice)와 외주 요청서에 미리 채우는 예산은 추천 수준의 범위다.
 */
@Component
public class EstimateCalculator {

    private static final BigDecimal LOW_RATE = new BigDecimal("0.8");
    private static final BigDecimal HIGH_RATE = new BigDecimal("1.2");
    private static final BigDecimal PRICE_UNIT = BigDecimal.valueOf(10_000);
    private static final BigDecimal HOURS_PER_DAY = BigDecimal.valueOf(8);
    private static final BigDecimal HOURS_PER_WEEK = BigDecimal.valueOf(40);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int EXPERT_HIGH_COUNT = 3;
    private static final int EXPERT_HOURS = 320;
    private static final int INTERMEDIATE_HIGH_COUNT = 1;
    private static final int INTERMEDIATE_HOURS = 160;

    /** 한 수준의 금액 범위. hourlyRate는 계산에 쓴 시급이다. */
    public record LevelPrice(DeveloperLevel level, long hourlyRate, long minPrice, long maxPrice) {
    }

    /**
     * 계산 결과. levels는 초급, 중급, 전문 순서이고 shares는 입력한 기능 순서대로의 비용 비중(%)이다.
     * basePrice, minPrice, maxPrice는 추천 수준(recommended)의 값이다.
     */
    public record Estimate(int totalHours, int workDays, long basePrice, long minPrice, long maxPrice, int minWeeks, int maxWeeks,
            DeveloperLevel recommended, List<LevelPrice> levels, List<Integer> shares) {
    }

    private final Map<DeveloperLevel, Long> hourlyRates = new EnumMap<>(DeveloperLevel.class);
    private final Map<Difficulty, Integer> hours = new EnumMap<>(Difficulty.class);

    @Autowired
    public EstimateCalculator(AppProperties properties) {
        this(properties.ai());
    }

    public EstimateCalculator(AppProperties.Ai ai) {
        AppProperties.Ai.Hours h = ai.hours();
        AppProperties.Ai.HourlyRate r = ai.hourlyRate();
        if (h.trivial() <= 0 || h.low() <= 0 || h.medium() <= 0 || h.high() <= 0
                || r.beginner() <= 0 || r.intermediate() <= 0 || r.expert() <= 0) {
            throw new IllegalStateException("app.ai.hours와 app.ai.hourly-rate는 0보다 커야 합니다.");
        }
        hours.put(Difficulty.TRIVIAL, h.trivial());
        hours.put(Difficulty.LOW, h.low());
        hours.put(Difficulty.MEDIUM, h.medium());
        hours.put(Difficulty.HIGH, h.high());
        hourlyRates.put(DeveloperLevel.BEGINNER, r.beginner());
        hourlyRates.put(DeveloperLevel.INTERMEDIATE, r.intermediate());
        hourlyRates.put(DeveloperLevel.EXPERT, r.expert());
    }

    public long hourlyRate(DeveloperLevel level) {
        return hourlyRates.get(level);
    }

    public int hours(Difficulty difficulty) {
        return hours.get(difficulty);
    }

    public Estimate calculate(List<Difficulty> difficulties) {
        if (difficulties.isEmpty()) {
            throw new IllegalArgumentException("기능이 하나 이상 있어야 계산할 수 있습니다.");
        }
        int totalHours = difficulties.stream().mapToInt(this::hours).sum();
        BigDecimal total = BigDecimal.valueOf(totalHours);
        long highCount = difficulties.stream().filter(d -> d == Difficulty.HIGH).count();
        DeveloperLevel recommended = recommend(highCount, totalHours);

        List<LevelPrice> levels = List.of(DeveloperLevel.values()).stream().map(level -> {
            BigDecimal base = total.multiply(BigDecimal.valueOf(hourlyRate(level)));
            return new LevelPrice(level, hourlyRate(level), min(base), max(base));
        }).toList();
        LevelPrice picked = levels.stream().filter(l -> l.level() == recommended).findFirst().orElseThrow();

        int workDays = total.divide(HOURS_PER_DAY, 0, RoundingMode.CEILING).intValueExact();
        int minWeeks = total.multiply(LOW_RATE).divide(HOURS_PER_WEEK, 0, RoundingMode.CEILING).intValueExact();
        int maxWeeks = total.multiply(HIGH_RATE).divide(HOURS_PER_WEEK, 0, RoundingMode.CEILING).intValueExact();
        List<Integer> shares = difficulties.stream()
                .map(d -> BigDecimal.valueOf(hours(d)).multiply(HUNDRED).divide(total, 0, RoundingMode.HALF_UP).intValueExact())
                .toList();
        long base = total.multiply(BigDecimal.valueOf(hourlyRate(recommended))).longValueExact();
        return new Estimate(totalHours, workDays, base, picked.minPrice(), picked.maxPrice(), minWeeks, maxWeeks,
                recommended, levels, shares);
    }

    private static DeveloperLevel recommend(long highCount, int totalHours) {
        if (highCount >= EXPERT_HIGH_COUNT || totalHours >= EXPERT_HOURS) {
            return DeveloperLevel.EXPERT;
        }
        if (highCount >= INTERMEDIATE_HIGH_COUNT || totalHours >= INTERMEDIATE_HOURS) {
            return DeveloperLevel.INTERMEDIATE;
        }
        return DeveloperLevel.BEGINNER;
    }

    private static long min(BigDecimal base) {
        return base.multiply(LOW_RATE).divide(PRICE_UNIT, 0, RoundingMode.FLOOR).multiply(PRICE_UNIT).longValueExact();
    }

    private static long max(BigDecimal base) {
        return base.multiply(HIGH_RATE).divide(PRICE_UNIT, 0, RoundingMode.CEILING).multiply(PRICE_UNIT).longValueExact();
    }
}
