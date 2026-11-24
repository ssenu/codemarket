package kr.ac.mjc.codemarket.seller;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.seller.dto.SettlementItem;
import kr.ac.mjc.codemarket.seller.dto.SettlementWeek;
import kr.ac.mjc.codemarket.seller.service.SettlementCalculator;
import kr.ac.mjc.codemarket.user.model.SellerType;
import org.junit.jupiter.api.Test;

/** 정산 계산(스펙 7.8). 팀원 2 안내서의 "반드시 통과해야 하는 값" 표와 주 묶기, 이월, 지급일 규칙. */
class SettlementCalculatorTest {

    private static final AppProperties.Fee RULES = new AppProperties.Fee(new BigDecimal("0.15"), new BigDecimal("0.10"),
            new BigDecimal("0.033"), 10_000);
    /** 2026-11-16은 월요일이다. 이 주(11/16~11/22)의 지급일은 11/25(수)다. */
    private static final LocalDateTime MONDAY = LocalDateTime.of(2026, 11, 16, 10, 0);
    private static final LocalDate BEFORE_PAY_DATE = LocalDate.of(2026, 11, 24);

    private final SettlementCalculator calculator = new SettlementCalculator();

    private SettlementWeek single(SellerType type, long gross, long fee) {
        List<SettlementWeek> weeks = calculator.calculate(List.of(new SettlementItem(MONDAY, gross, fee)), type, BEFORE_PAY_DATE, RULES);
        assertThat(weeks).hasSize(1);
        return weeks.getFirst();
    }

    @Test
    void individualWithholds3point3PercentOfGrossMinusFee() {
        SettlementWeek week = single(SellerType.INDIVIDUAL, 900_000, 100_000);

        assertThat(week.withholding()).isEqualTo(26_400);
        assertThat(week.net()).isEqualTo(773_600);
        assertThat(week.status()).isEqualTo(SettlementCalculator.SCHEDULED);
    }

    @Test
    void withholdingDropsWonFractions() {
        SettlementWeek week = single(SellerType.INDIVIDUAL, 420_000, 63_000);

        assertThat(week.withholding()).isEqualTo(11_781);
        assertThat(week.net()).isEqualTo(345_219);
    }

    @Test
    void payoutUnderMinimumIsCarried() {
        SettlementWeek week = single(SellerType.INDIVIDUAL, 10_000, 1_500);

        assertThat(week.net()).isEqualTo(8_220);
        assertThat(week.status()).isEqualTo(SettlementCalculator.CARRIED);
    }

    @Test
    void businessSellerHasNoWithholding() {
        SettlementWeek week = single(SellerType.BUSINESS, 900_000, 100_000);

        assertThat(week.withholding()).isZero();
        assertThat(week.net()).isEqualTo(800_000);
    }

    @Test
    void groupsMondayToSundayAndPaysOnFollowingWednesday() {
        List<SettlementItem> items = List.of(
                new SettlementItem(MONDAY, 100_000, 15_000),
                new SettlementItem(MONDAY.plusDays(6).withHour(23).withMinute(59), 50_000, 7_500),
                new SettlementItem(MONDAY.plusDays(7), 30_000, 4_500));

        List<SettlementWeek> weeks = calculator.calculate(items, SellerType.BUSINESS, BEFORE_PAY_DATE, RULES);

        assertThat(weeks).hasSize(2);
        SettlementWeek first = weeks.get(0);
        assertThat(first.weekStart()).isEqualTo(LocalDate.of(2026, 11, 16));
        assertThat(first.weekEnd()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(first.payDate()).isEqualTo(LocalDate.of(2026, 11, 25));
        assertThat(first.gross()).isEqualTo(150_000);
        assertThat(first.fee()).isEqualTo(22_500);
        assertThat(weeks.get(1).weekStart()).isEqualTo(LocalDate.of(2026, 11, 23));
        assertThat(weeks.get(1).payDate()).isEqualTo(LocalDate.of(2026, 12, 2));
    }

    @Test
    void payDateTodayOrPastIsMockPaid() {
        List<SettlementItem> items = List.of(new SettlementItem(MONDAY, 100_000, 15_000));

        assertThat(calculator.calculate(items, SellerType.INDIVIDUAL, LocalDate.of(2026, 11, 25), RULES).getFirst().status())
                .isEqualTo(SettlementCalculator.PAID);
        assertThat(calculator.calculate(items, SellerType.INDIVIDUAL, LocalDate.of(2026, 12, 1), RULES).getFirst().status())
                .isEqualTo(SettlementCalculator.PAID);
    }

    @Test
    void carriedWeekIsAddedToNextWeekAndRecalculated() {
        List<SettlementItem> items = List.of(
                new SettlementItem(MONDAY.minusWeeks(1), 10_000, 1_500),
                new SettlementItem(MONDAY, 20_000, 3_000));

        List<SettlementWeek> weeks = calculator.calculate(items, SellerType.INDIVIDUAL, BEFORE_PAY_DATE, RULES);

        assertThat(weeks.get(0).status()).isEqualTo(SettlementCalculator.CARRIED);
        SettlementWeek next = weeks.get(1);
        assertThat(next.gross()).isEqualTo(30_000);
        assertThat(next.fee()).isEqualTo(4_500);
        // (30,000 - 4,500) × 3.3% = 841.5 → 841
        assertThat(next.withholding()).isEqualTo(841);
        assertThat(next.net()).isEqualTo(24_659);
        assertThat(next.status()).isEqualTo(SettlementCalculator.SCHEDULED);
    }

    @Test
    void noItemsMeansNoWeeks() {
        assertThat(calculator.calculate(List.of(), SellerType.INDIVIDUAL, BEFORE_PAY_DATE, RULES)).isEmpty();
    }
}
