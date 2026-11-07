package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class JoinWithoutVerificationTest extends IntegrationTestBase {

    @Autowired
    private UserRepository users;

    private Map<String, Object> request() {
        Map<String, Object> body = new HashMap<>();
        body.put("email", "New.User@Example.com");
        body.put("nickname", "새회원");
        body.put("password", "password12");
        body.put("termsAgreed", true);
        body.put("privacyAgreed", true);
        body.put("ageConfirmed", true);
        body.put("marketingAgreed", false);
        return body;
    }

    private ResultActions join(Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/auth/join").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    @Test
    void joinCreatesUserWhoCanLogIn() throws Exception {
        join(request())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(nullValue()));

        User user = users.findByEmail("new.user@example.com").orElseThrow();
        assertThat(user.getPasswordHash()).startsWith("$2").doesNotContain("password12");
        assertThat(user.getEmailVerifiedAt()).isNull();

        mvc.perform(post("/login").param("email", "new.user@example.com").param("password", "password12").with(csrf()))
                .andExpect(authenticated());
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        join(request()).andExpect(status().isOk());
        join(request()).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 가입된 이메일입니다."));
    }

    @Test
    void weakPasswordsAreRejected() throws Exception {
        for (String weak : new String[] {"short1", "onlyletters", "1234567890", "a1" + "x".repeat(71)}) {
            Map<String, Object> body = request();
            body.put("password", weak);
            join(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        }
        assertThat(users.count()).isZero();
    }

    @Test
    void requiredConsentsAreEnforced() throws Exception {
        for (String consent : new String[] {"termsAgreed", "privacyAgreed", "ageConfirmed"}) {
            Map<String, Object> body = request();
            body.put(consent, false);
            join(body).andExpect(status().isBadRequest());
        }
    }

    @Test
    void invalidEmailAndNicknameAreRejected() throws Exception {
        Map<String, Object> badEmail = request();
        badEmail.put("email", "not-an-email");
        join(badEmail).andExpect(status().isBadRequest());

        Map<String, Object> badNickname = request();
        badNickname.put("nickname", "가");
        join(badNickname).andExpect(status().isBadRequest());
    }

    @Test
    void nicknameLengthIsCheckedAfterTrimming() throws Exception {
        Map<String, Object> spaced = request();
        spaced.put("nickname", "가 ");
        join(spaced).andExpect(status().isBadRequest());
        assertThat(users.count()).isZero();
    }
}
