package kr.ac.mjc.codemarket.common.payment;

/**
 * 결제 대행사(PG) 연동. 지금은 돈이 움직이지 않는 모의 결제이고, 토스페이먼츠를 붙일 때 구현을 하나 더 만든다.
 * 승인이 거절되면 구현이 BusinessException을 던진다.
 */
public interface PaymentGateway {

    PaymentResult confirm(PaymentRequest request);

    /** 승인한 결제를 취소한다. 환불과, 승인 뒤 DB 반영이 실패했을 때 쓴다. */
    void refund(String transactionId, long amount);
}
