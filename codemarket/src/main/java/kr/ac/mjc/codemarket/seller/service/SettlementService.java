package kr.ac.mjc.codemarket.seller.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.money.Money;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.seller.dto.SellerLabels;
import kr.ac.mjc.codemarket.seller.dto.SettlementItem;
import kr.ac.mjc.codemarket.seller.dto.SettlementPage;
import kr.ac.mjc.codemarket.seller.dto.SettlementPage.Breakdown;
import kr.ac.mjc.codemarket.seller.dto.SettlementPage.LineRow;
import kr.ac.mjc.codemarket.seller.dto.SettlementPage.WeekRow;
import kr.ac.mjc.codemarket.seller.dto.SettlementWeek;
import kr.ac.mjc.codemarket.seller.repository.SellerCatalogRepository;
import kr.ac.mjc.codemarket.seller.repository.SellerOutsourcingRepository;
import kr.ac.mjc.codemarket.seller.repository.SellerSalesRepository;
import kr.ac.mjc.codemarket.user.model.SellerType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 정산 조회(P03). 테이블 없이 확정 주문과 승인 마일스톤을 읽어 SettlementCalculator로 계산한다. 저장하지 않는다. */
@Service
@Transactional(readOnly = true)
public class SettlementService {

    private final SellerSalesRepository sales;
    private final SellerOutsourcingRepository outsourcing;
    private final SellerCatalogRepository catalog;
    private final SettlementCalculator calculator;
    private final AppProperties properties;
    private final Clock clock;

    public SettlementService(SellerSalesRepository sales, SellerOutsourcingRepository outsourcing, SellerCatalogRepository catalog,
            SettlementCalculator calculator, AppProperties properties, Clock clock) {
        this.sales = sales;
        this.outsourcing = outsourcing;
        this.catalog = catalog;
        this.calculator = calculator;
        this.properties = properties;
        this.clock = clock;
    }

    /** 대시보드의 "정산 예정" 타일. 지급 예정 주가 없으면 payDate는 null이다. */
    public record Upcoming(long amount, LocalDate payDate) {
    }

    public Upcoming upcoming(long sellerId) {
        return upcoming(weeks(sellerId, lines(sellerId)));
    }

    /** selectedWeek는 상세를 볼 주에 속한 아무 날짜다. null이면 가장 가까운 지급 예정 주, 없으면 가장 최근 주를 고른다. */
    public SettlementPage page(long sellerId, LocalDate selectedWeek) {
        AppProperties.Fee rules = properties.fee();
        LocalDate today = LocalDate.now(clock);
        SellerType type = sellerType(sellerId);
        List<Line> lines = lines(sellerId);
        List<SettlementWeek> weeks = calculator.calculate(items(lines), type, today, rules);

        Upcoming upcoming = upcoming(weeks);
        String upcomingNote = upcoming.payDate() == null ? "지급 예정인 정산이 없습니다"
                : SellerLabels.dateWithDay(upcoming.payDate()) + " 지급 예정";

        YearMonth thisMonth = YearMonth.from(today);
        List<SettlementWeek> paid = weeks.stream().filter(week -> week.status().equals(SettlementCalculator.PAID)).toList();
        List<SettlementWeek> paidThisMonth = paid.stream().filter(week -> YearMonth.from(week.payDate()).equals(thisMonth)).toList();
        long monthPaid = paidThisMonth.stream().mapToLong(SettlementWeek::net).sum();
        long totalPaid = paid.stream().mapToLong(SettlementWeek::net).sum();
        String monthPaidNote = thisMonth.getMonthValue() + "월 " + paidThisMonth.size() + "건";
        String totalPaidNote = paid.isEmpty() ? "아직 지급 내역이 없습니다"
                : YearMonth.from(paid.getFirst().payDate()) + " 이후";

        LocalDate selected = pickWeek(weeks, selectedWeek);
        List<WeekRow> rows = new ArrayList<>();
        for (SettlementWeek week : weeks.reversed()) {
            rows.add(new WeekRow(week.weekStart().toString(), SellerLabels.date(week.payDate()),
                    SellerLabels.period(week.weekStart(), week.weekEnd()), SellerLabels.won(week.gross()),
                    SellerLabels.minus(week.fee()), SellerLabels.minus(week.withholding()), SellerLabels.won(week.net()),
                    SellerLabels.settlementStatus(week.status(), rules.minPayout()), SellerLabels.settlementBadge(week.status()),
                    week.weekStart().equals(selected)));
        }

        boolean individual = type != SellerType.BUSINESS;
        return new SettlementPage(SellerLabels.won(upcoming.amount()), upcomingNote,
                SellerLabels.won(monthPaid), monthPaidNote, SellerLabels.won(totalPaid), totalPaidNote,
                individual ? "개인 판매자" : "사업자 판매자", individual, SellerLabels.percent(rules.withholding()),
                SellerLabels.won(rules.minPayout()), rows, breakdown(weeks, lines, selected, individual, rules));
    }

