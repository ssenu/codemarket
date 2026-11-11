package kr.ac.mjc.codemarket.ai;

import static kr.ac.mjc.codemarket.ai.model.Difficulty.HIGH;
import static kr.ac.mjc.codemarket.ai.model.Difficulty.LOW;
import static kr.ac.mjc.codemarket.ai.model.Difficulty.MEDIUM;
import static kr.ac.mjc.codemarket.ai.model.Difficulty.TRIVIAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Collections;
import java.util.List;
import kr.ac.mjc.codemarket.ai.model.DeveloperLevel;
import kr.ac.mjc.codemarket.ai.service.EstimateCalculator;
import kr.ac.mjc.codemarket.ai.service.EstimateCalculator.Estimate;
import kr.ac.mjc.codemarket.ai.service.EstimateCalculator.LevelPrice;
import kr.ac.mjc.codemarket.ai.service.SampleEstimate;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import org.junit.jupiter.api.Test;

/** 시간 기준 금액·기간 계산. 기본 설정은 아주 쉬움 2 · 하 4 · 중 8 · 상 24시간, 시급 12,000 / 25,000 / 45,000원이다. */
class EstimateCalculatorTest {

    private static AppProperties.Ai ai(int trivial, int low, int medium, int high, long beginner, long intermediate, long expert) {
        return new AppProperties.Ai("", "claude-sonnet-5-5", new AppProperties.Ai.HourlyRate(beginner, intermediate, expert),
                new AppProperties.Ai.Hours(trivial, low, medium, high), new AppProperties.Ai.DailyLimit(3, 20, 300), 4);
    }

    private final EstimateCalculator calculator = new EstimateCalculator(ai(2, 4, 8, 24, 12_000, 25_000, 45_000));

    private static LevelPrice level(Estimate estimate, DeveloperLevel level) {
        return estimate.levels().stream().filter(l -> l.level() == level).findFirst().orElseThrow();
    }

    @Test
    void briefExampleOf18HoursGivesThreeLevelRanges() {
        Estimate estimate = calculator.calculate(List.of(TRIVIAL, LOW, LOW, MEDIUM));

        assertThat(estimate.totalHours()).isEqualTo(18);
        assertThat(estimate.levels()).extracting(LevelPrice::level)
                .containsExactly(DeveloperLevel.BEGINNER, DeveloperLevel.INTERMEDIATE, DeveloperLevel.EXPERT);
        // 시급 x 18시간 = 216,000 / 450,000 / 810,000원. x0.8은 1만 원 단위로 내림, x1.2는 올림.
        assertThat(level(estimate, DeveloperLevel.BEGINNER)).isEqualTo(new LevelPrice(DeveloperLevel.BEGINNER, 12_000, 170_000, 260_000));
        assertThat(level(estimate, DeveloperLevel.INTERMEDIATE)).isEqualTo(new LevelPrice(DeveloperLevel.INTERMEDIATE, 25_000, 360_000, 540_000));
        assertThat(level(estimate, DeveloperLevel.EXPERT)).isEqualTo(new LevelPrice(DeveloperLevel.EXPERT, 45_000, 640_000, 980_000));
        assertThat(estimate.shares()).containsExactly(11, 22, 22, 44);
    }

    @Test
    void durationIsHoursOverEightPerDayAndFortyPerWeek() {
        Estimate small = calculator.calculate(List.of(TRIVIAL, LOW, LOW, MEDIUM));
        assertThat(small.workDays()).isEqualTo(3);
        assertThat(small.minWeeks()).isEqualTo(1);
        assertThat(small.maxWeeks()).isEqualTo(1);

        Estimate big = calculator.calculate(List.of(HIGH, HIGH, HIGH));
        assertThat(big.totalHours()).isEqualTo(72);
        assertThat(big.workDays()).isEqualTo(9);
        assertThat(big.minWeeks()).isEqualTo(2);
        assertThat(big.maxWeeks()).isEqualTo(3);
    }

    @Test
    void storedRangeIsTheRecommendedLevelsRange() {
        Estimate beginnerSize = calculator.calculate(List.of(TRIVIAL, LOW, LOW, MEDIUM));
        assertThat(beginnerSize.recommended()).isEqualTo(DeveloperLevel.BEGINNER);
        assertThat(beginnerSize.minPrice()).isEqualTo(170_000);
        assertThat(beginnerSize.maxPrice()).isEqualTo(260_000);
        assertThat(beginnerSize.basePrice()).isEqualTo(216_000);

        Estimate intermediate = calculator.calculate(List.of(HIGH, MEDIUM));
        assertThat(intermediate.recommended()).isEqualTo(DeveloperLevel.INTERMEDIATE);
        assertThat(intermediate.basePrice()).isEqualTo(32 * 25_000);
        assertThat(intermediate.minPrice()).isEqualTo(level(intermediate, DeveloperLevel.INTERMEDIATE).minPrice());
        assertThat(intermediate.maxPrice()).isEqualTo(level(intermediate, DeveloperLevel.INTERMEDIATE).maxPrice());
    }

