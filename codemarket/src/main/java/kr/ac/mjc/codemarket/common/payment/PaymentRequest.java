package kr.ac.mjc.codemarket.common.payment;

/** orderKey는 가맹점 주문 번호다. 주문은 "order-{id}", 외주 계약은 "contract-{id}"로 만든다. */
public record PaymentRequest(String orderKey, long amount) {
}
