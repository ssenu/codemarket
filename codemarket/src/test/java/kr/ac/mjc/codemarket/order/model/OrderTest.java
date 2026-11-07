package kr.ac.mjc.codemarket.order.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import org.junit.jupiter.api.Test;

class OrderTest {

    private static final BigDecimal FEE = new BigDecimal("0.15");

    private final Product product = publishedProduct();
    private final LicenseTier tier = new LicenseTier(product, LicenseTierType.KEY, 29_000, 1);

    private static Product publishedProduct() {
        Product product = new Product(user(1), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "t", "s", "d");
        product.submit(true, NOW);
        return product;
    }

    private Order order() {
        return new Order(user(2), tier);
    }

    private Order paid() {
        Order order = order();
        order.pay(FEE, NOW);
        return order;
    }

    @Test
    void newOrderTakesTierPrice() {
        Order order = order();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order.getAmount()).isEqualTo(29_000);
    }

    @Test
    void orderTakesProductAndAmountFromTier() {
        Product cheap = publishedProduct();
        LicenseTier cheapTier = new LicenseTier(cheap, LicenseTierType.KEY, 5_000, 1);
        Order order = new Order(user(2), cheapTier);
        assertThat(order.getProduct()).isSameAs(cheap);
        assertThat(order.getAmount()).isEqualTo(5_000);
    }

    @Test
    void inactiveTierIsRejected() {
        tier.deactivate();
        assertThatThrownBy(() -> order()).isInstanceOf(BusinessException.class).hasMessage("판매하지 않는 라이선스입니다.");
    }

    @Test
    void unpublishedProductIsRejected() {
        Product draft = new Product(user(1), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "t", "s", "d");
        LicenseTier draftTier = new LicenseTier(draft, LicenseTierType.KEY, 29_000, 1);
        assertThatThrownBy(() -> new Order(user(2), draftTier)).isInstanceOf(BusinessException.class)
                .hasMessage("판매 중인 상품이 아닙니다.");
    }

    @Test
    void sellerCannotBuyOwnProduct() {
        assertThatThrownBy(() -> new Order(user(1), tier)).isInstanceOf(BusinessException.class);
    }

    @Test
    void payStoresFeeAndConsent() {
        Order order = paid();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getFeeRate()).isEqualByComparingTo("0.15");
        assertThat(order.getFeeAmount()).isEqualTo(4_350);
        assertThat(order.getRefundPolicyAgreedAt()).isEqualTo(NOW);
        assertThat(order.getPaidAt()).isEqualTo(NOW);
    }

    @Test
    void cannotPayTwice() {
        assertThatThrownBy(() -> paid().pay(FEE, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void confirmIsSafeToRepeat() {
        Order order = paid();
        order.confirm(NOW);
        order.confirm(NOW.plusDays(1));
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getConfirmedAt()).isEqualTo(NOW);
    }

    @Test
    void unpaidOrderCannotBeConfirmed() {
        assertThatThrownBy(() -> order().confirm(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void refundOnlyBeforeConfirmation() {
        Order order = paid();
        order.refund(NOW);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(order.getRefundedAt()).isEqualTo(NOW);

        Order confirmed = paid();
        confirmed.confirm(NOW);
        assertThatThrownBy(() -> confirmed.refund(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void refundedOrderCannotBeConfirmed() {
        Order order = paid();
        order.refund(NOW);
        assertThatThrownBy(() -> order.confirm(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void licenseCanBeRevoked() {
        License license = new License(paid(), "ABCD-EFGH-JKLM-NPQR");
        assertThat(license.getDeviceLimit()).isEqualTo(1);
        assertThat(license.isRevoked()).isFalse();
        license.revoke(NOW);
        assertThat(license.isRevoked()).isTrue();
    }
}
