package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.SellerProductPage;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class SellerProductPagesTest extends IntegrationTestBase {

    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;

    private User seller;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private ResultActions open(String path, User as) throws Exception {
        return mvc.perform(get(path).with(user(testUsers.principal(as))));
    }

    private Product draft(User owner, String title) {
        Product product = new Product(owner, ProductType.SOURCE, ProductCategory.AUTOMATION, title, "요약", "설명");
        product.updateMinPrice(10_000);
        return products.save(product);
    }

    private SellerProductPage list(String path) throws Exception {
        return (SellerProductPage) open(path, seller).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("page");
    }

    @Test
    void buyerCannotOpenSellerPages() throws Exception {
        User buyer = testUsers.create("buyer@example.com", "구매자");
        open("/seller/products", buyer).andExpect(status().isForbidden());
        open("/seller/products/new", buyer).andExpect(status().isForbidden());
    }

    @Test
    void listShowsOnlyMyProductsWithActionsPerStatus() throws Exception {
        Product draft = draft(seller, "임시 상품");
        Product published = testProducts.published(seller, "공개 상품", 29_000);
        Product rejected = draft(seller, "반려 상품");
        rejected.submit(false, LocalDateTime.now(clock));
        rejected.reject("설명이 부족합니다.");
        products.save(rejected);
        testProducts.published(testUsers.createSeller("other@example.com", "다른판매자"), "남의 상품", 10_000);

        SellerProductPage page = list("/seller/products");
        assertThat(page.rows()).extracting(SellerProductPage.Row::title).containsExactly("반려 상품", "공개 상품", "임시 상품");
        assertThat(page.tabs().getFirst().count()).isEqualTo(3);

        open("/seller/products", seller)
                .andExpect(content().string(allOf(
                        containsString("반려 사유: 설명이 부족합니다."),
                        containsString("data-product-id=\"" + draft.getId() + "\""),
                        containsString("data-product-action=\"submit\""),
                        containsString("data-product-action=\"hide\""),
                        containsString("href=\"/seller/products/" + published.getId() + "/edit#version\""),
                        containsString("/js/seller-product.js"),
                        containsString("class=\"table seller-table\""),
                        containsString("data-label=\"최저가\""),
                        containsString("data-label=\"판매\""),
                        not(containsString("남의 상품")))));
    }

    @Test
    void statusTabFiltersRows() throws Exception {
        draft(seller, "임시 상품");
        testProducts.published(seller, "공개 상품", 29_000);

        SellerProductPage page = list("/seller/products?status=DRAFT");
        assertThat(page.rows()).extracting(SellerProductPage.Row::title).containsExactly("임시 상품");
        assertThat(page.tabs()).filteredOn(SellerProductPage.StatusTab::active).extracting(SellerProductPage.StatusTab::value).containsExactly("DRAFT");
        assertThat(list("/seller/products?status=WRONG").rows()).hasSize(2);
    }

    @Test
    void emptyListInvitesFirstProduct() throws Exception {
        open("/seller/products", seller)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("아직 등록한 상품이 없습니다."), containsString("href=\"/seller/products/new\""))));
    }

    @Test
    void newFormOffersBothTypesAndTheirTiers() throws Exception {
        open("/seller/products/new", seller)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"product-form\""),
                        containsString("name=\"type\" value=\"EXECUTABLE\" checked"),
                        containsString("data-tier-group=\"EXECUTABLE\""),
                        containsString("data-tier-group=\"SOURCE\" hidden"),
                        containsString("라이선스 키 · 3대"),
                        containsString("data-device-limit=\"3\""),
                        containsString("상업용"),
                        containsString("value=\"Android\""),
                        containsString("판매 수수료 <span>15</span>%"),
                        containsString("data-action=\"submit\""),
                        not(containsString("data-action=\"upload-version\"")))));
    }

    @Test
    void editFormShowsSavedValues() throws Exception {
        long imageId = testProducts.image(seller).getId();
        Product product = testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.UTILITY, "ExcelBot Pro", 29_000,
                p -> p.updateDetails(ProductCategory.UTILITY, "ExcelBot Pro", "엑셀 자동화", "## 기능", "https://example.com/demo",
                        List.of(imageId), List.of("Windows"), List.of("C#", ".NET")));
        LicenseTier three = testProducts.tier(product, LicenseTierType.KEY, 59_000, 3);
        three.deactivate();
        tiers.save(three);

        open("/seller/products/" + product.getId() + "/edit", seller)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("value=\"ExcelBot Pro\""),
                        containsString("value=\"https://example.com/demo\""),
                        containsString("data-file-id=\"" + imageId + "\""),
                        containsString("type=\"hidden\" name=\"type\" value=\"EXECUTABLE\""),
                        containsString("value=\"59000\""),
                        containsString("data-tech=\".NET\""),
                        containsString("v1.0.0"),
                        containsString("data-action=\"upload-version\""),
                        containsString("저장하고 다시 심사 받기"),
                        not(containsString("data-tier-group=\"SOURCE\"")))));
    }

    @Test
    void othersProductEditIsNotFound() throws Exception {
        Product product = testProducts.published(testUsers.createSeller("other@example.com", "다른판매자"), "남의 상품", 10_000);
        open("/seller/products/" + product.getId() + "/edit", seller).andExpect(status().isNotFound());
        open("/seller/products/999999/edit", seller).andExpect(status().isNotFound());
    }

    @Test
    void productInReviewIsReadOnly() throws Exception {
        Product product = draft(seller, "심사 상품");
        product.submit(false, LocalDateTime.now(clock));
        products.save(product);

        open("/seller/products/" + product.getId() + "/edit", seller)
                .andExpect(content().string(allOf(
                        containsString("심사 중입니다."),
                        containsString("<fieldset class=\"plain-fieldset\" disabled=\"disabled\">"),
                        not(containsString("data-action=\"save\"")))));
    }

    @Test
    void rejectedFormShowsReason() throws Exception {
        Product product = draft(seller, "반려 상품");
        product.submit(false, LocalDateTime.now(clock));
        product.reject("스크린샷이 흐립니다.");
        products.save(product);

        open("/seller/products/" + product.getId() + "/edit", seller)
                .andExpect(content().string(allOf(containsString("스크린샷이 흐립니다."), containsString("data-action=\"submit\""))));
    }
}
