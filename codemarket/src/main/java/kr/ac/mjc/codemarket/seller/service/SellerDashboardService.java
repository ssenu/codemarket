package kr.ac.mjc.codemarket.seller.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage.Bar;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage.ContractRow;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage.IssueRow;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage.OrderRow;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage.ProductRow;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage.RequestRow;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage.Tiles;
import kr.ac.mjc.codemarket.seller.dto.DashboardPage.Trust;
import kr.ac.mjc.codemarket.seller.dto.SellerLabels;
import kr.ac.mjc.codemarket.seller.repository.MonthTotal;
import kr.ac.mjc.codemarket.seller.repository.SellerCatalogRepository;
import kr.ac.mjc.codemarket.seller.repository.SellerIssueRepository;
import kr.ac.mjc.codemarket.seller.repository.SellerOutsourcingRepository;
import kr.ac.mjc.codemarket.seller.repository.SellerSalesRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 판매자 대시보드(P01, 스펙 7.9). 조회 전용이다. 합계는 GROUP BY 쿼리로 구하고, 모든 쿼리는 판매자 본인 id로 거른다. */
@Service
@Transactional(readOnly = true)
public class SellerDashboardService {

    static final int CHART_MONTHS = 6;
    static final Duration RESPONSE_WINDOW = Duration.ofHours(72);
    private static final List<OrderStatus> SALES = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED);
    private static final List<OrderStatus> RECENT = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.REFUNDED);
    private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("yyyy년 M월 d일");
    private static final int LIST_SIZE = 5;
    private static final int ISSUE_SIZE = 10;

    private final SellerSalesRepository sales;
    private final SellerOutsourcingRepository outsourcing;
    private final SellerIssueRepository issues;
    private final SellerCatalogRepository catalog;
    private final SettlementService settlements;
    private final IssueStatsService issueStats;
    private final Clock clock;

    public SellerDashboardService(SellerSalesRepository sales, SellerOutsourcingRepository outsourcing, SellerIssueRepository issues,
            SellerCatalogRepository catalog, SettlementService settlements, IssueStatsService issueStats, Clock clock) {
        this.sales = sales;
        this.outsourcing = outsourcing;
        this.issues = issues;
        this.catalog = catalog;
        this.settlements = settlements;
        this.issueStats = issueStats;
        this.clock = clock;
    }

    public DashboardPage dashboard(long sellerId) {
        LocalDateTime now = LocalDateTime.now(clock);
        YearMonth thisMonth = YearMonth.from(now);
        LocalDateTime chartFrom = thisMonth.minusMonths(CHART_MONTHS - 1).atDay(1).atStartOfDay();

        Map<YearMonth, Long> market = byMonth(sales.monthlySales(sellerId, SALES, chartFrom));
        Map<YearMonth, Long> contracted = byMonth(outsourcing.monthlyApproved(sellerId, MilestoneStatus.APPROVED, chartFrom));
        long marketNow = market.getOrDefault(thisMonth, 0L);
        long outsourcingNow = contracted.getOrDefault(thisMonth, 0L);

        SettlementService.Upcoming upcoming = settlements.upcoming(sellerId);
        long activeContracts = outsourcing.countContracts(sellerId, ContractStatus.IN_PROGRESS);
        SellerIssueRepository.UnansweredCount unanswered = issues.countUnanswered(sellerId, IssueLabels.OPEN_STATUSES,
                now.minus(RESPONSE_WINDOW));
        long unansweredCount = count(unanswered.getTotal());
        long overdueCount = count(unanswered.getOverdue());

        Tiles tiles = new Tiles(SellerLabels.won(marketNow + outsourcingNow), thisMonth.getMonthValue() + "월 1일부터 오늘까지",
                upcoming.payDate() == null ? "정산 예정" : "정산 예정 (" + SellerLabels.shortDateWithDay(upcoming.payDate()) + ")",
                SellerLabels.won(upcoming.amount()), "수수료·원천징수 공제 후",
                activeContracts, activeNote(sellerId, activeContracts),
                unansweredCount, overdueCount, unansweredNote(unansweredCount, overdueCount));

        IssueStats stats = issueStats.forSeller(sellerId);
        Trust trust = new Trust(stats.responseRateLabel(), stats.responseRate(), stats.avgResolveLabel());

        List<IssueRow> issueRows = issueRows(sellerId, now);
        return new DashboardPage(now.format(TODAY), tiles, bars(thisMonth, market, contracted),
                SellerLabels.won(marketNow), SellerLabels.won(outsourcingNow), trust,
                requestRows(sellerId, now), contractRows(sellerId), issueRows, Math.max(0, unansweredCount - issueRows.size()),
                orderRows(sellerId), productRows(sellerId));
    }

    private String activeNote(long sellerId, long activeContracts) {
        if (activeContracts == 0) {
            return "진행 중인 계약이 없습니다";
        }
        long toDeliver = 0;
        long toApprove = 0;
        for (SellerOutsourcingRepository.StatusCount row : outsourcing.countMilestonesByStatus(sellerId, ContractStatus.IN_PROGRESS)) {
            switch (row.getStatus()) {
                case IN_PROGRESS, REVISION_REQUESTED -> toDeliver += row.getTotal();
                case DELIVERED -> toApprove += row.getTotal();
                default -> {
                }
            }
        }
        return "납품 대기 " + toDeliver + " · 승인 대기 " + toApprove;
    }

    private static String unansweredNote(long unanswered, long overdue) {
        if (unanswered == 0) {
            return "답하지 않은 이슈가 없습니다";
        }
        return overdue == 0 ? "모두 72시간 안에 있습니다" : overdue + "건 72시간 지남";
    }

    private static List<Bar> bars(YearMonth thisMonth, Map<YearMonth, Long> market, Map<YearMonth, Long> contracted) {
        List<YearMonth> months = new ArrayList<>();
        long max = 0;
        for (int i = CHART_MONTHS - 1; i >= 0; i--) {
            YearMonth month = thisMonth.minusMonths(i);
            months.add(month);
            max = Math.max(max, market.getOrDefault(month, 0L) + contracted.getOrDefault(month, 0L));
        }
        List<Bar> bars = new ArrayList<>();
        for (YearMonth month : months) {
            long total = market.getOrDefault(month, 0L) + contracted.getOrDefault(month, 0L);
            // 매출이 있는 달은 너무 작아도 보이도록 최소 2%로 그린다.
            int percent = max == 0 ? 0 : (int) Math.max(total > 0 ? 2 : 0, total * 100 / max);
            bars.add(new Bar(month.getMonthValue() + "월", SellerLabels.won(total), percent, month.equals(thisMonth)));
        }
        return bars;
    }

    private List<RequestRow> requestRows(long sellerId, LocalDateTime now) {
        return outsourcing.findOpenRequests(sellerId, RequestStatus.OPEN, PageRequest.of(0, LIST_SIZE)).stream()
                .map(row -> new RequestRow(row.getRoomId(), row.getTitle(), row.getClientName(), initial(row.getClientName()),
                        row.getTargetSellerId() != null && row.getTargetSellerId() == sellerId,
                        OutsourcingLabels.budget(row.getBudgetMin(), row.getBudgetMax()),
                        row.getDueDate() == null ? "마감 협의" : "희망 마감 " + SellerLabels.date(row.getDueDate()),
                        SellerLabels.ago(row.getRequestedAt(), now)))
                .toList();
    }

    private List<ContractRow> contractRows(long sellerId) {
        return outsourcing.findContracts(sellerId, ContractStatus.IN_PROGRESS, MilestoneStatus.APPROVED, PageRequest.of(0, LIST_SIZE))
                .stream()
                .map(row -> new ContractRow(row.getId(), row.getTitle(), row.getClientName(), initial(row.getClientName()),
                        "마일스톤 " + row.getApprovedCount() + "/" + row.getMilestoneCount() + " 승인"))
                .toList();
    }

    private List<IssueRow> issueRows(long sellerId, LocalDateTime now) {
        return issues.findUnanswered(sellerId, IssueLabels.OPEN_STATUSES, PageRequest.of(0, ISSUE_SIZE)).stream()
                .map(row -> {
                    long hours = Duration.between(row.getCreatedAt(), now).toHours();
                    boolean overdue = hours >= RESPONSE_WINDOW.toHours();
                    String elapsed = overdue ? "72시간 지남" : hours + "시간";
                    String badge = hours >= 48 ? "badge-danger" : hours >= 24 ? "badge-warning" : "badge-gray";
                    return new IssueRow(row.getId(), row.getProductId(), row.getTitle(), row.getProductTitle(),
                            IssueLabels.typeLabel(row.getType()), IssueLabels.typeBadge(row.getType()),
                            Boolean.TRUE.equals(row.getPrivateIssue()), elapsed, badge, hours >= 48);
                })
                .toList();
    }

    private List<OrderRow> orderRows(long sellerId) {
        return sales.findRecent(sellerId, RECENT, PageRequest.of(0, LIST_SIZE)).stream()
                .map(row -> new OrderRow(row.getProductTitle(), ProductOptions.tierLabel(row.getTier(), row.getDeviceLimit()),
                        SellerLabels.maskName(row.getBuyerName()), row.getAmount() == 0 ? "무료" : SellerLabels.won(row.getAmount()),
                        SellerLabels.orderStatus(row.getStatus()), SellerLabels.orderBadge(row.getStatus())))
                .toList();
    }

    private List<ProductRow> productRows(long sellerId) {
        return catalog.findProducts(sellerId, PageRequest.of(0, LIST_SIZE)).stream()
                .map(row -> new ProductRow(row.getId(), row.getTitle(), ProductOptions.typeLabel(row.getType()),
                        row.getType() == ProductType.EXECUTABLE,
                        row.getMinPrice() == 0 ? "무료" : SellerLabels.won(row.getMinPrice()) + "~",
                        row.getSalesCount(), ProductOptions.statusLabel(row.getStatus()), productBadge(row.getStatus()),
                        row.getStatus() == ProductStatus.REJECTED ? row.getRejectReason() : null))
                .toList();
    }

    private static String productBadge(ProductStatus status) {
        return switch (status) {
            case PUBLISHED -> "badge-success";
            case IN_REVIEW -> "badge-warning";
            case REJECTED -> "badge-danger";
            case DRAFT, HIDDEN -> "badge-gray";
        };
    }

    private static Map<YearMonth, Long> byMonth(List<MonthTotal> rows) {
        Map<YearMonth, Long> totals = new HashMap<>();
        for (MonthTotal row : rows) {
            totals.merge(YearMonth.of(row.getYr(), row.getMon()), count(row.getTotal()), Long::sum);
        }
        return totals;
    }

    private static String initial(String name) {
        return name == null || name.isBlank() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1));
    }

    private static long count(Number value) {
        return value == null ? 0 : value.longValue();
    }
}
