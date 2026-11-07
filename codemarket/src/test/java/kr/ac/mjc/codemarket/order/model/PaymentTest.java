package kr.ac.mjc.codemarket.order.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import org.junit.jupiter.api.Test;

class PaymentTest {

    @Test
    void paymentForOrderCopiesAmountAndCanBeRefunded() {
        Product product = new Product(user(1), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "t", "s", "d");
        product.submit(true, NOW);
        Order order = new Order(user(2), new LicenseTier(product, LicenseTierType.KEY, 29_000, 1));
        order.pay(new BigDecimal("0.15"), NOW);

        Payment payment = Payment.forOrder(order, "MOCK", "mock", "mock-1", NOW);

        assertThat(payment.getAmount()).isEqualTo(29_000);
        assertThat(payment.getPayer()).isSameAs(order.getBuyer());
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(payment.getContract()).isNull();

        payment.markRefunded(NOW);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment.getRefundedAt()).isEqualTo(NOW);
    }
}
