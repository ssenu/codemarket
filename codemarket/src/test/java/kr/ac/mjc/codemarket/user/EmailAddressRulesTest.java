package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.JoinRequest;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import kr.ac.mjc.codemarket.user.service.AccountService;
import kr.ac.mjc.codemarket.user.service.EmailTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 이메일 정확 비교, 시도 횟수와 토큰 단일 사용의 동시성, 이전 재설정 링크 폐기. 병렬 테스트라 실제 커밋이 필요하다. */
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = "app.auth.email-verification-required=true")
class EmailAddressRulesTest extends IntegrationTestBase {

    private static final String VICTIM = "victim@gmail.com";
    private static final String VARIANT = "victim@gmaíl.com";

    @Autowired
    private UserRepository users;

    @Autowired
    private AccountService accounts;

    @Autowired
    private EmailTokenService emailTokens;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate tx;

    private ResultActions postJson(String url, Object body) throws Exception {
        return mvc.perform(post(url).session(new MockHttpSession()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(body)));
    }

    private String sixDigits(String text) {
        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(text);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private String resetToken(String email) {
        Matcher matcher = Pattern.compile("/password/reset\\?token=([\\w-]+)").matcher(mail.lastTo(email).text());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    @Test
    void forgotForNonAsciiVariantIsRejectedAndSendsNoMail() throws Exception {
        testUsers.create(VICTIM, "피해자");
        postJson("/api/auth/password/forgot", Map.of("email", VARIANT)).andExpect(status().isBadRequest());
        assertThat(mail.sentCount()).isZero();
    }

    @Test
    void serviceLevelResetForVariantSendsNoMailToAnyone() {
        testUsers.create(VICTIM, "피해자");
        emailTokens.issuePasswordReset(VARIANT, "127.0.0.1");
        assertThat(mail.sentCount()).isZero();
    }

    @Test
    void codeIssuedToVariantCannotVerifyTheRealAddress() {
        emailTokens.issueSignupCode(VARIANT, "127.0.0.1");
        String code = sixDigits(mail.lastTo(VARIANT).text());
        assertThatThrownBy(() -> emailTokens.verifySignupCode(VICTIM, code)).isInstanceOf(BusinessException.class);
    }

    @Test
    void registerLowercasesAndSecondJoinInOtherCaseConflicts() {
        assertThat(User.register(" Case.User@Example.com ", "x", "닉네임", LocalDateTime.now(clock), false, null).getEmail())
                .isEqualTo("case.user@example.com");
        accounts.join(new JoinRequest("Case.User@Example.com", "대소문자", "password12", true, true, true, false),
                "case.user@example.com");
        assertThatThrownBy(() -> accounts.join(
                new JoinRequest("CASE.USER@EXAMPLE.COM", "대소문자", "password12", true, true, true, false),
                "case.user@example.com"))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(409));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void parallelWrongGuessesCountAsManyAttempts() throws Exception {
        String email = "guess@example.com";
        postJson("/api/auth/email-code", Map.of("email", email)).andExpect(status().isOk());
        String code = sixDigits(mail.lastTo(email).text());
        String wrong = code.equals("000000") ? "000001" : "000000";

        List<Integer> statuses = parallel(10, i -> postJson("/api/auth/email-code/verify", Map.of("email", email, "code", wrong)));
        assertThat(statuses).allMatch(s -> s == 400 || s == 409);
        assertThat(jdbc.queryForObject("select attempt_count from email_token where email = ?", Integer.class, email))
                .isGreaterThanOrEqualTo(5);
        postJson("/api/auth/email-code/verify", Map.of("email", email, "code", code)).andExpect(status().isBadRequest());
    }

    @Test
    void parallelResetsWithOneTokenSucceedExactlyOnce() throws Exception {
        String email = "single@example.com";
        testUsers.create(email, "한번만");
        postJson("/api/auth/password/forgot", Map.of("email", email)).andExpect(status().isOk());
        String token = resetToken(email);

        List<Integer> statuses = parallel(8, i -> postJson("/api/auth/password/reset",
                Map.of("token", token, "newPassword", "parallel" + i + "abc")));
        assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s == 400 || s == 409).count()).isEqualTo(7);
    }

    @Test
    void olderResetLinkStopsWorkingAfterASuccessfulReset() throws Exception {
        testUsers.create(VICTIM, "피해자");
        postJson("/api/auth/password/forgot", Map.of("email", VICTIM)).andExpect(status().isOk());
        String older = resetToken(VICTIM);
        clock.advance(Duration.ofSeconds(61));
        postJson("/api/auth/password/forgot", Map.of("email", VICTIM)).andExpect(status().isOk());
        String newer = resetToken(VICTIM);

        postJson("/api/auth/password/reset", Map.of("token", newer, "newPassword", "recovered1234")).andExpect(status().isOk());
        postJson("/api/auth/password/reset", Map.of("token", older, "newPassword", "attacker1234")).andExpect(status().isBadRequest());
    }

