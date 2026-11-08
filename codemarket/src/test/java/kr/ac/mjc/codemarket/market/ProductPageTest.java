package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.dto.ProductDetail;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class ProductPageTest extends IntegrationTestBase {

    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private OrderService orderService;

    private User seller;
    private Product product;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        product = testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", 29_000,
                p -> p.updateDetails(ProductCategory.AUTOMATION, "ExcelBot Pro", "엑셀 반복작업 자동화",
                        "## 주요 기능\n- 녹화\n\n<script>alert(1)</script>\n\n[위험](javascript:alert(1))", "https://example.com/demo",
                        List.of(), List.of("Windows"), List.of("C#")));
    }

    private ProductDetail detail(MockHttpServletRequestBuilder request) throws Exception {
        return (ProductDetail) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("detail");
    }

    private String path() {
        return "/products/" + product.getId();
    }

    @Test
    void descriptionIsRenderedAsSafeMarkdown() throws Exception {
        mvc.perform(get(path()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<h2>주요 기능</h2>"),
                        containsString("<li>녹화</li>"),
                        containsString("&lt;script&gt;alert(1)&lt;/script&gt;"),
                        not(containsString("<script>alert(1)")),
                        not(containsString("javascript:alert")),
                        containsString("엑셀 반복작업 자동화"),
                        containsString("href=\"https://example.com/demo\""))));
    }

    @Test
    void anonymousIsAskedToLogInAndComeBack() throws Exception {
        assertThat(detail(get(path())).buyState()).isEqualTo("LOGIN");
        mvc.perform(get(path()))
                .andExpect(content().string(allOf(
                        containsString("로그인하고 구매하기"),
                        containsString("href=\"/login?next=/products/" + product.getId() + "\""),
                        not(containsString("data-buy")))));
    }

    @Test
    void buyerSeesActiveTiersCheapestFirst() throws Exception {
        testProducts.tier(product, LicenseTierType.KEY, 59_000, 3);
        LicenseTier stopped = testProducts.tier(product, LicenseTierType.KEY, 99_000, null);
        stopped.deactivate();
        tiers.save(stopped);
        User buyer = testUsers.create("buyer@example.com", "김민준");

        ProductDetail detail = detail(get(path()).with(user(testUsers.principal(buyer))));
        assertThat(detail.buyState()).isEqualTo("BUY");
        assertThat(detail.tiers()).extracting(ProductDetail.Tier::label).containsExactly("라이선스 키 · 1대", "라이선스 키 · 3대");

        mvc.perform(get(path()).with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(
                        containsString("data-buy"),
                        containsString("name=\"license\" value=\"" + testProducts.firstTier(product).getId() + "\" checked"),
                        containsString("₩59,000"),
                        not(containsString("₩99,000")),
                        containsString("/js/product.js"))));
    }

    @Test
    void productPageHasABottomBuyBarWithTheLowestPrice() throws Exception {
        LicenseTier second = testProducts.tier(product, LicenseTierType.KEY, 59_000, 3);
        mvc.perform(get(path()))
                .andExpect(content().string(allOf(
                        containsString("data-bottom-bar"),
                        containsString("data-target=\"#buy-box\""),
                        containsString("data-watch=\"#buy-box [data-cta]\""),
                        containsString("data-bar-focus=\"#buy-box [data-cta]\""),
                        containsString("<b>₩29,000</b>"),
                        containsString("id=\"buy-box\""))));
        assertThat(detail(get(path())).minPrice()).isEqualTo(29_000L);

        LicenseTier first = testProducts.firstTier(product);
        first.deactivate();
        tiers.save(first);
        second.deactivate();
        tiers.save(second);
        mvc.perform(get(path())).andExpect(content().string(not(containsString("data-bottom-bar"))));
    }

    @Test
    void ownerDoesNotGetABuyBar() throws Exception {
        mvc.perform(get(path()).with(user(testUsers.principal(seller))))
                .andExpect(content().string(not(containsString("data-bottom-bar"))));
    }

    @Test
    void ownerAndPastBuyerGetOtherButtons() throws Exception {
        assertThat(detail(get(path()).with(user(testUsers.principal(seller)))).buyState()).isEqualTo("OWNER");

        User buyer = testUsers.create("buyer@example.com", "김민준");
        long orderId = orderService.create(buyer.getId(), testProducts.firstTier(product).getId());
        orderService.pay(orderId, buyer.getId(), true);
        assertThat(detail(get(path()).with(user(testUsers.principal(buyer)))).buyState()).isEqualTo("PURCHASED");
        mvc.perform(get(path()).with(user(testUsers.principal(buyer))))
                .andExpect(content().string(not(containsString("data-bottom-bar"))));
    }

    @Test
    void unpublishedProductIsOnlyForSellerAndAdmin() throws Exception {
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hide();
        products.save(hidden);

        mvc.perform(get(path())).andExpect(status().isNotFound());
        mvc.perform(get(path()).with(user(testUsers.principal(testUsers.create("buyer@example.com", "김민준")))))
                .andExpect(status().isNotFound());

        mvc.perform(get(path()).with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("마켓에 보이지 않습니다")));
        ProductDetail asAdmin = detail(get(path()).with(user(testUsers.principal(testUsers.createAdmin("admin@example.com", "운영자")))));
        assertThat(asAdmin.buyState()).isEqualTo("UNAVAILABLE");
    }

    @Test
    void reviewTabIsAPlaceholderForTeammateScript() throws Exception {
        mvc.perform(get(path()))
                .andExpect(content().string(allOf(
                        containsString("<div id=\"reviews\" data-product-id=\"" + product.getId() + "\"></div>"),
                        containsString("src=\"/js/review.js\""),
                        containsString("href=\"/products/" + product.getId() + "/issues\""))));
    }

    @Test
    void versionsNewestFirstAndRelatedProductsFromSameCategory() throws Exception {
        testProducts.version(product, "1.1.0");
        Product sameCategory = testProducts.published(seller, "같은 카테고리", 10_000);
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.GAME, "다른 카테고리", 10_000, p -> {
        });

        ProductDetail detail = detail(get(path()));
        assertThat(detail.versions()).extracting(ProductDetail.Version::version).containsExactly("1.1.0", "1.0.0");
        assertThat(detail.latestVersion()).isEqualTo("1.1.0");
        assertThat(detail.related()).extracting(ProductCard::title).containsExactly("같은 카테고리");
        assertThat(detail.seller().productCount()).isEqualTo(3);

        mvc.perform(get(path()))
                .andExpect(content().string(allOf(
                        containsString("1.1.0 변경 내용"),
                        containsString("href=\"/products/" + sameCategory.getId() + "\""),
                        containsString("href=\"/creators/" + seller.getId() + "\""))));
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        mvc.perform(get("/products/999999")).andExpect(status().isNotFound());
    }
}
