package kr.ac.mjc.codemarket.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SecurityRulesTest extends IntegrationTestBase {

    @ParameterizedTest
    @ValueSource(strings = {"/", "/home", "/market", "/products/1", "/products/1/issues", "/products/1/issues/2",
            "/ai/estimate", "/creators", "/creators/1", "/outsourcing", "/outsourcing/12", "/policies/terms",
            "/login", "/join", "/password/forgot", "/password/reset", "/files/1", "/css/style.css"})
    void anonymousCanOpenPublicPages(String path) throws Exception {
        int status = mvc.perform(get(path)).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(301, 302, 401, 403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/home", "/market"})
    void headOnPublicPagesIsNotRedirectedToLogin(String path) throws Exception {
        int status = mvc.perform(head(path)).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(301, 302, 401, 403);
    }

    @Test
    void headOnPrivatePageStillGoesToLogin() throws Exception {
        mvc.perform(head("/me"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/me", "/chat", "/chat/1", "/checkout/1", "/contracts/1", "/seller", "/seller/products",
            "/admin", "/outsourcing/new", "/outsourcing/abc", "/ai/estimate/1", "/some-new-page"})
    void anonymousPageGoesToLogin(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/me", "/api/admin/products", "/api/seller/stats", "/api/some-new-api"})
    void anonymousApiGets401Json(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin", "/seller", "/seller/settlements", "/api/admin/products", "/api/seller/stats"})
    void normalUserCannotOpenRoleAreas(String path) throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        mvc.perform(get(path).with(user(testUsers.principal(user)))).andExpect(status().isForbidden());
    }

    @Test
    void forbiddenPageIsNotJson() throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        String body = mvc.perform(get("/admin").with(user(testUsers.principal(user))))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("success");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/seller", "/seller/settlements", "/api/seller/stats"})
    void sellerCanOpenSellerArea(String path) throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "판매자");
        int status = mvc.perform(get(path).with(user(testUsers.principal(seller)))).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(302, 401, 403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin", "/api/admin/products"})
    void adminCanOpenAdminAreaButSellerCannot(String path) throws Exception {
        User admin = testUsers.createAdmin("admin@example.com", "관리자");
        int status = mvc.perform(get(path).with(user(testUsers.principal(admin)))).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(302, 401, 403);

        User seller = testUsers.createSeller("seller@example.com", "판매자");
        mvc.perform(get(path).with(user(testUsers.principal(seller)))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/join", "/api/ai/estimates"})
    void postWithoutCsrfTokenIsRejected(String path) throws Exception {
        mvc.perform(post(path)).andExpect(status().isForbidden());
        int withToken = mvc.perform(post(path).with(csrf())).andReturn().getResponse().getStatus();
        assertThat(withToken).isNotIn(401, 403);
    }

    /** 세션이 만료된 브라우저가 옛 쿠키를 들고 요청하는 상황. */
    private static RequestPostProcessor deadSession() {
        return request -> {
            request.setRequestedSessionId("dead");
            request.setRequestedSessionIdValid(false);
            return request;
        };
    }

    @Test
    void apiWriteAfterSessionTimeoutGets401() throws Exception {
        mvc.perform(post("/api/orders").with(deadSession()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
    }

    @Test
    void pageWriteAfterSessionTimeoutGoesToLogin() throws Exception {
        mvc.perform(post("/logout").with(deadSession()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void wrongCsrfTokenOnLiveSessionStaysForbidden() throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        mvc.perform(post("/api/orders").session(new MockHttpSession()).with(user(testUsers.principal(user)))
                        .header("X-CSRF-TOKEN", "wrong-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("권한이 없습니다."));
    }
}