    @Test
    void revokeIsScopedToOneEmail() throws Exception {
        String a = "a-user@example.com";
        String b = "b-user@example.com";
        testUsers.create(a, "에이");
        testUsers.create(b, "비이");
        postJson("/api/auth/password/forgot", Map.of("email", a)).andExpect(status().isOk());
        postJson("/api/auth/password/forgot", Map.of("email", b)).andExpect(status().isOk());
        String tokenA = resetToken(a);
        String tokenB = resetToken(b);

        postJson("/api/auth/password/reset", Map.of("token", tokenA, "newPassword", "recoveredA1234")).andExpect(status().isOk());
        postJson("/api/auth/password/reset", Map.of("token", tokenB, "newPassword", "recoveredB1234")).andExpect(status().isOk());
    }

    @Test
    void passwordResetMailGoesToTheStoredAddress() {
        testUsers.create(VICTIM, "피해자");
        emailTokens.issuePasswordReset(VICTIM, "127.0.0.1");
        assertThat(mail.sentCount()).isEqualTo(1);
        assertThat(mail.lastTo(VICTIM).to()).isEqualTo(VICTIM);
    }

    @Test
    void alreadyRegisteredNoticeGoesToTheStoredAddress() {
        testUsers.create(VICTIM, "피해자");
        emailTokens.issueSignupCode(VICTIM, "127.0.0.1");
        assertThat(mail.sentCount()).isEqualTo(1);
        assertThat(mail.lastTo(VICTIM).text()).contains("이미");
    }

    @Test
    void variantIsRejectedOnVerifyAndJoin() throws Exception {
        postJson("/api/auth/email-code/verify", Map.of("email", VARIANT, "code", "123456")).andExpect(status().isBadRequest());
        postJson("/api/auth/join", new JoinRequest(VARIANT, "변형", "password12", true, true, true, false))
                .andExpect(status().isBadRequest());
        assertThat(users.count()).isZero();
    }

    @Test
    void pendingUserChangeSurvivesRevokeInTheSameTransaction() {
        User created = testUsers.create(VICTIM, "처음이름");
        long id = created.getId();
        tx.executeWithoutResult(status -> {
            User user = users.findById(id).orElseThrow();
            user.updateProfile("먼저바꿈", null);
            emailTokens.revokePasswordResets(VICTIM);
            // 폐기 뒤에도 같은 엔티티가 영속 상태여야 한다
            user.changePassword("hash-after-revoke");
        });
        User reloaded = users.findById(id).orElseThrow();
        assertThat(reloaded.getNickname()).isEqualTo("먼저바꿈");
        assertThat(reloaded.getPasswordHash()).isEqualTo("hash-after-revoke");
    }

    @Test
    void twoLiveResetLinksUsedAtOnceYieldOneSuccessAndNoServerError() throws Exception {
        testUsers.create(VICTIM, "피해자");
        for (int round = 0; round < 3; round++) {
            postJson("/api/auth/password/forgot", Map.of("email", VICTIM)).andExpect(status().isOk());
            String first = resetToken(VICTIM);
            clock.advance(Duration.ofSeconds(61));
            postJson("/api/auth/password/forgot", Map.of("email", VICTIM)).andExpect(status().isOk());
            String second = resetToken(VICTIM);
            clock.advance(Duration.ofSeconds(61));
            List<String> tokens = List.of(first, second);

            List<Integer> statuses = parallel(2, i -> postJson("/api/auth/password/reset",
                    Map.of("token", tokens.get(i), "newPassword", "round" + i + "pass1234")));
            assertThat(statuses.stream().filter(s -> s == 200).count()).as("round %d: %s", round, statuses).isEqualTo(1);
            assertThat(statuses.stream().filter(s -> s == 400 || s == 409).count()).as("round %d: %s", round, statuses).isEqualTo(1);
            clock.advance(Duration.ofHours(2)); // 시간당 발송 한도를 피한다
        }
    }

    @Test
    void missingCodeIsABadRequestAndLogsNoError(CapturedOutput output) throws Exception {
        String email = "nocode@example.com";
        postJson("/api/auth/email-code", Map.of("email", email)).andExpect(status().isOk());
        postJson("/api/auth/email-code/verify", Map.of("email", email)).andExpect(status().isBadRequest());
        assertThat(output.getAll()).doesNotContain("NullPointerException");
    }

    private interface Call {
        ResultActions run(int index) throws Exception;
    }

    private List<Integer> parallel(int count, Call call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int index = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    return call.run(index).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }
}
