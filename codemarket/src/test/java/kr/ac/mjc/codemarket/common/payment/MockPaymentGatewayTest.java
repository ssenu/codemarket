package kr.ac.mjc.codemarket.common.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MockPaymentGatewayTest {

    private final MockPaymentGateway gateway = new MockPaymentGateway();

    @Test
    void alwaysApprovesWithMockTransactionId() {
        PaymentResult first = gateway.confirm(new PaymentRequest("order-1", 29_000));
        PaymentResult second = gateway.confirm(new PaymentRequest("order-2", 29_000));

        assertThat(first.gateway()).isEqualTo("mock");
        assertThat(first.method()).isEqualTo("MOCK");
        assertThat(first.transactionId()).startsWith("mock-");
        assertThat(second.transactionId()).isNotEqualTo(first.transactionId());
    }

    @Test
    void rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> gateway.confirm(new PaymentRequest("order-1", 0))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refundDoesNothingButLog() {
        assertThatCode(() -> gateway.refund("mock-1", 29_000)).doesNotThrowAnyException();
    }
}
