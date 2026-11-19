package kr.ac.mjc.codemarket.admin.dto;

/** 관리자 요약 숫자. weeklyOrders는 이번 주 월요일 0시부터 결제된(PAID, CONFIRMED) 주문 수다. */
public record AdminSummary(long pendingProducts, long totalMembers, long weeklyOrders) {
}
