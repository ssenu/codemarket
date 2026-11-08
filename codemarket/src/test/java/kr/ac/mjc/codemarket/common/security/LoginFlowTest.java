package kr.ac.mjc.codemarket.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class LoginFlowTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";

    @Autowired
    SessionTerminator terminator;

    private long userId;

    @BeforeEach
    void createUser() {
        userId = testUsers.create(EMAIL, "김민준").getId();
    }

    private MockHttpSession loginSession() throws Exception {
        return (MockHttpSession) login(EMAIL, TestUsers.PASSWORD).andReturn().getRequest().getSession(false);
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/login").param("email", email).param("password", password).with(csrf()));
    }

    @Test
    void correctPasswordLogsIn() throws Exception {
        login(EMAIL, TestUsers.PASSWORD)
                .andExpect(redirectedUrl("/home"))
                .andExpect(authenticated().withUsername(EMAIL));
    }

    @Test
    void emailIsCaseInsensitive() throws Exception {
        login("MinJun@Example.com", TestUsers.PASSWORD).andExpect(authenticated().withUsername(EMAIL));
    }

    @Test
    void wrongPasswordFails() throws Exception {
        login(EMAIL, "wrong-password1").andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
    }

    @Test
    void unknownEmailLooksLikeWrongPassword() throws Exception {
        login("nobody@example.com", "wrong-password1").andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void fiveFailuresLockForTenMinutes() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(EMAIL, "wrong-password1").andExpect(redirectedUrl("/login?error"));
        }
        login(EMAIL, TestUsers.PASSWORD).andExpect(redirectedUrl("/login?locked")).andExpect(unauthenticated());

        clock.advance(Duration.ofMinutes(10).plusSeconds(1));

        login(EMAIL, TestUsers.PASSWORD).andExpect(authenticated());
    }

    @Test
    void successResetsFailureCount() throws Exception {
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "wrong-password1");
        }
        login(EMAIL, TestUsers.PASSWORD).andExpect(authenticated());
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "wrong-password1");
        }
        login(EMAIL, TestUsers.PASSWORD).andExpect(authenticated());
    }

    /** /api/me는 아직 없어 404일 수 있다. 로그인 상태면 401이나 리다이렉트가 아니면 된다. */
    private void assertAlive(MockHttpSession session) throws Exception {
        assertThat(mvc.perform(get("/api/me").session(session)).andReturn().getResponse().getStatus()).isNotIn(302, 401, 403);
    }

    @Test
    void terminatedSessionGets401OnApi() throws Exception {
        MockHttpSession session = loginSession();
        assertAlive(session);

        terminator.expireSessions(userId, null);

        mvc.perform(get("/api/me").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
    }

    @Test
    void terminatedSessionRedirectsPageToExpiredLogin() throws Exception {
        MockHttpSession session = loginSession();

        terminator.expireSessions(userId, null);

        mvc.perform(get("/me").session(session)).andExpect(redirectedUrl("/login?expired"));
    }

    @Test
    void keptSessionSurvivesAndOthersEnd() throws Exception {
        MockHttpSession first = loginSession();
        MockHttpSession second = loginSession();

        terminator.expireSessions(userId, second.getId());

        assertAlive(second);
        mvc.perform(get("/api/me").session(first)).andExpect(status().isUnauthorized());
    }
}
