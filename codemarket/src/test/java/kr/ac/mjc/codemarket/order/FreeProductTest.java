package kr.ac.mjc.codemarket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.Map;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.support.Races;
import java.util.List;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** 무료 라이선스("무료로 받기"). 0원 주문을 결제 없이 바로 구매 확정으로 만든다. */
class FreeProductTest extends IntegrationTestBase {

    @Autowired
    private OrderRepository orders;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private OrderQueryService orderQueries;
    @Autowired
    private OrderService orderService;

    private User seller;
    private User buyer;
    private Product free;
    private LicenseTier freeTier;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        free = testProducts.published(seller, "무료 도구", 0);
        freeTier = testProducts.firstTier(free);
    }

    private ResultActions claim(User as, Long tierId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("licenseTierId", tierId);
        var request = post("/api/orders/free").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(body));
        return mvc.perform(as == null ? request : request.with(user(testUsers.principal(as))));
    }

    @Test
    void claimingCreatesAConfirmedZeroWonOrderWithALicenseAndNoPayment() throws Exception {
        String response = claim(buyer, freeTier.getId()).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long orderId = ((Number) JsonPath.read(response, "$.data.id")).longValue();

        Order order = orders.findById(orderId).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getAmount()).isZero();
        assertThat(order.getFeeAmount()).isZero();
        assertThat(order.getPaidAt()).isNotNull();
        assertThat(order.getConfirmedAt()).isNotNull();
        assertThat(order.getRefundPolicyAgreedAt()).isNull();
        assertThat(licenses.findByOrderId(orderId)).hasValueSatisfying(l -> assertThat(l.getLicenseKey()).isNotBlank());
        assertThat(payments.count()).isZero();
        assertThat(products.findById(free.getId()).orElseThrow().getSalesCount()).isEqualTo(1);
        assertThat(orderQueries.hasPurchased(buyer.getId(), free.getId())).isTrue();
    }

    @Test
    void claimedProductAppearsInPurchasesAndCanBeDownloadedButNotRefunded() throws Exception {
        claim(buyer, freeTier.getId()).andExpect(status().isOk());
        ProductVersion version = versions.findByProductIdOrderByIdDesc(free.getId()).getFirst();

        mvc.perform(get("/api/products/" + free.getId() + "/versions/" + version.getId() + "/download").with(user(testUsers.principal(buyer))))
                .andExpect(status().isOk());
        mvc.perform(get("/me").with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(containsString("무료 도구"), containsString("받음 · "), containsString("· 무료</div>"), not(containsString("data-refund")))));
        Order order = orders.findAll().getFirst();
        mvc.perform(post("/api/orders/" + order.getId() + "/refund").with(user(testUsers.principal(buyer))).with(csrf()))
                .andExpect(status().isConflict());
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void secondClaimOfTheSameProductIsConflict() throws Exception {
        claim(buyer, freeTier.getId()).andExpect(status().isOk());
        claim(buyer, freeTier.getId()).andExpect(status().isConflict());
        assertThat(orders.count()).isEqualTo(1);
        assertThat(licenses.count()).isEqualTo(1);
        assertThat(products.findById(free.getId()).orElseThrow().getSalesCount()).isEqualTo(1);
    }

    @Test
    void anotherFreeTierOfAlreadyClaimedProductIsConflict() throws Exception {
        LicenseTier other = testProducts.tier(free, LicenseTierType.COMMERCIAL, 0, null);
        claim(buyer, freeTier.getId()).andExpect(status().isOk());
        claim(buyer, other.getId()).andExpect(status().isConflict());
    }

    @Test
    void sellerCannotClaimOwnProduct() throws Exception {
        claim(seller, freeTier.getId()).andExpect(status().isForbidden());
        assertThat(orders.count()).isZero();
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        claim(null, freeTier.getId()).andExpect(status().isUnauthorized());
        assertThat(orders.count()).isZero();
    }

    @Test
    void paidTierCannotBeClaimedForFree() throws Exception {
        Product paid = testProducts.published(seller, "유료 도구", 29_000);
        LicenseTier paidTier = testProducts.firstTier(paid);

        claim(buyer, paidTier.getId()).andExpect(status().isBadRequest());
        assertThat(orders.count()).isZero();
        assertThat(licenses.count()).isZero();
        assertThat(orderQueries.hasPurchased(buyer.getId(), paid.getId())).isFalse();
        assertThat(products.findById(paid.getId()).orElseThrow().getSalesCount()).isZero();
    }

    @Test
    void paidTierNextToAFreeOneStillNeedsPayment() throws Exception {
        LicenseTier commercial = testProducts.tier(free, LicenseTierType.COMMERCIAL, 50_000, null);
        claim(buyer, commercial.getId()).andExpect(status().isBadRequest());
        assertThat(orders.count()).isZero();
    }

    @Test
    void tierRepricedAfterThePageWasShownIsStillRejected() throws Exception {
        freeTier.changePrice(5_000);
        tiers.save(freeTier);
        claim(buyer, freeTier.getId()).andExpect(status().isBadRequest());
        assertThat(orders.count()).isZero();
    }

    @Test
    void unknownTierIsNotFoundAndMissingTierIsBadRequest() throws Exception {
        claim(buyer, 999_999L).andExpect(status().isNotFound());
        claim(buyer, null).andExpect(status().isBadRequest());
    }

    @Test
    void hiddenProductIsNotFoundAndStoppedTierIsConflict() throws Exception {
        Product hidden = testProducts.published(seller, "숨긴 무료", 0);
        LicenseTier hiddenTier = testProducts.firstTier(hidden);
        hidden.hide();
        products.save(hidden);
        claim(buyer, hiddenTier.getId()).andExpect(status().isNotFound());

        freeTier.deactivate();
        tiers.save(freeTier);
        claim(buyer, freeTier.getId()).andExpect(status().isConflict());
        assertThat(orders.count()).isZero();
    }

    @Test
    void zeroWonOrderCannotGoThroughCheckout() throws Exception {
        mvc.perform(post("/api/orders").with(user(testUsers.principal(buyer))).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"licenseTierId\":" + freeTier.getId() + "}"))
                .andExpect(status().isBadRequest());
        assertThat(orders.count()).isZero();
    }

    @Test
    void productPageShowsFreeLabelsAndClaimButton() throws Exception {
        mvc.perform(get("/products/" + free.getId()).with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(
                        containsString("data-free-claim"),
                        containsString("data-free=\"true\""),
                        containsString("무료로 받기"),
                        containsString("<b>무료</b>"))));
        Product paid = testProducts.published(seller, "유료 도구", 29_000);
        mvc.perform(get("/products/" + paid.getId()).with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(containsString("data-free=\"false\""), containsString("₩29,000"), not(containsString("data-free-claim")))));
    }

    @Test
    void sellerListShowsFreeAsLowestPrice() throws Exception {
        mvc.perform(get("/seller/products").with(user(testUsers.principal(seller))))
                .andExpect(content().string(containsString("data-label=\"최저가\">무료<")));
    }

    @Test
    void paidOnlyPageAndMixedPageRenderTheRightInitialState() throws Exception {
        LicenseTier commercial = testProducts.tier(free, LicenseTierType.COMMERCIAL, 50_000, null);
        assertThat(commercial.getId()).isNotNull();
        mvc.perform(get("/products/" + free.getId()).with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(
                        containsString("data-free-claim"),
                        containsString(">무료로 받기</button>"),
                        containsString("padding:10px 12px\" hidden"))));

        Product paid = testProducts.published(seller, "유료 도구", 29_000);
        mvc.perform(get("/products/" + paid.getId()).with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(
                        containsString(">구매하기</button>"),
                        not(containsString("padding:10px 12px\" hidden")),
                        containsString("small muted\">부터</span>"))));
    }

    @Test
    void loggedOutVisitorSeesLoginAndClaimLabel() throws Exception {
        mvc.perform(get("/products/" + free.getId()))
                .andExpect(content().string(containsString(">로그인하고 무료로 받기</a>")));
    }

    @Test
    void mobileBarShowsFreeWithoutFromSuffix() throws Exception {
        mvc.perform(get("/products/" + free.getId()).with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(
                        containsString("<div class=\"bottom-bar-sum\"><b>무료</b>"),
                        not(containsString("small muted\">부터</span>")))));
    }

    @Test
    void simultaneousClaimsOfTheSameProductGiveExactlyOneLicense() throws Exception {
        List<Integer> statuses = Races.run(List.<Callable<Integer>>of(
                () -> claim(buyer, freeTier.getId()).andReturn().getResponse().getStatus(),
                () -> claim(buyer, freeTier.getId()).andReturn().getResponse().getStatus()));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(orders.count()).isEqualTo(1);
        assertThat(licenses.count()).isEqualTo(1);
        assertThat(products.findById(free.getId()).orElseThrow().getSalesCount()).isEqualTo(1);
    }

    @Test
    void freeClaimRacingAPaidPaymentOfTheSameProductLeavesOneLicense() throws Exception {
        LicenseTier commercial = testProducts.tier(free, LicenseTierType.COMMERCIAL, 50_000, null);
        long orderId = orderService.create(buyer.getId(), commercial.getId());

        List<Integer> statuses = Races.run(List.<Callable<Integer>>of(
                () -> claim(buyer, freeTier.getId()).andReturn().getResponse().getStatus(),
                () -> mvc.perform(post("/api/orders/" + orderId + "/pay").with(user(testUsers.principal(buyer))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refundPolicyAgreed\":true}"))
                        .andReturn().getResponse().getStatus()));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(licenses.count()).isEqualTo(1);
        assertThat(products.findById(free.getId()).orElseThrow().getSalesCount()).isEqualTo(1);
        long purchased = orders.findAll().stream()
                .filter(o -> o.getStatus() == OrderStatus.PAID || o.getStatus() == OrderStatus.CONFIRMED).count();
        assertThat(purchased).isEqualTo(1);
    }
}
