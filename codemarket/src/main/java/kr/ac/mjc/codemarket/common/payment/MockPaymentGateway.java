package kr.ac.mjc.codemarket.common.payment;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 모의 결제. 항상 승인하고 "mock-"으로 시작하는 거래 번호를 돌려준다. 실제 공개 전에 PG 연동으로 바꿔야 한다(스펙 15장). */
@Component
@ConditionalOnProperty(name = "app.payment.gateway", havingValue = "mock", matchIfMissing = true)
public class MockPaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(MockPaymentGateway.class);

    @Override
    public PaymentResult confirm(PaymentRequest request) {
        if (request.amount() <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }
        return new PaymentResult("mock", "MOCK", "mock-" + UUID.randomUUID());
    }

    @Override
    public void refund(String transactionId, long amount) {
        log.info("Mock payment cancelled: tx={}, amount={}", transactionId, amount);
    }
}
