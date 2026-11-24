package kr.ac.mjc.codemarket.seller.dto;

import java.time.LocalDateTime;

/** 정산 계산의 입력 한 건. 구매 확정 주문이나 승인된 마일스톤이다. settledAt은 확정·승인 시각, fee는 이미 버림한 수수료다. */
public record SettlementItem(LocalDateTime settledAt, long amount, long fee) {
}
