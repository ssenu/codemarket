package kr.ac.mjc.codemarket.user.controller;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;

class AuthPagesTest extends IntegrationTestBase {

    @Test
    void loginPageHasFormWithCsrfAndNoSocialLogin() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("action=\"/login\""),
                        containsString("name=\"_csrf\""),
                        containsString("name=\"email\""),
                        containsString("href=\"/password/forgot\""),
                        not(containsString("카카오")))));
    }

    @Test
    void loginPageExplainsFailures() throws Exception {
        mvc.perform(get("/login").param("error", "")).andExpect(content().string(containsString("이메일 또는 비밀번호가 올바르지 않습니다.")));
        mvc.perform(get("/login").param("locked", "")).andExpect(content().string(containsString("10분 뒤에 다시 시도해 주세요.")));
        mvc.perform(get("/login").param("expired", "")).andExpect(content().string(containsString("다시 로그인해 주세요.")));
    }

    @Test
    void joinPageKnowsWhetherVerificationIsRequired() throws Exception {
        mvc.perform(get("/join"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-verification=\"false\""),
                        containsString("id=\"join-form\""),
                        containsString("/js/auth.js"))));
    }

    @Test
    void passwordPagesRender() throws Exception {
        mvc.perform(get("/password/forgot")).andExpect(status().isOk()).andExpect(content().string(containsString("id=\"forgot-form\"")));
        mvc.perform(get("/password/reset").param("token", "abc123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"abc123\"")));
        mvc.perform(get("/password/reset")).andExpect(status().isOk()).andExpect(content().string(containsString("링크가 올바르지 않습니다.")));
    }

    @Test
    void homeShowsLoginLinksToAnonymous() throws Exception {
        mvc.perform(get("/home"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("name=\"_csrf\""),
                        containsString("Codemarket"),
                        containsString("href=\"/login\""),
                        containsString("href=\"/join\""),
                        not(containsString("action=\"/logout\"")))));
    }

    @Test
    void headerFollowsRoles() throws Exception {
        User buyer = testUsers.create("buyer@example.com", "구매회원");
        mvc.perform(get("/home").with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(
                        containsString("구매회원"),
                        containsString("action=\"/logout\""),
                        not(containsString("<b>판매자 센터</b>")),
                        not(containsString("href=\"/admin\"")))));

        User seller = testUsers.createSeller("seller@example.com", "판매회원");
        mvc.perform(get("/home").with(user(testUsers.principal(seller)))).andExpect(content().string(containsString("<b>판매자 센터</b>")));

        User admin = testUsers.createAdmin("admin@example.com", "운영자");
        mvc.perform(get("/home").with(user(testUsers.principal(admin)))).andExpect(content().string(containsString("href=\"/admin\"")));
    }

    @Test
    void loggedInUserSkipsLoginAndJoin() throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        mvc.perform(get("/login").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/home"));
        mvc.perform(get("/join").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/home"));
    }

    @Test
    void staticFilesAreServed() throws Exception {
        mvc.perform(get("/css/style.css")).andExpect(status().isOk());
        mvc.perform(get("/js/api.js")).andExpect(status().isOk());
    }
}
