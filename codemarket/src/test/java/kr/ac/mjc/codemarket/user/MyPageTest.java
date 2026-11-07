package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.dto.PurchaseView;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

class MyPageTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private ProductRepository products;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private TransactionTemplate tx;

    private User seller;
    private User buyer;
    private Product product;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
    }

    private long paidOrder(User who, Product what) {
        long id = orderService.create(who.getId(), testProducts.firstTier(what).getId());
        orderService.pay(id, who.getId(), true);
        return id;
    }

    private ResultActions open(User as) throws Exception {
        return mvc.perform(get("/me").with(user(testUsers.principal(as))));
    }

    @SuppressWarnings("unchecked")
    private List<PurchaseView> purchaseViews(User as) throws Exception {
        return (List<PurchaseView>) open(as).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("purchases");
    }

    @Test
    void anonymousGoesToLogin() throws Exception {
        mvc.perform(get("/me")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void paidPurchaseShowsMaskedKeyRefundAndDownload() throws Exception {
        long orderId = paidOrder(buyer, product);
        String key = licenses.findByOrderId(orderId).orElseThrow().getLicenseKey();
        ProductVersion version = testProducts.version(product, "0.9.0");

        open(buyer)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("****-****-****-" + key.substring(15)),
                        not(containsString(key)),
                        containsString("라이선스 번호"),
                        containsString("구매 확정 전"),
                        containsString("data-refund"),
                        containsString("data-reveal"),
                        containsString("data-confirm-download=\"true\""),
                        containsString("href=\"/api/products/" + product.getId() + "/versions/" + version.getId() + "/download\""),
                        containsString("2026-11-23"),
                        containsString("/js/mypage.js"))));
    }

    @Test
    void confirmedPurchaseHasNoRefundButton() throws Exception {
        long orderId = paidOrder(buyer, product);
        purchases.revealLicense(orderId, buyer.getId());

        PurchaseView view = purchaseViews(buyer).getFirst();
        assertThat(view.statusLabel()).isEqualTo("구매 확정");
        assertThat(view.refundable()).isFalse();
        open(buyer).andExpect(content().string(allOf(not(containsString("data-refund")), containsString("data-confirmed=\"true\""))));
    }

    @Test
    void refundedPurchaseHasNoKeyOrDownload() throws Exception {
        long orderId = paidOrder(buyer, product);
        purchases.refund(orderId, buyer.getId());

        PurchaseView view = purchaseViews(buyer).getFirst();
        assertThat(view.statusLabel()).isEqualTo("환불됨");
        assertThat(view.maskedKey()).isNull();
        assertThat(view.downloadVersionId()).isNull();
        open(buyer).andExpect(content().string(allOf(
                containsString("환불한 주문입니다."),
                not(containsString("data-reveal")),
                not(containsString("data-download")))));
    }

    @Test
    void refundButtonDisappearsSevenDaysAfterPayment() throws Exception {
        paidOrder(buyer, product);
        clock.advance(Duration.ofDays(7));
        PurchaseView view = purchaseViews(buyer).getFirst();
        assertThat(view.status()).isEqualTo("PAID");
        assertThat(view.refundable()).isFalse();
    }

    @Test
    void newVersionAfterPurchaseIsMarkedAndOffered() throws Exception {
        paidOrder(buyer, product);
        clock.advance(Duration.ofDays(1));
        ProductVersion newer = testProducts.version(product, "1.1.0");

        PurchaseView view = purchaseViews(buyer).getFirst();
        assertThat(view.newVersion()).isTrue();
        assertThat(view.downloadVersionId()).isEqualTo(newer.getId());
        open(buyer).andExpect(content().string(containsString("새 버전 v1.1.0")));
    }

    @Test
    void onlyMyPaidOrdersAreListed() throws Exception {
        Product other = testProducts.published(seller, "다른 상품", 10_000);
        orderService.create(buyer.getId(), testProducts.firstTier(other).getId());
        paidOrder(testUsers.create("someone@example.com", "다른구매자"), product);
        assertThat(purchaseViews(buyer)).isEmpty();
        open(buyer).andExpect(content().string(containsString("아직 구매한 상품이 없습니다.")));

        paidOrder(buyer, product);
        assertThat(purchaseViews(buyer)).extracting(PurchaseView::productTitle).containsExactly("ExcelBot Pro");
    }

    @Test
    void hiddenProductIsListedWithoutLink() throws Exception {
        paidOrder(buyer, product);
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hide();
        products.save(hidden);

        assertThat(purchaseViews(buyer).getFirst().productVisible()).isFalse();
        open(buyer).andExpect(content().string(not(containsString("href=\"/products/" + product.getId() + "\""))));
    }

    @Test
    void settingsOfferSellerRegistrationToBuyers() throws Exception {
        open(buyer)
                .andExpect(content().string(allOf(
                        containsString("value=\"buyer@example.com\" disabled"),
                        containsString("data-mode=\"register\""),
                        containsString("data-action=\"change-password\""),
                        containsString("data-action=\"withdraw\""),
                        containsString("구매 내역과 라이선스 키에 더 이상 접근할 수 없습니다"))));
    }

    @Test
    void settingsShowSavedSellerProfile() throws Exception {
        tx.executeWithoutResult(status -> sellers.findByUserId(seller.getId()).orElseThrow()
                .update(SellerType.BUSINESS, "업무 자동화 전문", "소개", "https://example.com", false, 500_000L, 3_000_000L, List.of("Python", "C#")));

        open(seller)
                .andExpect(content().string(allOf(
                        containsString("data-mode=\"update\""),
                        containsString("value=\"업무 자동화 전문\""),
                        containsString("value=\"Python, C#\""),
                        containsString("name=\"sellerType\" value=\"BUSINESS\" checked"),
                        containsString("href=\"/seller/products\""))));
    }

    @Test
    void paidBannerAfterCheckout() throws Exception {
        mvc.perform(get("/me").param("paid", "").with(user(testUsers.principal(buyer))))
                .andExpect(content().string(containsString("결제를 마쳤습니다.")));
    }
}