    @Test
    void recommendedLevelBoundariesByHighCountAndTotalHours() {
        // HIGH 0 / 1 / 2 / 3개
        assertThat(calculator.calculate(List.of(LOW)).recommended()).isEqualTo(DeveloperLevel.BEGINNER);
        assertThat(calculator.calculate(Collections.nCopies(1, HIGH)).recommended()).isEqualTo(DeveloperLevel.INTERMEDIATE);
        assertThat(calculator.calculate(Collections.nCopies(2, HIGH)).recommended()).isEqualTo(DeveloperLevel.INTERMEDIATE);
        assertThat(calculator.calculate(Collections.nCopies(3, HIGH)).recommended()).isEqualTo(DeveloperLevel.EXPERT);
        // 시간 합 159 / 160, 319 / 320 (HIGH 없음). 모든 난이도를 1시간으로 두면 중 기능 개수가 곧 시간이다.
        EstimateCalculator oneHour = new EstimateCalculator(ai(1, 1, 1, 24, 12_000, 25_000, 45_000));
        assertThat(oneHour.calculate(Collections.nCopies(159, MEDIUM)).totalHours()).isEqualTo(159);
        assertThat(oneHour.calculate(Collections.nCopies(159, MEDIUM)).recommended()).isEqualTo(DeveloperLevel.BEGINNER);
        assertThat(oneHour.calculate(Collections.nCopies(160, MEDIUM)).recommended()).isEqualTo(DeveloperLevel.INTERMEDIATE);
        assertThat(oneHour.calculate(Collections.nCopies(319, MEDIUM)).recommended()).isEqualTo(DeveloperLevel.INTERMEDIATE);
        assertThat(oneHour.calculate(Collections.nCopies(320, MEDIUM)).recommended()).isEqualTo(DeveloperLevel.EXPERT);
        // 기본 설정에서도: 중 20개 = 160시간, 중 40개 = 320시간
        assertThat(calculator.calculate(Collections.nCopies(20, MEDIUM)).recommended()).isEqualTo(DeveloperLevel.INTERMEDIATE);
        assertThat(calculator.calculate(Collections.nCopies(40, MEDIUM)).recommended()).isEqualTo(DeveloperLevel.EXPERT);
    }

    @Test
    void recommendationSentencesMatchTheLevels() {
        assertThat(DeveloperLevel.EXPERT.getRecommendation()).isEqualTo("전문 개발자에게 맡기시길 추천해요");
        assertThat(DeveloperLevel.INTERMEDIATE.getRecommendation()).isEqualTo("중급 개발자 이상을 추천해요");
        assertThat(DeveloperLevel.BEGINNER.getRecommendation()).isEqualTo("대학생·초급 개발자도 충분히 만들 수 있어요");
    }

    @Test
    void oneTrivialFeatureStillCostsAtLeastTheRoundingUnit() {
        Estimate estimate = calculator.calculate(List.of(TRIVIAL));

        assertThat(estimate.totalHours()).isEqualTo(2);
        assertThat(estimate.basePrice()).isEqualTo(24_000);
        assertThat(estimate.minPrice()).isEqualTo(10_000);
        assertThat(estimate.maxPrice()).isEqualTo(30_000);
        assertThat(estimate.workDays()).isEqualTo(1);
        assertThat(estimate.shares()).containsExactly(100);
    }

    @Test
    void hoursAndRatesComeFromSettings() {
        EstimateCalculator custom = new EstimateCalculator(ai(1, 2, 5, 10, 10_000, 20_000, 40_000));

        Estimate estimate = custom.calculate(List.of(HIGH, LOW));

        assertThat(estimate.totalHours()).isEqualTo(12);
        assertThat(level(estimate, DeveloperLevel.EXPERT).minPrice()).isEqualTo(380_000);
        assertThat(level(estimate, DeveloperLevel.EXPERT).maxPrice()).isEqualTo(580_000);
        assertThat(custom.hours(MEDIUM)).isEqualTo(5);
        assertThat(custom.hours(TRIVIAL)).isEqualTo(1);
        assertThat(custom.hourlyRate(DeveloperLevel.INTERMEDIATE)).isEqualTo(20_000);
    }

    @Test
    void noFeaturesOrBadSettingsAreRejected() {
        assertThatThrownBy(() -> calculator.calculate(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EstimateCalculator(ai(2, 4, 8, 24, 0, 25_000, 45_000))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EstimateCalculator(ai(0, 4, 8, 24, 12_000, 25_000, 45_000))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EstimateCalculator(ai(2, 4, 0, 24, 12_000, 25_000, 45_000))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void fixedSampleIsASmallReservationApp() {
        Estimate estimate = calculator.calculate(SampleEstimate.ANALYSIS.difficulties());

        assertThat(estimate.totalHours()).isEqualTo(26);
        assertThat(estimate.recommended()).isEqualTo(DeveloperLevel.BEGINNER);
        assertThat(estimate.workDays()).isEqualTo(4);
        assertThat(level(estimate, DeveloperLevel.BEGINNER).minPrice()).isEqualTo(240_000);
        assertThat(level(estimate, DeveloperLevel.BEGINNER).maxPrice()).isEqualTo(380_000);
        assertThat(estimate.minPrice()).isEqualTo(240_000);
        assertThat(estimate.maxPrice()).isEqualTo(380_000);
    }
}
