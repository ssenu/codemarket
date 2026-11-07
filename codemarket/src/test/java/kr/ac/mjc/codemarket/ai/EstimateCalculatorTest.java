package kr.ac.mjc.codemarket.ai;

import static kr.ac.mjc.codemarket.ai.model.Difficulty.HIGH;
import static kr.ac.mjc.codemarket.ai.model.Difficulty.LOW;
import static kr.ac.mjc.codemarket.ai.model.Difficulty.MEDIUM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kr.ac.mjc.codemarket.ai.service.EstimateCalculator;
import kr.ac.mjc.codemarket.ai.service.EstimateCalculator.Estimate;
import kr.ac.mjc.codemarket.ai.service.SampleEstimate;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import org.junit.jupiter.api.Test;

/** 스펙 7.4의 금액·기간 계산. 기본 설정은 1일 30만 원, 하·중·상 2·5·10일이다. */
class EstimateCalculatorTest {

    private static AppProperties.Ai ai(long dayRate, int low, int medium, int high) {
        return new AppProperties.Ai("", "claude-sonnet-5-5", dayRate, new AppProperties.Ai.Days(low, medium, high),
                new AppProperties.Ai.DailyLimit(3, 20, 300), 4);
    }

    private final EstimateCalculator calculator = new EstimateCalculator(ai(300_000, 2, 5, 10));

    @Test
    void specExampleOf24DaysGives5_7To10_1MillionAnd4To7Weeks() {
        Estimate estimate = calculator.calculate(List.of(HIGH, MEDIUM, MEDIUM, LOW, LOW));

        assertThat(estimate.totalDays()).isEqualTo(24);
        assertThat(estimate.basePrice()).isEqualTo(7_200_000);
        assertThat(estimate.minPrice()).isEqualTo(5_700_000);
        assertThat(estimate.maxPrice()).isEqualTo(10_100_000);
        assertThat(estimate.minWeeks()).isEqualTo(4);
        assertThat(estimate.maxWeeks()).isEqualTo(7);
        assertThat(estimate.shares()).containsExactly(42, 21, 21, 8, 8);
    }

    @Test
    void oneSmallFeatureRoundsPricesOutwardAndTakesAtLeastAWeek() {
        Estimate estimate = calculator.calculate(List.of(LOW));

        assertThat(estimate.basePrice()).isEqualTo(600_000);
        assertThat(estimate.minPrice()).isEqualTo(400_000);
        assertThat(estimate.maxPrice()).isEqualTo(900_000);
        assertThat(estimate.minWeeks()).isEqualTo(1);
        assertThat(estimate.maxWeeks()).isEqualTo(1);
        assertThat(estimate.shares()).containsExactly(100);
    }

    @Test
    void exactMultiplesAreNotRoundedFurther() {
        Estimate estimate = calculator.calculate(List.of(HIGH, HIGH, MEDIUM));

        assertThat(estimate.totalDays()).isEqualTo(25);
        assertThat(estimate.minPrice()).isEqualTo(6_000_000);
        assertThat(estimate.maxPrice()).isEqualTo(10_500_000);
        assertThat(estimate.minWeeks()).isEqualTo(4);
        assertThat(estimate.maxWeeks()).isEqualTo(7);
    }

    @Test
    void dayRateAndDaysComeFromSettings() {
        EstimateCalculator custom = new EstimateCalculator(ai(200_000, 1, 3, 8));

        Estimate estimate = custom.calculate(List.of(HIGH, LOW));

        assertThat(estimate.totalDays()).isEqualTo(9);
        assertThat(estimate.minPrice()).isEqualTo(1_400_000);
        assertThat(estimate.maxPrice()).isEqualTo(2_600_000);
        assertThat(estimate.minWeeks()).isEqualTo(2);
        assertThat(estimate.maxWeeks()).isEqualTo(3);
        assertThat(custom.days(MEDIUM)).isEqualTo(3);
        assertThat(custom.dayRate()).isEqualTo(200_000);
    }

    @Test
    void noFeaturesOrBadSettingsAreRejected() {
        assertThatThrownBy(() -> calculator.calculate(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EstimateCalculator(ai(0, 2, 5, 10))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EstimateCalculator(ai(300_000, 2, 0, 10))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void fixedSampleIsTheSpecExample() {
        Estimate estimate = calculator.calculate(SampleEstimate.ANALYSIS.difficulties());

        assertThat(estimate.totalDays()).isEqualTo(24);
        assertThat(estimate.minPrice()).isEqualTo(5_700_000);
        assertThat(estimate.maxPrice()).isEqualTo(10_100_000);
        assertThat(estimate.minWeeks()).isEqualTo(4);
        assertThat(estimate.maxWeeks()).isEqualTo(7);
    }
}
