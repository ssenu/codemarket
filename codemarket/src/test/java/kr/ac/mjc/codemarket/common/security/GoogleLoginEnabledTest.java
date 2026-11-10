package kr.ac.mjc.codemarket.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.dto.GoogleSignup;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

/** 키가 있을 때(테스트용 가짜 값): 버튼이 보이고, 구글로 보내고, 돌아온 결과를 기존 로그인과 같은 세션으로 만든다. */
@TestPropertySource(properties = {"app.google.client-id=test-client-id", "app.google.client-secret=test-client-secret"})
class GoogleLoginEnabledTest extends IntegrationTestBase {

    @Autowired
    private GoogleOidcUserService oidcUsers;
    @Autowired
    private GoogleLoginHandler handler;
    @Autowired
    private SessionRegistry sessionRegistry;
    @Autowired
    private UserRepository users;

    private static OidcUser googleUser(String sub, String email, Boolean verified) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", sub);
        claims.put("email", email);
        claims.put("name", "Hong Gildong");
        if (verified != null) {
            claims.put("email_verified", verified);
        }
        OidcIdToken token = new OidcIdToken("id-token", Instant.now(), Instant.now().plusSeconds(60), claims);
        return new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), token);
    }

    @Test
    void loginAndJoinPagesShowGoogleButton() throws Exception {
        mvc.perform(get("/login")).andExpect(content().string(containsString("href=\"/oauth2/authorization/google\"")));
        mvc.perform(get("/login").param("next", "/market"))
                .andExpect(content().string(containsString("href=\"/oauth2/authorization/google?next=/market\"")));
        mvc.perform(get("/join")).andExpect(content().string(containsString("href=\"/oauth2/authorization/google\"")));
    }

    @Test
    void authorizationRedirectsToGoogleAndKeepsSafeNext() throws Exception {
        MvcResult result = mvc.perform(get("/oauth2/authorization/google").param("next", "/market"))
                .andExpect(status().isFound()).andReturn();

        String location = result.getResponse().getHeader("Location");
        assertThat(location).startsWith("https://accounts.google.com/o/oauth2/v2/auth")
                .contains("client_id=test-client-id", "scope=openid%20email%20profile",
                        "redirect_uri=http://localhost/login/oauth2/code/google")
                .doesNotContain("test-client-secret");
        assertThat(result.getRequest().getSession().getAttribute(GoogleLogin.NEXT_SESSION_KEY)).isEqualTo("/market");
    }

    @Test
    void unsafeNextIsDropped() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(GoogleLogin.NEXT_SESSION_KEY, "/old");
        mvc.perform(get("/oauth2/authorization/google").param("next", "//evil.example.com").session(session))
                .andExpect(status().isFound());
        assertThat(session.getAttribute(GoogleLogin.NEXT_SESSION_KEY)).isNull();
    }

    @Test
    void verifiedLinkedUserBecomesAppUser() {
        User user = testUsers.create("minjun@example.com", "김민준");

        OidcUser resolved = oidcUsers.resolve(googleUser("sub-1", "minjun@example.com", true));

        assertThat(resolved).isInstanceOf(GoogleUser.class);
        assertThat(((GoogleUser) resolved).getUserId()).isEqualTo(user.getId());
        assertThat(users.findById(user.getId()).orElseThrow().getGoogleSub()).isEqualTo("sub-1");
    }

    @Test
    void newVerifiedUserMustPickNickname() {
        assertThatThrownBy(() -> oidcUsers.resolve(googleUser("sub-1", "new@gmail.com", true)))
                .isInstanceOfSatisfying(GoogleSignupRequiredException.class, e -> {
                    assertThat(e.getSub()).isEqualTo("sub-1");
                    assertThat(e.getEmail()).isEqualTo("new@gmail.com");
                });
    }

    @Test
    void missingEmailVerifiedClaimCountsAsUnverified() {
        testUsers.create("minjun@example.com", "김민준");
        assertThatThrownBy(() -> oidcUsers.resolve(googleUser("sub-1", "minjun@example.com", null)))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class,
                        e -> assertThat(e.getError().getErrorCode()).isEqualTo(GoogleOidcUserService.UNVERIFIED_EXISTING));
    }

    @Test
    void successReplacesGoogleUserWithUserPrincipalAndGoesToNext() throws Exception {
        User user = testUsers.create("minjun@example.com", "김민준");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login/oauth2/code/google");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(GoogleLogin.NEXT_SESSION_KEY, "/market");
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();
        GoogleUser googleUser = new GoogleUser(googleUser("sub-1", "minjun@example.com", true), user.getId());

        handler.onAuthenticationSuccess(request, response,
                new OAuth2AuthenticationToken(googleUser, googleUser.getAuthorities(), "google"));
        SecurityContextHolder.clearContext();

        assertThat(response.getRedirectedUrl()).isEqualTo("/market");
        SecurityContext context = (SecurityContext) session.getAttribute("SPRING_SECURITY_CONTEXT");
        UserPrincipal principal = (UserPrincipal) context.getAuthentication().getPrincipal();
        assertThat(principal.getId()).isEqualTo(user.getId());
        assertThat(principal.getPassword()).isNull();
        assertThat(session.getAttribute(GoogleLogin.NEXT_SESSION_KEY)).isNull();
        assertThat(sessionRegistry.getAllSessions(principal, false)).extracting("sessionId").containsExactly(session.getId());
    }

    @Test
    void successWithoutNextGoesHome() throws Exception {
        User user = testUsers.create("minjun@example.com", "김민준");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login/oauth2/code/google");
        request.setSession(new MockHttpSession());
        MockHttpServletResponse response = new MockHttpServletResponse();
        GoogleUser googleUser = new GoogleUser(googleUser("sub-1", "minjun@example.com", true), user.getId());

        handler.onAuthenticationSuccess(request, response,
                new OAuth2AuthenticationToken(googleUser, googleUser.getAuthorities(), "google"));
        SecurityContextHolder.clearContext();

        assertThat(response.getRedirectedUrl()).isEqualTo("/home");
    }

    @Test
    void signupRequiredStoresPendingSignupAndOpensNicknamePage() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login/oauth2/code/google");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(request, response, new GoogleSignupRequiredException("sub-1", "new@gmail.com"));

        assertThat(response.getRedirectedUrl()).isEqualTo("/join/google");
        GoogleSignup pending = (GoogleSignup) request.getSession().getAttribute(GoogleSignup.SESSION_KEY);
        assertThat(pending.sub()).isEqualTo("sub-1");
        assertThat(pending.email()).isEqualTo("new@gmail.com");
        assertThat(pending.isValid(java.time.LocalDateTime.now(clock).plusMinutes(9))).isTrue();
        assertThat(pending.isValid(java.time.LocalDateTime.now(clock).plusMinutes(10))).isFalse();
    }

    @Test
    void rejectionsGoBackToLoginWithAReason() throws Exception {
        assertThat(failureRedirect(GoogleOidcUserService.UNVERIFIED_EXISTING)).isEqualTo("/login?google=unverified");
        assertThat(failureRedirect(GoogleOidcUserService.UNVERIFIED_NEW)).isEqualTo("/login?google=unverified-new");
        assertThat(failureRedirect(GoogleOidcUserService.OTHER_GOOGLE)).isEqualTo("/login?google=other");
        assertThat(failureRedirect(GoogleOidcUserService.INACTIVE)).isEqualTo("/login?error");
        assertThat(failureRedirect("access_denied")).isEqualTo("/login?google=failed");
    }

    private String failureRedirect(String code) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login/oauth2/code/google");
        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationFailure(request, response, new OAuth2AuthenticationException(code));
        return response.getRedirectedUrl();
    }

    @Test
    void loginPageExplainsRejections() throws Exception {
        mvc.perform(get("/login").param("google", "unverified"))
                .andExpect(content().string(containsString("이미 이 이메일로 가입한 계정이 있습니다")));
    }
}
