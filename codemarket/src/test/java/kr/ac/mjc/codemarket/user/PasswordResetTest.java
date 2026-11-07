package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class PasswordResetTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";
    private static final String NEW_PASSWORD = "newpassword34";

    @BeforeEach
    void createUser() {
        testUsers.create(EMAIL, "김민준");
    }

    private ResultActions forgot(String email) throws Exception {
        return mvc.perform(post("/api/auth/password/forgot").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email))));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return mvc.perform(post("/api/auth/password/reset").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("token", token, "newPassword", password))));
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/login").param("email", EMAIL).param("password", password).with(csrf()));
    }

    private String tokenFromMail() {
        Matcher matcher = Pattern.compile("/password/reset\\?token=([\\w-]+)").matcher(mail.lastTo(EMAIL).text());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    @Test
    void responseIsSameForKnownAndUnknownEmail() throws Exception {
        String known = forgot(EMAIL).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String unknown = forgot("nobody@example.com").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(known).isEqualTo(unknown);
        assertThat(mail.sentCount()).isEqualTo(1);
    }

    @Test
    void resetChangesPassword() throws Exception {
        forgot(EMAIL);
        assertThat(mail.lastTo(EMAIL).idempotencyKey()).startsWith("reset-");
        reset(tokenFromMail(), NEW_PASSWORD).andExpect(status().isOk());

        login(TestUsers.PASSWORD).andExpect(unauthenticated());
        login(NEW_PASSWORD).andExpect(authenticated());
    }

    @Test
    void tokenWorksOnce() throws Exception {
        forgot(EMAIL);
        String token = tokenFromMail();
        reset(token, NEW_PASSWORD).andExpect(status().isOk());
        reset(token, "another1234").andExpect(status().isBadRequest());
    }

    @Test
    void tokenExpiresAfterThirtyMinutes() throws Exception {
        forgot(EMAIL);
        String token = tokenFromMail();
        clock.advance(Duration.ofMinutes(30).plusSeconds(1));
        reset(token, NEW_PASSWORD).andExpect(status().isBadRequest());
    }

    @Test
    void weakPasswordDoesNotUseUpToken() throws Exception {
        forgot(EMAIL);
        String token = tokenFromMail();
        reset(token, "weak").andExpect(status().isBadRequest());
        reset(token, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void unknownTokenIsRejected() throws Exception {
        reset("not-a-real-token", NEW_PASSWORD).andExpect(status().isBadRequest());
    }

    @Test
    void resetEndsExistingSessions() throws Exception {
        MockHttpSession session = (MockHttpSession) login(TestUsers.PASSWORD).andReturn().getRequest().getSession(false);
        int before = mvc.perform(get("/me").session(session)).andReturn().getResponse().getStatus();
        assertThat(before).isNotEqualTo(302);

        forgot(EMAIL);
        reset(tokenFromMail(), NEW_PASSWORD).andExpect(status().isOk());

        mvc.perform(get("/me").session(session)).andExpect(redirectedUrl("/login?expired"));
    }
}
