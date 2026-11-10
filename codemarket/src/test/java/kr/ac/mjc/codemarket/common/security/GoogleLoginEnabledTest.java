package kr.ac.mjc.codemarket.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDateTime;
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
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.util.ReflectionTestUtils;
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
    @Autowired
    private FilterChainProxy filterChain;

    /** 필터가 구글 인증을 세션에 저장해 둔 상태(성공 처리기에 들어오기 직전). */
    private static MockHttpServletRequest callbackWithStoredGoogleAuthentication(OAuth2AuthenticationToken token) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login/oauth2/code/google");
        MockHttpSession session = new MockHttpSession();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(token);
        session.setAttribute("SPRING_SECURITY_CONTEXT", context);
        request.setSession(session);
        SecurityContextHolder.setContext(context);
        return request;
    }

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
                        "redirect_uri=http://localhost/login/oauth2/code/google",
                        "state=", "nonce=", "code_challenge=", "code_challenge_method=S256")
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

    @Test
    void verifiedGoogleEmailIsNotLinkedToAccountWhoseEmailWasNeverVerified() throws Exception {
        LocalDateTime now = LocalDateTime.now(clock);
        User attacker = users.save(User.register("victim@gmail.com", "attacker-hash", "선점자", now, false, null));

        assertThatThrownBy(() -> oidcUsers.resolve(googleUser("sub-victim", "victim@gmail.com", true)))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class,
                        e -> assertThat(e.getError().getErrorCode()).isEqualTo(GoogleOidcUserService.UNVERIFIED_LOCAL));
        assertThat(users.findById(attacker.getId()).orElseThrow().getGoogleSub()).isNull();

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login/oauth2/code/google");
        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationFailure(request, response, new OAuth2AuthenticationException(GoogleOidcUserService.UNVERIFIED_LOCAL));
        assertThat(response.getRedirectedUrl()).isEqualTo("/login?google=unverified-local");
        var session = request.getSession(false);
        assertThat(session == null ? null : session.getAttribute("SPRING_SECURITY_CONTEXT")).isNull();
        assertThat(session == null ? null : session.getAttribute(GoogleSignup.SESSION_KEY)).isNull();

        mvc.perform(get("/login").param("google", "unverified-local"))
                .andExpect(content().string(containsString("비밀번호 찾기로 이메일을 확인한 뒤 다시 Google로 로그인해 주세요")));
    }

    @Test
    void successWithoutAppUserDropsTheHalfLoggedInSession() throws Exception {
        OidcUser plain = googleUser("sub-1", "minjun@example.com", true);
        OAuth2AuthenticationToken token = new OAuth2AuthenticationToken(plain, plain.getAuthorities(), "google");
        MockHttpServletRequest request = callbackWithStoredGoogleAuthentication(token);
        MockHttpSession session = (MockHttpSession) request.getSession(false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, token);

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?google=failed");
        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void failedLogInDropsTheHalfLoggedInSession() throws Exception {
        User user = testUsers.create("minjun@example.com", "김민준");
        GoogleUser googleUser = new GoogleUser(googleUser("sub-1", "minjun@example.com", true), user.getId());
        OAuth2AuthenticationToken token = new OAuth2AuthenticationToken(googleUser, googleUser.getAuthorities(), "google");
        User withdrawn = users.findById(user.getId()).orElseThrow();
        withdrawn.withdraw(LocalDateTime.now(clock));
        users.save(withdrawn);
        MockHttpServletRequest request = callbackWithStoredGoogleAuthentication(token);
        MockHttpSession session = (MockHttpSession) request.getSession(false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, token);

        assertThat(response.getRedirectedUrl()).isEqualTo("/login?google=failed");
        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void googleAccessTokensAreNotKept() {
        OAuth2LoginAuthenticationFilter filter = filterChain.getFilterChains().stream()
                .flatMap(chain -> chain.getFilters().stream())
                .filter(OAuth2LoginAuthenticationFilter.class::isInstance)
                .map(OAuth2LoginAuthenticationFilter.class::cast)
                .findFirst().orElseThrow();
        assertThat(ReflectionTestUtils.getField(filter, "authorizedClientRepository"))
                .isInstanceOf(DiscardingAuthorizedClientRepository.class);
    }
}
