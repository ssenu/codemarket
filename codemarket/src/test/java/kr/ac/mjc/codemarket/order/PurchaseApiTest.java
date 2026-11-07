package kr.ac.mjc.codemarket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.model.PaymentStatus;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.order.service.OrderConfirmScheduler;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.FakePaymentGateway;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.ResultActions;

class PurchaseApiTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderQueryService orderQueries;
    @Autowired
    private OrderConfirmScheduler scheduler;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private ProductRepository products;

    private User buyer;
    private Product product;
    private LicenseTier tier;

    @BeforeEach
    void setUp() {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        tier = testProducts.firstTier(product);
    }

    private long paidOrder(User who) {
        long id = orderService.create(who.getId(), tier.getId());
        orderService.pay(id, who.getId(), true);
        return id;
    }

    private ResultActions action(User as, long orderId, String action) throws Exception {
        return mvc.perform(post("/api/orders/" + orderId + "/" + action).with(user(testUsers.principal(as))).with(csrf()));
    }

    private Order order(long id) {
        return orders.findById(id).orElseThrow();
    }

    @Test
    void revealingTheKeyConfirmsThePurchase() throws Exception {
        long id = paidOrder(buyer);
        String key = licenses.findByOrderId(id).orElseThrow().getLicenseKey();

        action(buyer, id, "license/reveal").andExpect(status().isOk()).andExpect(jsonPath("$.data.licenseKey").value(key));
        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order(id).getConfirmedAt()).isEqualTo(LocalDateTime.now(clock));

        clock.advance(Duration.ofHours(1));
        action(buyer, id, "license/reveal").andExpect(status().isOk()).andExpect(jsonPath("$.data.licenseKey").value(key));
        assertThat(order(id).getConfirmedAt()).isEqualTo(LocalDateTime.now(clock).minusHours(1));
    }

    @Test
    void keyIsOnlyForThePayingBuyer() throws Exception {
        long pending = orderService.create(buyer.getId(), tier.getId());
        action(buyer, pending, "license/reveal").andExpect(status().isConflict());

        long paid = paidOrder(testUsers.create("other@example.com", "다른구매자"));
        action(buyer, paid, "license/reveal").andExpect(status().isNotFound());
    }

    @Test
    void refundRevokesLicenseCountsDownAndReturnsMoney() throws Exception {
        long id = paidOrder(buyer);
        Payment payment = payments.findByOrderId(id).orElseThrow();

        action(buyer, id, "refund").andExpect(status().isOk());

        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(order(id).getRefundedAt()).isEqualTo(LocalDateTime.now(clock));
        License license = licenses.findByOrderId(id).orElseThrow();
        assertThat(license.isRevoked()).isTrue();
        Payment refunded = payments.findByOrderId(id).orElseThrow();
        assertThat(refunded.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(refunded.getRefundedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(paymentGateway.refunds()).containsExactly(new FakePaymentGateway.Refund(payment.getGatewayTxId(), 29_000));
        assertThat(products.findById(product.getId()).orElseThrow().getSalesCount()).isZero();
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isFalse();

        action(buyer, id, "license/reveal").andExpect(status().isConflict());
        assertThat(orderService.create(buyer.getId(), tier.getId())).isNotEqualTo(id);
    }

    @Test
    void confirmedOrderCannotBeRefunded() throws Exception {
        long id = paidOrder(buyer);
        action(buyer, id, "license/reveal").andExpect(status().isOk());
        action(buyer, id, "refund")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("다운로드나 라이선스 키 확인 전에만 환불할 수 있습니다."));
        assertThat(paymentGateway.refunds()).isEmpty();
    }

    @Test
    void refundIsOnceAndOnlyForTheBuyer() throws Exception {
        long id = paidOrder(buyer);
        User stranger = testUsers.create("stranger@example.com", "다른회원");
        action(stranger, id, "refund").andExpect(status().isNotFound());

        action(buyer, id, "refund").andExpect(status().isOk());
        action(buyer, id, "refund").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 환불한 주문입니다."));
        assertThat(paymentGateway.refunds()).hasSize(1);
    }

    @Test
    void sevenDaysAfterPaymentRefundIsClosedEvenBeforeTheJobRuns() throws Exception {
        long early = paidOrder(buyer);
        clock.advance(Duration.ofDays(7).minusMinutes(1));
        action(buyer, early, "refund").andExpect(status().isOk());

        long late = paidOrder(buyer);
        clock.advance(Duration.ofDays(7));
        action(buyer, late, "refund")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("결제 후 7일이 지나 구매가 확정되었습니다. 환불할 수 없습니다."));
    }

    @Test
    void hourlyJobConfirmsOrdersPaidSevenDaysAgo() {
        long old = paidOrder(buyer);
        User refunder = testUsers.create("refund@example.com", "환불회원");
        long refunded = paidOrder(refunder);
        purchases.refund(refunded, refunder.getId());
        clock.advance(Duration.ofDays(1));
        long recent = paidOrder(testUsers.create("recent@example.com", "최근회원"));
        clock.advance(Duration.ofDays(6));

        scheduler.confirmOverdueOrders();

        assertThat(order(old).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order(old).getConfirmedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(order(recent).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order(refunded).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(purchases.confirmOverdue()).isZero();
    }

    @Test
    void autoConfirmUsesTheSevenDayMarkNotTheRunTime() throws Exception {
        long id = paidOrder(buyer);
        LocalDateTime mark = order(id).getPaidAt().plus(Duration.ofDays(7));
        clock.advance(Duration.ofDays(7).plusMinutes(30));

        scheduler.confirmOverdueOrders();

        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order(id).getConfirmedAt()).isEqualTo(mark);
        action(buyer, id, "refund")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("결제 후 7일이 지나 구매가 확정되었습니다. 환불할 수 없습니다."));
    }

    @Test
    void revealingAfterTheMarkConfirmsAtTheMark() throws Exception {
        long id = paidOrder(buyer);
        LocalDateTime mark = order(id).getPaidAt().plus(Duration.ofDays(7));
        clock.advance(Duration.ofDays(8));

        action(buyer, id, "license/reveal").andExpect(status().isOk());

        assertThat(order(id).getConfirmedAt()).isEqualTo(mark);
    }

    @Test
    void failingGatewayRefundRollsEverythingBack() throws Exception {
        long id = paidOrder(buyer);
        paymentGateway.failNextRefund();

        action(buyer, id, "refund").andExpect(status().isInternalServerError()).andExpect(jsonPath("$.success").value(false));

        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order(id).getRefundedAt()).isNull();
        assertThat(licenses.findByOrderId(id).orElseThrow().isRevoked()).isFalse();
        assertThat(payments.findByOrderId(id).orElseThrow().getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(products.findById(product.getId()).orElseThrow().getSalesCount()).isEqualTo(1);
        assertThat(paymentGateway.refunds()).isEmpty();
    }

    @Test
    void staleProductSaveCannotUndoTheRefundsSalesDecrement() {
        long id = paidOrder(buyer);
        Product stale = products.findById(product.getId()).orElseThrow();
        assertThat(stale.getSalesCount()).isEqualTo(1);

        purchases.refund(id, buyer.getId());

        assertThatThrownBy(() -> products.saveAndFlush(stale)).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(products.findById(product.getId()).orElseThrow().getSalesCount()).isZero();
    }

    @Test
    void anonymousCannotRefundOrRevealTheKey() throws Exception {
        long id = paidOrder(buyer);
        mvc.perform(post("/api/orders/" + id + "/refund").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/orders/" + id + "/license/reveal").with(csrf())).andExpect(status().isUnauthorized());
    }
}
