package kr.ac.mjc.codemarket.common.payment;

/** payment 테이블의 gateway, method, gateway_tx_id에 그대로 저장한다. */
public record PaymentResult(String gateway, String method, String transactionId) {
}
