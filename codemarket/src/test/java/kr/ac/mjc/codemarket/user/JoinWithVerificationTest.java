package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.mail.MailMessage;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

@TestPropertySource(properties = "app.auth.email-verification-required=true")
class JoinWithVerificationTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";

    @Autowired
    private UserRepository users;

    private final MockHttpSession session = new MockHttpSession();

    private ResultActions post_(String url, Object body) throws Exception {
        return mvc.perform(post(url).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions requestCode(String email) throws Exception {
        return post_("/api/auth/email-code", Map.of("email", email));
    }

    private ResultActions verify(String email, String code) throws Exception {
        return post_("/api/auth/email-code/verify", Map.of("email", email, "code", code));
    }

    private ResultActions join(String email) throws Exception {
        return post_("/api/auth/join", Map.of("email", email, "nickname", "김민준", "password", "password12",
                "termsAgreed", true, "privacyAgreed", true, "ageConfirmed", true, "marketingAgreed", false));
    }

    private String codeFrom(MailMessage message) {
        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(message.text());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private String wrongCode(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    @Test
    void joinNeedsVerifiedEmail() throws Exception {
        join(EMAIL).andExpect(status().isForbidden());
        assertThat(users.count()).isZero();
    }

    @Test
    void codeFlowCreatesVerifiedUser() throws Exception {
        requestCode(EMAIL).andExpect(status().isOk());
        MailMessage message = mail.lastTo(EMAIL);
        assertThat(message.subject()).contains("Codemarket");
        assertThat(message.idempotencyKey()).startsWith("signup-");
        verify(EMAIL, codeFrom(message)).andExpect(status().isOk());

        join(EMAIL).andExpect(status().isOk());

        assertThat(users.findByEmail(EMAIL).orElseThrow().getEmailVerifiedAt()).isNotNull();
    }

    @Test
    void verificationIsTiedToTheSameEmail() throws Exception {
        requestCode(EMAIL);
        verify(EMAIL, codeFrom(mail.lastTo(EMAIL)));
        join("other@example.com").andExpect(status().isForbidden());
    }

    @Test
    void verificationIsUsedOnce() throws Exception {
        requestCode(EMAIL);
        verify(EMAIL, codeFrom(mail.lastTo(EMAIL)));
        join(EMAIL).andExpect(status().isOk());
        users.deleteAll();
        join(EMAIL).andExpect(status().isForbidden());
    }

    @Test
    void verificationExpiresAfterThirtyMinutes() throws Exception {
        requestCode(EMAIL);
        verify(EMAIL, codeFrom(mail.lastTo(EMAIL)));
        clock.advance(Duration.ofMinutes(31));
        join(EMAIL).andExpect(status().isForbidden());
    }

    @Test
    void codeExpiresAfterTenMinutes() throws Exception {
        requestCode(EMAIL);
        String code = codeFrom(mail.lastTo(EMAIL));
        clock.advance(Duration.ofMinutes(10).plusSeconds(1));
        verify(EMAIL, code).andExpect(status().isBadRequest());
    }

    @Test
    void fiveWrongCodesDiscardTheCode() throws Exception {
        requestCode(EMAIL);
        String code = codeFrom(mail.lastTo(EMAIL));
        for (int i = 0; i < 5; i++) {
            verify(EMAIL, wrongCode(code)).andExpect(status().isBadRequest());
        }
        verify(EMAIL, code).andExpect(status().isBadRequest());
    }

    @Test
    void registeredEmailGetsNoticeInsteadOfCodeWithSameResponse() throws Exception {
        testUsers.create(EMAIL, "기존회원");
        requestCode(EMAIL).andExpect(status().isOk());
        MailMessage message = mail.lastTo(EMAIL);
        assertThat(message.text()).contains("가입되어 있습니다").doesNotContainPattern("\\b\\d{6}\\b");
    }

    @Test
    void resendWaitsSixtySeconds() throws Exception {
        requestCode(EMAIL).andExpect(status().isOk());
        requestCode(EMAIL).andExpect(status().isTooManyRequests());
        clock.advance(Duration.ofSeconds(61));
        requestCode(EMAIL).andExpect(status().isOk());
        assertThat(mail.sentCount()).isEqualTo(2);
    }

    @Test
    void sameEmailIsLimitedToFivePerHour() throws Exception {
        for (int i = 0; i < 5; i++) {
            requestCode(EMAIL).andExpect(status().isOk());
            clock.advance(Duration.ofSeconds(61));
        }
        requestCode(EMAIL).andExpect(status().isTooManyRequests());
        clock.advance(Duration.ofHours(1));
        requestCode(EMAIL).andExpect(status().isOk());
    }

    @Test
    void sameIpIsLimitedToTwentyPerHour() throws Exception {
        for (int i = 0; i < 20; i++) {
            requestCode("user" + i + "@example.com").andExpect(status().isOk());
        }
        requestCode("user20@example.com").andExpect(status().isTooManyRequests());
    }

    @Test
    void eachRequestUsesNewIdempotencyKey() throws Exception {
        requestCode(EMAIL);
        String first = mail.lastTo(EMAIL).idempotencyKey();
        clock.advance(Duration.ofSeconds(61));
        requestCode(EMAIL);
        assertThat(mail.lastTo(EMAIL).idempotencyKey()).isNotEqualTo(first);
    }
}
