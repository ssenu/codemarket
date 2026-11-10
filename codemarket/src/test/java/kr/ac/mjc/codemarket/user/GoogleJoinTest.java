package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import kr.ac.mjc.codemarket.common.security.GoogleLogin;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.dto.GoogleSignup;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.model.UserStatus;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** 구글로 처음 온 사람의 닉네임 화면(/join/google)과 가입 API, 비밀번호 없는 계정의 동작. */
class GoogleJoinTest extends IntegrationTestBase {

    private static final String SUB = "google-sub-join";
    private static final String EMAIL = "newbie@gmail.com";

    @Autowired
    private UserRepository users;

    private MockHttpSession session;

    @BeforeEach
    void pendingSession() {
        session = new MockHttpSession();
        session.setAttribute(GoogleSignup.SESSION_KEY, new GoogleSignup(SUB, EMAIL, LocalDateTime.now(clock).plusMinutes(10)));
    }

    private Map<String, Object> body(String nickname) {
        Map<String, Object> body = new HashMap<>();
        body.put("nickname", nickname);
        body.put("termsAgreed", true);
        body.put("privacyAgreed", true);
        body.put("ageConfirmed", true);
        body.put("marketingAgreed", false);
        return body;
    }

    private ResultActions join(MockHttpSession session, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/auth/join/google").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private MockHttpSession joinedSession() throws Exception {
        MvcResult result = join(session, body("새회원")).andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void pageWithoutPendingSignupGoesToLogin() throws Exception {
        mvc.perform(get("/join/google")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void pageShowsGoogleEmailAndEmptyNickname() throws Exception {
        mvc.perform(get("/join/google").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(EMAIL)))
                .andExpect(content().string(containsString("id=\"nickname\"")))
                .andExpect(content().string(not(containsString("id=\"nickname\" value="))));
    }

    @Test
    void expiredPendingSignupPageGoesToLogin() throws Exception {
        clock.advance(Duration.ofMinutes(11));
        mvc.perform(get("/join/google").session(session)).andExpect(redirectedUrl("/login?google=expired"));
    }

    @Test
    void joinCreatesAccountAndLogsIn() throws Exception {
        String before = session.getId();
        MvcResult result = join(session, body("새회원"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.redirect").value("/home"))
                .andExpect(authenticated().withUsername(EMAIL))
                .andReturn();

        User user = users.findByEmail(EMAIL).orElseThrow();
        assertThat(user.getGoogleSub()).isEqualTo(SUB);
        assertThat(user.hasPassword()).isFalse();
        MockHttpSession after = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(after.getAttribute(GoogleSignup.SESSION_KEY)).isNull();
        assertThat(after.getId()).isNotEqualTo(before);
        SecurityContext context = (SecurityContext) after.getAttribute("SPRING_SECURITY_CONTEXT");
        assertThat(context.getAuthentication().getPrincipal()).isInstanceOf(UserPrincipal.class);
    }

    @Test
    void joinGoesToStoredNext() throws Exception {
        session.setAttribute(GoogleLogin.NEXT_SESSION_KEY, "/market?q=a");
        join(session, body("새회원")).andExpect(jsonPath("$.data.redirect").value("/market?q=a"));
    }

    @Test
    void joinWithoutPendingSignupIsBadRequest() throws Exception {
        join(new MockHttpSession(), body("새회원"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("구글 로그인 시간이 지났습니다. Google로 계속하기를 다시 눌러 주세요."))
                .andExpect(unauthenticated());
        assertThat(users.count()).isZero();
    }

    @Test
    void joinAfterTenMinutesIsBadRequest() throws Exception {
        clock.advance(Duration.ofMinutes(10).plusSeconds(1));
        join(session, body("새회원")).andExpect(status().isBadRequest());
        assertThat(users.count()).isZero();
    }

    @Test
    void joinNeedsRequiredAgreementsAndNicknameRules() throws Exception {
        Map<String, Object> noTerms = body("새회원");
        noTerms.put("termsAgreed", false);
        join(session, noTerms).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("이용약관에 동의해 주세요."));
        join(session, body("a")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("닉네임은 2~12자로 입력해 주세요."));
        assertThat(users.count()).isZero();
    }

    @Test
    void joinWithEmailTakenMeanwhileIsConflict() throws Exception {
        testUsers.create(EMAIL, "먼저가입");
        join(session, body("새회원")).andExpect(status().isConflict()).andExpect(unauthenticated());
    }

    @Test
    void passwordlessAccountCannotUseFormLogin() throws Exception {
        joinedSession();

        mvc.perform(post("/login").param("email", EMAIL).param("password", "").with(csrf()))
                .andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
        mvc.perform(post("/login").param("email", EMAIL).param("password", "anything12").with(csrf()))
                .andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
    }

    @Test
    void passwordlessAccountWithdrawsWithConfirmText() throws Exception {
        MockHttpSession loggedIn = joinedSession();
        long id = users.findByEmail(EMAIL).orElseThrow().getId();

        mvc.perform(delete("/api/me").session(loggedIn).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("confirmText", "탈퇴"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("확인 문구(탈퇴합니다)를 정확히 입력해 주세요."));

        mvc.perform(delete("/api/me").session(loggedIn).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("confirmText", "탈퇴합니다"))))
                .andExpect(status().isOk());
        assertThat(users.findById(id).orElseThrow().getStatus()).isEqualTo(UserStatus.WITHDRAWN);
    }

    @Test
    void passwordlessAccountIsToldToUsePasswordReset() throws Exception {
        MockHttpSession loggedIn = joinedSession();

        mvc.perform(patch("/api/me/password").session(loggedIn).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", "x", "newPassword", "newpassword34"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("비밀번호가 없는 계정입니다. 로그아웃한 뒤 비밀번호 찾기로 비밀번호를 만들어 주세요."));
    }

    @Test
    void settingsHidePasswordFieldsForPasswordlessAccount() throws Exception {
        MockHttpSession loggedIn = joinedSession();

        mvc.perform(get("/me").session(loggedIn))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("id=\"current-password\""))))
                .andExpect(content().string(not(containsString("id=\"withdraw-password\""))))
                .andExpect(content().string(containsString("id=\"withdraw-confirm\"")));
    }

    @Test
    void passwordAccountStillWithdrawsWithPassword() throws Exception {
        testUsers.create("minjun@example.com", "김민준");
        MockHttpSession loggedIn = loginSession("minjun@example.com", "password12");

        mvc.perform(delete("/api/me").session(loggedIn).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("confirmText", "탈퇴합니다"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("비밀번호를 입력해 주세요."));
        mvc.perform(get("/me").session(loggedIn))
                .andExpect(content().string(containsString("id=\"withdraw-password\"")));
    }

    @Test
    void joinWhileLoggedInIsConflict() throws Exception {
        testUsers.create("minjun@example.com", "김민준");
        MockHttpSession loggedIn = loginSession("minjun@example.com", "password12");
        loggedIn.setAttribute(GoogleSignup.SESSION_KEY, new GoogleSignup(SUB, EMAIL, LocalDateTime.now(clock).plusMinutes(10)));

        join(loggedIn, body("새회원")).andExpect(status().isConflict());

        assertThat(users.findByEmail(EMAIL)).isEmpty();
    }
}
