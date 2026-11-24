package kr.ac.mjc.codemarket.seller.dto;

import java.util.List;

/**
 * 정산 화면(P03). 금액과 날짜는 화면에 보일 문자열로 바꿔 둔다.
 * weeks는 최근 주가 먼저 온다. breakdown은 고른 주(없으면 가장 가까운 지급 예정 주)의 상세이고, 정산 내역이 없으면 null이다.
 */
public record SettlementPage(
        String upcomingAmount, String upcomingNote,
        String monthPaidAmount, String monthPaidNote,
        String totalPaidAmount, String totalPaidNote,
        String sellerTypeLabel, boolean withholdingApplies, String withholdingRate, String minPayout,
        List<WeekRow> weeks, Breakdown breakdown) {

    /** weekStart는 상세 링크(?week=)에 쓰는 ISO 날짜다. */
    public record WeekRow(String weekStart, String payDate, String period, String gross, String fee, String withholding,
            String net, String statusLabel, String statusBadge, boolean selected) {
    }

    /** includesCarry는 앞 주에서 이월된 금액이 합계에 들어 있다는 뜻이다. 그때는 상세 줄의 합과 합계가 다르다. */
    public record Breakdown(String period, List<LineRow> lines, String gross, String fee, String withholding, String net,
            String withholdingLabel, String statusLabel, boolean includesCarry) {
    }

    public record LineRow(String date, String kind, String kindBadge, String description, String amount, String feeRate,
            String fee) {
    }
}
