package kr.ac.mjc.codemarket.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/** 공개 페이지에서 로그인이 필요한 버튼을 누른 뒤, 로그인하고 그 페이지로 돌아온다. */
class LoginReturnTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";

    @BeforeEach
    void createUser() {
        testUsers.create(EMAIL, "김민준");
    }

    private ResultActions login(String password, String next) throws Exception {
        return mvc.perform(post("/login").param("email", EMAIL).param("password", password).param("next", next).with(csrf()));
    }

    @Test
    void loginGoesBackToNext() throws Exception {
        login(TestUsers.PASSWORD, "/products/5?tab=reviews#reviews")
                .andExpect(redirectedUrl("/products/5?tab=reviews#reviews"))
                .andExpect(authenticated());
    }

    @Test
    void landingSellerButtonReturnsToSettingsAfterLogin() throws Exception {
        login(TestUsers.PASSWORD, "/me#settings").andExpect(redirectedUrl("/me#settings"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://evil.example.com/", "//evil.example.com/", "/\\evil.example.com/", "javascript:alert(1)", "products/5"})
    void nextOutsideThisSiteIsIgnored(String next) throws Exception {
        login(TestUsers.PASSWORD, next).andExpect(redirectedUrl("/home")).andExpect(authenticated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/products/1/versions/2/download", "/api", "/%2e/api/x", "/./api/x", "/../api/x", "/x?a={b}", "/x{y}",
            "/x\u0001y", "/x\ny", "/a b", "/a.b"})
    void apiControlAndTemplateLikePathsAreIgnored(String next) throws Exception {
        login(TestUsers.PASSWORD, next).andExpect(redirectedUrl("/home")).andExpect(authenticated());
    }

    @Test
    void queryAndHashAreKeptButTooLongNextIsIgnored() throws Exception {
        login(TestUsers.PASSWORD, "/market?q=a&page=2#top").andExpect(redirectedUrl("/market?q=a&page=2#top"));
        login(TestUsers.PASSWORD, "/" + "a".repeat(499)).andExpect(redirectedUrl("/" + "a".repeat(499)));
        login(TestUsers.PASSWORD, "/" + "a".repeat(500)).andExpect(redirectedUrl("/home"));
    }

    @Test
    void loggedInUserWithBracesInNextGetsHomeNotServerError() throws Exception {
        User user = testUsers.create("other@example.com", "회원");
        mvc.perform(get("/login").param("next", "/x?a={b}").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/home"));
    }

    @Test
    void failedLoginKeepsNext() throws Exception {
        login("wrong-password1", "/products/5").andExpect(redirectedUrl("/login?error&next=%2Fproducts%2F5"));
        login("wrong-password1", "https://evil.example.com/").andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void loginPageCarriesSafeNextInForm() throws Exception {
        mvc.perform(get("/login").param("next", "/products/5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"next\" value=\"/products/5\"")));
        mvc.perform(get("/login").param("next", "https://evil.example.com/"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"next\""))));
    }

    @Test
    void loggedInUserIsSentToNext() throws Exception {
        User user = testUsers.create("other@example.com", "회원");
        mvc.perform(get("/login").param("next", "/market").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/market"));
        mvc.perform(get("/login").param("next", "//evil.example.com").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/home"));
    }

    @Test
    void protectedPageStillComesBackAfterLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/me").session(session)).andExpect(redirectedUrl("/login"));
        String target = mvc.perform(post("/login").session(session).param("email", EMAIL).param("password", TestUsers.PASSWORD).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        assertThat(target).startsWith("http://localhost/me");
    }

    @Test
    void savedApiRequestIsNotFollowedAfterLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/api/products/1/versions/2/download").session(session)).andExpect(status().isUnauthorized());
        mvc.perform(post("/login").session(session).param("email", EMAIL).param("password", TestUsers.PASSWORD).with(csrf()))
                .andExpect(redirectedUrl("/home"))
                .andExpect(authenticated());
    }

    @Test
    void savedPageIsStillFollowedAfterLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/me").session(session)).andExpect(redirectedUrl("/login"));
        String target = mvc.perform(post("/login").session(session).param("email", EMAIL).param("password", TestUsers.PASSWORD).with(csrf()))
                .andReturn().getResponse().getRedirectedUrl();
        assertThat(target).startsWith("http://localhost/me");
    }
}
