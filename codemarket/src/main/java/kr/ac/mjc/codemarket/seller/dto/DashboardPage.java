package kr.ac.mjc.codemarket.seller.dto;

import java.util.List;

/** 판매자 대시보드(P01). 조회 전용이고, 금액과 날짜는 화면에 보일 문자열로 바꿔 둔다. */
public record DashboardPage(
        String today,
        Tiles tiles,
        List<Bar> bars, String marketThisMonth, String outsourcingThisMonth,
        Trust trust,
        List<RequestRow> requests, List<ContractRow> contracts,
        List<IssueRow> issues, long moreIssues,
        List<OrderRow> orders,
        List<ProductRow> products) {

    public record Tiles(String monthSales, String monthSalesNote,
            String upcomingTitle, String upcomingAmount, String upcomingNote,
            long activeContracts, String activeNote,
            long unansweredIssues, long overdueIssues, String unansweredNote) {
    }

    /** percent는 가장 큰 달을 100으로 한 막대 높이다. current는 이번 달이다. */
    public record Bar(String month, String amount, int percent, boolean current) {
    }

    /** responseRate는 막대 폭(%)이고 집계할 이슈가 없으면 null이다. */
    public record Trust(String responseRateLabel, Integer responseRate, String avgResolveLabel) {
    }

    public record RequestRow(long roomId, String title, String clientName, String clientInitial, boolean targeted,
            String budget, String due, String ago) {
    }

    public record ContractRow(long id, String title, String clientName, String clientInitial, String progress) {
    }

    public record IssueRow(long id, long productId, String title, String productTitle, String typeLabel, String typeBadge,
            boolean privateIssue, String elapsed, String elapsedBadge, boolean urgent) {
    }

    public record OrderRow(String productTitle, String tierLabel, String buyer, String amount, String statusLabel,
            String statusBadge) {
    }

    public record ProductRow(long id, String title, String typeLabel, boolean executable, String price, int salesCount,
            String statusLabel, String statusBadge, String rejectReason) {
    }
}
