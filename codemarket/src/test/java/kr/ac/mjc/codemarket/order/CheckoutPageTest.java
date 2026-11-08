package kr.ac.mjc.codemarket.order;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class CheckoutPageTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;

    private User buyer;
    private Product product;
    private LicenseTier tier;
    private long orderId;

    @BeforeEach
    void setUp() {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", 29_000, p -> {
        });
        tier = testProducts.firstTier(product);
        orderId = orderService.create(buyer.getId(), tier.getId());
    }

    private ResultActions open(User as) throws Exception {
        return mvc.perform(get("/checkout/" + orderId).with(user(testUsers.principal(as))));
    }

    @Test
    void buyerSeesOrderAmountsAndMockPaymentNotice() throws Exception {
        open(buyer)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("ExcelBot Pro"),
                        containsString("라이선스 키 · 1대"),
                        containsString("판매자 박지훈"),
                        containsString("테스트 결제입니다. 실제로 결제되지 않습니다."),
                        containsString("모의 결제"),
                        containsString("₩26,364"),
                        containsString("₩2,636"),
                        containsString("₩29,000 결제하기"),
                        containsString("data-order-id=\"" + orderId + "\""),
                        containsString("id=\"refund-agree\""),
                        containsString("전자상거래법 제17조 제2항"),
                        containsString("href=\"/products/" + product.getId() + "\""),
                        containsString("/js/checkout.js"),
                        not(containsString("토스페이먼츠")))));
    }

    @Test
    void checkoutHasABottomPayBarPointingAtThePayBox() throws Exception {
        open(buyer).andExpect(content().string(allOf(
                containsString("data-bottom-bar"),
                containsString("data-target=\"#pay-box\""),
                containsString("data-scroll=\"#pay-agree\""),
                containsString("data-watch=\"[data-pay]\""),
                containsString("data-bar-focus=\"#refund-agree\""),
                containsString("id=\"pay-agree\""),
                containsString("href=\"#pay-agree\""),
                containsString("id=\"pay-box\""),
                containsString("<b>₩29,000</b>"))));
    }

    @Test
    void blockedCheckoutHasNoBottomPayBar() throws Exception {
        tier.deactivate();
        tiers.save(tier);
        open(buyer).andExpect(content().string(not(containsString("data-bottom-bar"))));
    }

    @Test
    void othersCannotSeeTheOrder() throws Exception {
        open(testUsers.create("stranger@example.com", "다른회원")).andExpect(status().isNotFound());
        mvc.perform(get("/checkout/999999").with(user(testUsers.principal(buyer)))).andExpect(status().isNotFound());
    }

    @Test
    void paidOrderGoesToPurchaseHistory() throws Exception {
        orderService.pay(orderId, buyer.getId(), true);
        open(buyer).andExpect(redirectedUrl("/me#purchases"));
    }

    @Test
    void inactiveTierBlocksPayment() throws Exception {
        tier.deactivate();
        tiers.save(tier);
        open(buyer).andExpect(content().string(allOf(
                containsString("판매를 멈춘 라이선스입니다. 상품 페이지에서 다시 골라 주세요."), not(containsString("data-pay")))));
    }

    @Test
    void alreadyOwnedProductBlocksPaymentOfAnotherPendingTier() throws Exception {
        LicenseTier commercial = testProducts.tier(product, LicenseTierType.KEY, 59_000, 3);
        long other = orderService.create(buyer.getId(), commercial.getId());
        orderService.pay(other, buyer.getId(), true);

        open(buyer).andExpect(content().string(allOf(
                containsString(OrderService.ALREADY_BOUGHT), not(containsString("data-pay")))));
    }

    @Test
    void priceChangeOrHiddenProductBlocksPayment() throws Exception {
        tier.changePrice(35_000);
        tiers.save(tier);
        open(buyer)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요."), not(containsString("data-pay")))));

        tier.changePrice(29_000);
        tiers.save(tier);
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hide();
        products.save(hidden);
        open(buyer).andExpect(content().string(allOf(containsString("지금은 판매하지 않는 상품입니다."), not(containsString("data-pay")))));
    }
}