    private Breakdown breakdown(List<SettlementWeek> weeks, List<Line> lines, LocalDate selected, boolean individual,
            AppProperties.Fee rules) {
        SettlementWeek week = weeks.stream().filter(w -> w.weekStart().equals(selected)).findFirst().orElse(null);
        if (week == null) {
            return null;
        }
        List<LineRow> rows = new ArrayList<>();
        long ownGross = 0;
        for (Line line : lines) {
            if (SettlementCalculator.weekStart(line.settledAt().toLocalDate()).equals(selected)) {
                ownGross += line.amount();
                rows.add(new LineRow(SellerLabels.shortDate(line.settledAt().toLocalDate()), line.market() ? "마켓" : "외주",
                        line.market() ? "badge-primary" : "badge-ai", line.description(), SellerLabels.won(line.amount()),
                        line.feeRate() == null ? "-" : SellerLabels.percent(line.feeRate()), SellerLabels.won(line.fee())));
            }
        }
        String withholdingLabel = individual ? "원천징수 " + SellerLabels.percent(rules.withholding()) : "원천징수 (사업자 제외)";
        return new Breakdown(SellerLabels.period(week.weekStart(), week.weekEnd()), rows, SellerLabels.won(week.gross()),
                SellerLabels.minus(week.fee()), SellerLabels.minus(week.withholding()), SellerLabels.won(week.net()),
                withholdingLabel, SellerLabels.settlementStatus(week.status(), rules.minPayout()), ownGross != week.gross());
    }

    private static LocalDate pickWeek(List<SettlementWeek> weeks, LocalDate requested) {
        if (requested != null) {
            return SettlementCalculator.weekStart(requested);
        }
        return weeks.stream().filter(week -> week.status().equals(SettlementCalculator.SCHEDULED))
                .map(SettlementWeek::weekStart).findFirst()
                .orElse(weeks.isEmpty() ? null : weeks.getLast().weekStart());
    }

    private static Upcoming upcoming(List<SettlementWeek> weeks) {
        List<SettlementWeek> scheduled = weeks.stream().filter(week -> week.status().equals(SettlementCalculator.SCHEDULED)).toList();
        long amount = scheduled.stream().mapToLong(SettlementWeek::net).sum();
        return new Upcoming(amount, scheduled.isEmpty() ? null : scheduled.getFirst().payDate());
    }

    private List<SettlementWeek> weeks(long sellerId, List<Line> lines) {
        return calculator.calculate(items(lines), sellerType(sellerId), LocalDate.now(clock), properties.fee());
    }

    private SellerType sellerType(long sellerId) {
        return catalog.findSellerType(sellerId).orElse(SellerType.INDIVIDUAL);
    }

    private static List<SettlementItem> items(List<Line> lines) {
        return lines.stream().map(line -> new SettlementItem(line.settledAt(), line.amount(), line.fee())).toList();
    }

    /** 확정 주문과 승인 마일스톤을 시각 순서로 합친다. 모두 sellerId 본인 것만 읽는다. */
    private List<Line> lines(long sellerId) {
        List<Line> lines = new ArrayList<>();
        for (SellerSalesRepository.SettledOrder order : sales.findSettled(sellerId, OrderStatus.CONFIRMED)) {
            long amount = order.getAmount();
            long fee = order.getFeeAmount() != null ? order.getFeeAmount()
                    : order.getFeeRate() != null ? Money.floor(amount, order.getFeeRate()) : 0;
            String description = order.getProductTitle() + " · " + ProductOptions.tierLabel(order.getTier(), order.getDeviceLimit())
                    + " · 구매 확정";
            lines.add(new Line(order.getSettledAt(), true, description, amount, order.getFeeRate(), fee));
        }
        for (SellerOutsourcingRepository.ApprovedMilestone milestone : outsourcing.findApproved(sellerId, MilestoneStatus.APPROVED)) {
            long amount = milestone.getAmount();
            BigDecimal rate = milestone.getFeeRate();
            long fee = rate == null ? 0 : Money.floor(amount, rate);
            String description = "%s · 마일스톤 %d %s 승인 (의뢰인 %s)".formatted(milestone.getContractTitle(), milestone.getSeq(),
                    milestone.getMilestoneTitle(), milestone.getClientName());
            lines.add(new Line(milestone.getSettledAt(), false, description, amount, rate, fee));
        }
        lines.sort(Comparator.comparing(Line::settledAt));
        return lines;
    }

    private record Line(LocalDateTime settledAt, boolean market, String description, long amount, BigDecimal feeRate, long fee) {
    }
}
