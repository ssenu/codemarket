package kr.ac.mjc.codemarket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.support.FakePaymentGateway;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.ResultActions;

class OrderApiTest extends IntegrationTestBase {

    @Autowired
    private OrderRepository orders;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private OrderService orderService;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private User seller;
    private User buyer;
    private Product product;
    private LicenseTier tier;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", 29_990, p -> {
        });
        tier = testProducts.firstTier(product);
    }

    private ResultActions createOrder(User as, Long tierId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("licenseTierId", tierId);
        return mvc.perform(post("/api/orders").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private long orderId(User as, long tierId) throws Exception {
        String response = createOrder(as, tierId).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    private ResultActions pay(User as, long orderId, Boolean agreed) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("refundPolicyAgreed", agreed);
        return mvc.perform(post("/api/orders/" + orderId + "/pay").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private Order order(long id) {
        return orders.findById(id).orElseThrow();
    }

    private int salesCount() {
        return products.findById(product.getId()).orElseThrow().getSalesCount();
    }

    @Test
    void anonymousCannotOrder() throws Exception {
        mvc.perform(post("/api/orders").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"licenseTierId\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void pendingOrderIsReusedForSameTier() throws Exception {
        long first = orderId(buyer, tier.getId());
        long second = orderId(buyer, tier.getId());

        assertThat(second).isEqualTo(first);
        assertThat(order(first).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order(first).getAmount()).isEqualTo(29_990);
        assertThat(orders.count()).isEqualTo(1);
    }

    @Test
    void priceChangeStartsANewOrder() throws Exception {
        long first = orderId(buyer, tier.getId());
        tier.changePrice(35_000);
        tiers.save(tier);

        long second = orderId(buyer, tier.getId());
        assertThat(second).isNotEqualTo(first);
        assertThat(order(second).getAmount()).isEqualTo(35_000);
    }

    @Test
    void orderRules() throws Exception {
        createOrder(seller, tier.getId())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("본인 상품은 구매할 수 없습니다."));
        createOrder(buyer, 999_999L).andExpect(status().isNotFound());
        createOrder(buyer, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("라이선스를 선택해 주세요."));

        tier.deactivate();
        tiers.save(tier);
        createOrder(buyer, tier.getId()).andExpect(status().isConflict());

        Product hidden = testProducts.published(seller, "숨긴 상품", 10_000);
        hidden.hide();
        products.save(hidden);
        createOrder(buyer, testProducts.firstTier(hidden).getId()).andExpect(status().isNotFound());
    }

    @Test
    void paymentNeedsRefundPolicyAgreement() throws Exception {
        long id = orderId(buyer, tier.getId());
        pay(buyer, id, false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("환불 안내에 동의해 주세요."));
        pay(buyer, id, null).andExpect(status().isBadRequest());

        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.confirms()).isEmpty();
    }

    @Test
    void paymentMarksPaidIssuesLicenseAndCountsSale() throws Exception {
        long id = orderId(buyer, tier.getId());
        pay(buyer, id, true).andExpect(status().isOk());

        Order paid = order(id);
        LocalDateTime now = LocalDateTime.now(clock);
        assertThat(paid.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(paid.getFeeRate()).isEqualByComparingTo(new BigDecimal("0.15"));
        assertThat(paid.getFeeAmount()).isEqualTo(4_498);
        assertThat(paid.getRefundPolicyAgreedAt()).isEqualTo(now);
        assertThat(paid.getPaidAt()).isEqualTo(now);

        License license = licenses.findByOrderId(id).orElseThrow();
        assertThat(license.getLicenseKey()).matches("[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}");
        assertThat(license.getDeviceLimit()).isEqualTo(1);

        Payment payment = payments.findByOrderId(id).orElseThrow();
        assertThat(payment.getAmount()).isEqualTo(29_990);
        assertThat(payment.getGateway()).isEqualTo("fake");
        assertThat(payment.getGatewayTxId()).startsWith("fake-");

        assertThat(paymentGateway.confirms()).singleElement()
                .satisfies(request -> {
                    assertThat(request.orderKey()).isEqualTo("order-" + id);
                    assertThat(request.amount()).isEqualTo(29_990);
                });
        assertThat(salesCount()).isEqualTo(1);
        assertThat(notifications.unreadCount(seller.getId())).isEqualTo(1);
    }

    @Test
    void paidOrderCannotBePaidOrOrderedAgain() throws Exception {
        long id = orderId(buyer, tier.getId());
        pay(buyer, id, true).andExpect(status().isOk());

        pay(buyer, id, true).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 결제한 주문입니다."));
        createOrder(buyer, tier.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 구매한 상품입니다. 내 정보에서 내려받을 수 있습니다."));
        assertThat(paymentGateway.confirms()).hasSize(1);
        assertThat(salesCount()).isEqualTo(1);
    }

    @Test
    void othersOrderLooksMissing() throws Exception {
        long id = orderId(buyer, tier.getId());
        User stranger = testUsers.create("stranger@example.com", "다른회원");
        pay(stranger, id, true).andExpect(status().isNotFound());
        pay(buyer, 999_999L, true).andExpect(status().isNotFound());
        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.confirms()).isEmpty();
    }

    @Test
    void anonymousCannotPay() throws Exception {
        long id = orderId(buyer, tier.getId());
        mvc.perform(post("/api/orders/" + id + "/pay").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"refundPolicyAgreed\":true}"))
                .andExpect(status().isUnauthorized());
        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.confirms()).isEmpty();
    }

    @Test
    void reusedPendingOrderRechecksTierAndPrice() throws Exception {
        long id = orderId(buyer, tier.getId());
        tier.changePrice(31_000);
        tiers.save(tier);
        pay(buyer, id, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요."));

        tier.changePrice(29_990);
        tier.deactivate();
        tiers.save(tier);
        pay(buyer, id, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("판매를 멈춘 라이선스입니다. 상품 페이지에서 다시 골라 주세요."));
        assertThat(paymentGateway.confirms()).isEmpty();
    }

    @Test
    void productHiddenAfterOrderingIsNotCharged() throws Exception {
        long hiddenBySeller = orderId(buyer, tier.getId());
        Product reloaded = products.findById(product.getId()).orElseThrow();
        reloaded.hide();
        products.save(reloaded);
        pay(buyer, hiddenBySeller, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("지금은 판매하지 않는 상품입니다."));

        Product other = testProducts.published(seller, "탈퇴로 숨겨질 상품", 10_000);
        long hiddenByWithdrawal = orderId(buyer, testProducts.firstTier(other).getId());
        Product withdrawn = products.findById(other.getId()).orElseThrow();
        withdrawn.hideForWithdrawal();
        products.save(withdrawn);
        pay(buyer, hiddenByWithdrawal, true).andExpect(status().isConflict());

        assertThat(paymentGateway.confirms()).isEmpty();
        assertThat(order(hiddenBySeller).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    /** 판매 수는 조건부 UPDATE로 올리므로 같은 상품을 동시에 사도 아무도 409를 받지 않는다. */
    @Test
    void buyersPayingAtTheSameTimeAllSucceed() throws Exception {
        int count = 6;
        List<Long> buyerIds = new ArrayList<>();
        List<Long> orderIds = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            User each = testUsers.create("buyer" + i + "@example.com", "구매자" + i);
            buyerIds.add(each.getId());
            orderIds.add(orderService.create(each.getId(), tier.getId()));
        }

        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();
        try {
            for (int i = 0; i < count; i++) {
                long buyerId = buyerIds.get(i);
                long orderId = orderIds.get(i);
                Callable<Void> task = () -> {
                    start.await();
                    orderService.pay(orderId, buyerId, true);
                    return null;
                };
                results.add(pool.submit(task));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(salesCount()).isEqualTo(count);
        assertThat(orders.findAll()).allMatch(o -> o.getStatus() == OrderStatus.PAID);
    }

    private static final String ALREADY_BOUGHT = "이미 구매한 상품입니다. 내 정보에서 내려받을 수 있습니다.";

    @Test
    void payingASecondTierOfAnAlreadyBoughtProductIsRefused() throws Exception {
        product = testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "소스 상품", 29_990, p -> {
        });
        tier = testProducts.firstTier(product);
        LicenseTier other = testProducts.tier(product, LicenseTierType.COMMERCIAL, 59_990, null);
        long a = orderId(buyer, tier.getId());
        long b = orderId(buyer, other.getId());

        pay(buyer, a, true).andExpect(status().isOk());
        pay(buyer, b, true).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(ALREADY_BOUGHT));

        assertThat(order(a).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order(b).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.confirms()).hasSize(1);
        assertThat(salesCount()).isEqualTo(1);
    }

    @Test
    void sameBuyerPayingTwoPendingOrdersAtTheSameTimeIsChargedOnce() throws Exception {
        product = testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "소스 상품", 29_990, p -> {
        });
        tier = testProducts.firstTier(product);
        LicenseTier other = testProducts.tier(product, LicenseTierType.COMMERCIAL, 59_990, null);
        long buyerId = buyer.getId();
        List<Long> orderIds = List.of(orderService.create(buyerId, tier.getId()), orderService.create(buyerId, other.getId()));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (long orderId : orderIds) {
                Callable<Boolean> task = () -> {
                    start.await();
                    try {
                        orderService.pay(orderId, buyerId, true);
                        return true;
                    } catch (BusinessException e) {
                        assertThat(e.getMessage()).isEqualTo(ALREADY_BOUGHT);
                        return false;
                    }
                };
                results.add(pool.submit(task));
            }
            start.countDown();
            int succeeded = 0;
            for (Future<Boolean> result : results) {
                if (result.get(30, TimeUnit.SECONDS)) {
                    succeeded++;
                }
            }
            assertThat(succeeded).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }

        assertThat(orders.findAll()).extracting(Order::getStatus)
                .containsExactlyInAnyOrder(OrderStatus.PAID, OrderStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.confirms()).hasSize(1);
        assertThat(salesCount()).isEqualTo(1);
    }

    private ResultActions refund(User as, long orderId) throws Exception {
        return mvc.perform(post("/api/orders/" + orderId + "/refund").with(user(testUsers.principal(as))).with(csrf()));
    }

    /** 환불은 주문 행 -> 상품 행 순서로 잠근다. 같은 구매자의 다른 등급 결제가 이 순서를 거꾸로 잡으면 교착이 난다. */
    @Test
    void refundingOneTierWhilePayingAnotherOfTheSameProductDoesNotDeadlock() throws Exception {
        product = testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "소스 상품", 29_990, p -> {
        });
        tier = testProducts.firstTier(product);
        LicenseTier other = testProducts.tier(product, LicenseTierType.COMMERCIAL, 59_990, null);
        long a = orderService.create(buyer.getId(), tier.getId());
        long b = orderService.create(buyer.getId(), other.getId());
        orderService.pay(a, buyer.getId(), true);

        List<MockHttpServletResponse> responses = Races.run(List.<Callable<MockHttpServletResponse>>of(
                () -> refund(buyer, a).andReturn().getResponse(),
                () -> pay(buyer, b, true).andReturn().getResponse()));
        List<Integer> statuses = responses.stream().map(MockHttpServletResponse::getStatus).toList();

        assertThat(statuses).doesNotContain(500);
        assertThat(statuses.get(0)).isEqualTo(200);
        assertThat(order(a).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        long purchased = orders.findAll().stream()
                .filter(o -> o.getStatus() == OrderStatus.PAID || o.getStatus() == OrderStatus.CONFIRMED).count();
        assertThat(purchased).isLessThanOrEqualTo(1);
        assertThat(salesCount()).isEqualTo((int) purchased);
        if (statuses.get(1) == 200) {
            assertThat(order(b).getStatus()).isEqualTo(OrderStatus.PAID);
        } else {
            assertThat(statuses.get(1)).isEqualTo(409);
            // 교착으로 난 일반 409(다른 요청과 겹쳤습니다)와 구별한다.
            assertThat(responses.get(1).getContentAsString(StandardCharsets.UTF_8))
                    .contains("이미 구매한 상품입니다. 내 정보에서 내려받을 수 있습니다.");
            assertThat(order(b).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        }
    }

    @Test
    void payRefusesToJoinAnOuterTransaction() {
        long id = orderService.create(buyer.getId(), tier.getId());

        assertThatThrownBy(() -> new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> orderService.pay(id, buyer.getId(), true)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("READ COMMITTED");

        assertThat(paymentGateway.confirms()).isEmpty();
        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void refundByOneBuyerAndPaymentByAnotherOfTheSameProductBothSucceed() throws Exception {
        User other = testUsers.create("other@example.com", "이서연");
        long a = orderService.create(buyer.getId(), tier.getId());
        orderService.pay(a, buyer.getId(), true);
        long b = orderService.create(other.getId(), tier.getId());

        List<Integer> statuses = Races.run(List.<Callable<Integer>>of(
                () -> refund(buyer, a).andReturn().getResponse().getStatus(),
                () -> pay(other, b, true).andReturn().getResponse().getStatus()));

        assertThat(statuses).containsExactly(200, 200);
        assertThat(order(a).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(order(b).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(salesCount()).isEqualTo(1);
    }

    @Test
    void deactivatedTierRefusesBothNewAndPendingOrders() throws Exception {
        long pending = orderId(buyer, tier.getId());
        tier.deactivate();
        tiers.save(tier);

        createOrder(buyer, tier.getId()).andExpect(status().isConflict());
        pay(buyer, pending, true).andExpect(status().isConflict());
        assertThat(order(pending).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.confirms()).isEmpty();
    }

    @Test
    void refundedOrderCannotBePaidAgain() throws Exception {
        long id = orderId(buyer, tier.getId());
        pay(buyer, id, true).andExpect(status().isOk());
        Order paid = order(id);
        paid.refund(LocalDateTime.now(clock));
        orders.save(paid);

        pay(buyer, id, true).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("환불된 주문입니다. 다시 구매하려면 상품 화면에서 주문해 주세요."));
    }

    @Test
    void approvalIsCancelledWhenSavingThePaymentFails() throws Exception {
        paymentGateway.useTransactionId("duplicate-tx");
        long first = orderId(buyer, tier.getId());
        pay(buyer, first, true).andExpect(status().isOk());

        User other = testUsers.create("other@example.com", "다른구매자");
        long second = orderId(other, tier.getId());
        pay(other, second, true).andExpect(status().isConflict());

        assertThat(order(second).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(licenses.findByOrderId(second)).isEmpty();
        assertThat(paymentGateway.refunds()).containsExactly(new FakePaymentGateway.Refund("duplicate-tx", 29_990));
        assertThat(salesCount()).isEqualTo(1);
    }
}
