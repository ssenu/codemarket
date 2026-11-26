package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 좁은 화면(720px 이하)의 하단 탭 바, 헤더, /me의 휴대폰 전용 블록(스펙 2026-11-26-mobile-tabbar-design.md). 모양은 브라우저로 확인한다. */
class MobileNavigationTest extends IntegrationTestBase {

    private static final Pattern TAB = Pattern.compile("<a href=\"([^\"]+)\" class=\"tabbar-item");
    private static final Pattern ACTIVE = Pattern.compile("<a href=\"([^\"]+)\" class=\"tabbar-item active\" aria-current=\"page\"");

    @Autowired
    private TestOutsourcing outsourcing;

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static String tabBar(String html) {
        int start = html.indexOf("<nav class=\"tabbar\" aria-label=\"하단 메뉴\">");
        assertThat(start).as("탭 바가 있어야 한다").isNotNegative();
        return html.substring(start, html.indexOf("</nav>", start));
    }

    private static List<String> tabs(String bar) {
        return TAB.matcher(bar).results().map(m -> m.group(1)).toList();
    }

    private static List<String> active(String bar) {
        return ACTIVE.matcher(bar).results().map(m -> m.group(1)).toList();
    }

    @Test
    void guestsGetAiEstimateAndLoginTabs() throws Exception {
        String bar = tabBar(page(get("/market")));
        assertThat(tabs(bar)).containsExactly("/home", "/market", "/outsourcing", "/ai/estimate", "/login");
        assertThat(active(bar)).containsExactly("/market");
        assertThat(active(tabBar(page(get("/ai/estimate"))))).containsExactly("/ai/estimate");
        assertThat(active(tabBar(page(get("/policies/terms"))))).isEmpty();
    }

    @Test
    void membersGetChatAndMeTabs() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        String bar = tabBar(page(get("/home").with(user(testUsers.principal(member)))));
        assertThat(tabs(bar)).containsExactly("/home", "/market", "/outsourcing", "/chat", "/me");
        assertThat(active(bar)).containsExactly("/home");
        assertThat(bar).doesNotContain("tabbar-dot");
        assertThat(active(tabBar(page(get("/ai/estimate").with(user(testUsers.principal(member))))))).containsExactly("/outsourcing");
        assertThat(active(tabBar(page(get("/me").with(user(testUsers.principal(member))))))).containsExactly("/me");
    }

    @Test
    void sellerCenterLightsTheMeTab() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "이서연");

        assertThat(active(tabBar(page(get("/seller/products").with(user(testUsers.principal(seller))))))).containsExactly("/me");
    }

    @Test
    void chatTabShowsADotForUnreadChatsAndTheRoomHasNoTabBar() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        long roomId = outsourcing.inquiryRoom(client, seller);
        mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(seller))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", "안녕하세요")))).andExpect(status().isOk());

        String bar = tabBar(page(get("/chat").with(user(testUsers.principal(client)))));
        assertThat(active(bar)).containsExactly("/chat");
        assertThat(bar).contains("aria-label=\"채팅, 안 읽은 대화 1개\"", "<span class=\"tabbar-dot\" aria-hidden=\"true\"></span>");
        assertThat(page(get("/chat/" + roomId).with(user(testUsers.principal(client))))).doesNotContain("class=\"tabbar\"");
    }

    /** 탭 바는 기본(PC)에서 숨고 720px 이하 규칙에서만 보인다. */
    @Test
    void theTabBarIsHiddenOnDesktopAndShownOnlyInTheNarrowRule() throws Exception {
        String css = page(get("/css/style.css"));
        int base = css.indexOf(".tabbar { display: none; }");
        assertThat(base).isNotNegative().isLessThan(css.indexOf("@media (max-width: 1100px)"));
        int shown = css.indexOf(".tabbar { display: grid;");
        assertThat(shown).isGreaterThan(css.lastIndexOf("@media (max-width: 720px)")).isLessThan(css.indexOf("@media print"));
        assertThat(css.indexOf(".tabbar { display: grid;")).isEqualTo(css.lastIndexOf(".tabbar { display: grid;"));
        assertThat(css).contains("body:has(.bottom-bar) .tabbar, body:has(#product-form) .tabbar,", ".tabbar { display: none !important; }",
                "body:has(.tabbar):not(:has(.bottom-bar, #product-form)) { padding-bottom:");
    }

    /** 햄버거 메뉴는 없어졌다(주 메뉴는 탭 바). 헤더의 채팅 링크는 좁은 화면에서 숨기려고 gnb-chat 클래스를 단다. */
    @Test
    void theHeaderHasNoHamburgerAndMarksTheChatLink() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        String html = page(get("/home").with(user(testUsers.principal(member))));
        assertThat(html).doesNotContain("data-menu-toggle", "menu-icon-open", "class=\"gnb-theme\"")
                .contains("<a href=\"/chat\" class=\"icon-btn gnb-chat\"", "<nav class=\"gnb-menu\" id=\"gnb-menu\"");
        String css = page(get("/css/style.css"));
        assertThat(css).doesNotContain(".menu-toggle", "menu-open", ".gnb-theme")
                .contains(".gnb-actions [data-theme-toggle], .gnb-actions .gnb-chat, .gnb-actions .dropdown, .gnb-actions .btn { display: none; }");
    }

    /** /me에는 휴대폰에서만 보이는 바로가기 줄과 "화면과 로그아웃" 카드가 있다. 판매자·관리자 바로가기는 그 사람에게만. */
    @Test
    void myPageHasPhoneOnlyShortcutsAndAThemeAndLogoutCard() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        User admin = testUsers.createAdmin("admin@example.com", "운영자");

        String mine = page(get("/me").with(user(testUsers.principal(member))));
        assertThat(mine)
                .contains("<nav class=\"my-shortcuts\" aria-label=\"바로가기\">", "<a href=\"/notifications\" class=\"btn btn-outline btn-sm\" data-shortcut=\"notifications\">")
                .doesNotContain("data-shortcut=\"seller\"", "data-shortcut=\"admin\"")
                .contains("<button type=\"button\" class=\"theme-switch\" data-theme-toggle aria-pressed=\"false\">",
                        "<form action=\"/logout\" method=\"post\" class=\"my-logout\">");
        int logout = mine.indexOf("<form action=\"/logout\" method=\"post\" class=\"my-logout\">");
        assertThat(mine.substring(logout, mine.indexOf("</form>", logout))).contains("name=\"_csrf\"");
        assertThat(page(get("/me").with(user(testUsers.principal(seller)))))
                .contains("<a href=\"/seller\" class=\"btn btn-outline btn-sm\" data-shortcut=\"seller\">")
                .doesNotContain("data-shortcut=\"admin\"");
        assertThat(page(get("/me").with(user(testUsers.principal(admin)))))
                .contains("<a href=\"/admin\" class=\"btn btn-outline btn-sm\" data-shortcut=\"admin\">");

        String css = page(get("/css/mypage.css"));
        assertThat(css.indexOf(".my-shortcuts, .my-device { display: none; }")).isNotNegative().isLessThan(css.indexOf("@media"));
        int narrow = css.indexOf("@media (max-width: 720px)");
        assertThat(css.indexOf(".my-shortcuts { display: flex;")).isGreaterThan(narrow);
        assertThat(css.indexOf(".my-device { display: block; }")).isGreaterThan(narrow);
    }
}
