package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.StringUtils;

/** 모든 화면이 함께 쓰는 레이아웃: 파비콘, 화면마다 하나인 본문 영역(main), 좁은 화면의 테마 전환 버튼, 공통 CSS의 여백과 탭. */
class LayoutTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void theFaviconIsServedAndTheIcoAddressLeadsToIt() throws Exception {
        mvc.perform(get("/images/favicon.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andExpect(content().string(containsString("<svg")));
        mvc.perform(get("/favicon.ico"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/images/favicon.svg"));
    }

    @Test
    void theHeaderHasASearchButtonForNarrowScreens() throws Exception {
        assertThat(page(get("/home")))
                .contains("<button type=\"button\" class=\"icon-btn gnb-search-btn\" aria-label=\"검색\" aria-controls=\"gnb-search\" aria-expanded=\"false\" data-search-toggle>")
                .contains("id=\"gnb-search\"");
    }

    @Test
    void theHeaderLinksTheFaviconAndPutsAThemeToggleInTheMobileMenu() throws Exception {
        assertThat(page(get("/")))
                .contains("<link rel=\"icon\" type=\"image/svg+xml\" href=\"/images/favicon.svg\">")
                .doesNotContain("href=\"data:,\"")
                .contains("aria-controls=\"gnb-menu\" aria-expanded=\"false\" data-menu-toggle", "menu-icon-open", "menu-icon-close", "<nav class=\"gnb-menu\" id=\"gnb-menu\"")
                .contains("<button type=\"button\" class=\"gnb-theme\" data-theme-toggle><span aria-hidden=\"true\"><svg class=\"icon\" aria-hidden=\"true\" focusable=\"false\"><use href=\"/images/icons.svg#i-theme\"/></svg></span> 다크 모드 전환</button>");
    }

    @Test
    void everyPageHasExactlyOneMainLandmark() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        long roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        long contractId = outsourcing.draftContract(roomId);

        List<String> publicPages = List.of("/", "/home", "/market", "/products/" + product.getId(), "/products/" + product.getId() + "/issues",
                "/ai/estimate", "/creators/" + seller.getId(), "/outsourcing", "/login", "/join", "/password/forgot");
        for (String path : publicPages) {
            assertThat(StringUtils.countOccurrencesOf(page(get(path)), "<main")).as(path).isEqualTo(1);
        }
        List<String> clientPages = List.of("/chat", "/chat/" + roomId, "/contracts/" + contractId, "/me", "/notifications", "/outsourcing/new");
        for (String path : clientPages) {
            assertThat(StringUtils.countOccurrencesOf(page(get(path).with(user(testUsers.principal(client)))), "<main")).as(path).isEqualTo(1);
        }
        List<String> sellerPages = List.of("/seller/products", "/seller/products/new", "/seller/products/" + product.getId() + "/edit");
        for (String path : sellerPages) {
            assertThat(StringUtils.countOccurrencesOf(page(get(path).with(user(testUsers.principal(seller)))), "<main")).as(path).isEqualTo(1);
        }
    }

    /** CSS는 브라우저로 확인하고, 여기서는 고친 규칙이 되돌아가지 않았는지만 본다. */
    @Test
    void theStyleSheetKeepsSidePaddingTabsWithoutAVerticalScrollbarAndTheMobileToggle() throws Exception {
        assertThat(page(get("/css/style.css")))
                .contains(".page { padding-top: 32px; padding-bottom: 64px; }").doesNotContain(".page { padding: 32px 0 64px; }")
                .contains(".container { padding-left: 16px; padding-right: 16px; }")
                .contains("box-shadow: inset 0 -1px 0 var(--border); margin-bottom: 24px; overflow-x: auto; overflow-y: hidden; }")
                .doesNotContain("margin-bottom: -1px")
                .contains(".gnb-theme { display: none; }", ".gnb-theme { display: block;")
                .contains("[data-theme=\"dark\"] {\n  color-scheme: dark;");
    }

    /** 모바일 규칙은 미디어 쿼리 안에만 있다. 입력칸 16px가 PC로 새지 않는지 본다. */
    @Test
    void mobileInputSizeStaysInsideTheNarrowScreenRule() throws Exception {
        String css = page(get("/css/style.css"));
        String rule = ".input, .select, .textarea { font-size: 16px; }";
        int narrow = css.lastIndexOf("@media (max-width: 720px)");
        int end = css.indexOf("@media print");
        assertThat(narrow).isPositive();
        assertThat(css.indexOf(rule)).isGreaterThan(narrow).isEqualTo(css.lastIndexOf(rule));
        assertThat(end).isGreaterThan(css.indexOf(rule));
        // 기본 규칙(미디어 쿼리 밖)에 14px가 있어야 PC가 그대로다.
        int base = css.indexOf(".input, .select, .textarea {");
        assertThat(base).isNotNegative().isLessThan(css.indexOf("@media (max-width: 1100px)"));
        assertThat(css.substring(base, css.indexOf("}", base))).contains("font-size: 14px");
    }

    /** 돋보기 버튼의 기본 숨김은 .icon-btn { display: grid } 뒤에 와야 PC에서 진다. */
    @Test
    void searchButtonIsHiddenOnDesktopBecauseItComesAfterIconBtn() throws Exception {
        String css = page(get("/css/style.css"));
        int hide = css.indexOf(".gnb-search-btn { display: none; }");
        assertThat(hide).isNotNegative().isGreaterThan(css.indexOf(".icon-btn {"));
        assertThat(hide).isLessThan(css.indexOf("@media (max-width: 1100px)"));
        assertThat(css.indexOf(".gnb-search-btn { display: grid; }")).isGreaterThan(hide);
    }
}
