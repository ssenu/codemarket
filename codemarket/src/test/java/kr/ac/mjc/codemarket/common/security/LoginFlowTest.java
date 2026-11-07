package kr.ac.mjc.codemarket.common.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.time.Duration;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class LoginFlowTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";

    @BeforeEach
    void createUser() {
        testUsers.create(EMAIL, "김민준");
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/login").param("email", email).param("password", password).with(csrf()));
    }

    @Test
    void correctPasswordLogsIn() throws Exception {
        login(EMAIL, TestUsers.PASSWORD)
                .andExpect(redirectedUrl("/"))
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
}
