package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.GoogleJoinRequest;
import kr.ac.mjc.codemarket.user.dto.GoogleSignup;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import kr.ac.mjc.codemarket.user.service.AccountService;
import kr.ac.mjc.codemarket.user.service.EmailTokenService;
import kr.ac.mjc.codemarket.user.service.GoogleAccountService;
import kr.ac.mjc.codemarket.user.service.GoogleLoginResult;
import kr.ac.mjc.codemarket.user.service.GoogleLoginResult.Reason;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 구글 로그인의 계정 연결 규칙(브리프 1번): sub로 찾기, 확인된 이메일만 자동 연결, 미확인은 거부, 처음이면 가입 대기. */
class GoogleAccountServiceTest extends IntegrationTestBase {

    private static final String SUB = "google-sub-1";

    @Autowired
    private GoogleAccountService google;

    @Autowired
    private UserRepository users;

    @Autowired
    private AccountService accounts;

    @Autowired
    private EmailTokenService emailTokens;

    /** 이메일 인증이 꺼져 있을 때 남의 이메일로 먼저 만든 계정처럼, 이메일 확인을 마치지 않은 계정. */
    private User unverifiedLocal(String email) {
        LocalDateTime now = LocalDateTime.now(clock);
        return users.save(User.register(email, "attacker-hash", "선점자", now, false, null));
    }

    private GoogleJoinRequest joinRequest(String nickname) {
        return new GoogleJoinRequest(nickname, true, true, true, false);
    }

    private GoogleSignup pending(String sub, String email) {
        return new GoogleSignup(sub, email, LocalDateTime.now(clock).plusMinutes(10));
    }

    @Test
    void linkedSubLogsIntoThatAccount() {
        User user = testUsers.create("minjun@example.com", "김민준");
        google.resolve(SUB, "minjun@example.com", true);

        GoogleLoginResult result = google.resolve(SUB, "other@gmail.com", false);

        assertThat(result).isEqualTo(new GoogleLoginResult.Login(user.getId()));
    }

    @Test
    void verifiedEmailLinksExistingAccount() {
        User user = testUsers.create("minjun@example.com", "김민준");

        GoogleLoginResult result = google.resolve(SUB, "MinJun@Example.com", true);

        assertThat(result).isEqualTo(new GoogleLoginResult.Login(user.getId()));
        User linked = users.findById(user.getId()).orElseThrow();
        assertThat(linked.getGoogleSub()).isEqualTo(SUB);
        assertThat(linked.hasPassword()).isTrue();
    }

    @Test
    void unverifiedEmailDoesNotLinkExistingAccount() {
        User user = testUsers.create("minjun@example.com", "김민준");

        GoogleLoginResult result = google.resolve(SUB, "minjun@example.com", false);

        assertThat(result).isEqualTo(new GoogleLoginResult.Rejected(Reason.UNVERIFIED_EXISTING));
        assertThat(users.findById(user.getId()).orElseThrow().getGoogleSub()).isNull();
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void unverifiedNewEmailIsRejected() {
        assertThat(google.resolve(SUB, "new@gmail.com", false)).isEqualTo(new GoogleLoginResult.Rejected(Reason.UNVERIFIED_NEW));
        assertThat(users.count()).isZero();
    }

    @Test
    void newVerifiedEmailWaitsForSignupWithoutCreatingAccount() {
        GoogleLoginResult result = google.resolve(SUB, "New@Gmail.com", true);

        assertThat(result).isEqualTo(new GoogleLoginResult.SignupRequired(SUB, "new@gmail.com"));
        assertThat(users.count()).isZero();
    }

    @Test
    void accountLinkedToAnotherGoogleAccountIsNotRelinked() {
        User user = testUsers.create("minjun@example.com", "김민준");
        google.resolve("first-sub", "minjun@example.com", true);

        GoogleLoginResult result = google.resolve("second-sub", "minjun@example.com", true);

        assertThat(result).isEqualTo(new GoogleLoginResult.Rejected(Reason.OTHER_GOOGLE));
        assertThat(users.findById(user.getId()).orElseThrow().getGoogleSub()).isEqualTo("first-sub");
    }

    @Test
    void withdrawnAccountIsRejectedAndFreesTheGoogleAccount() {
        User user = testUsers.create("minjun@example.com", "김민준");
        google.resolve(SUB, "minjun@example.com", true);
        User withdrawn = users.findById(user.getId()).orElseThrow();
        withdrawn.withdraw(LocalDateTime.now(clock));
        users.save(withdrawn);

        assertThat(users.findById(user.getId()).orElseThrow().getGoogleSub()).isNull();
        assertThat(google.resolve(SUB, "minjun@example.com", true))
                .isEqualTo(new GoogleLoginResult.SignupRequired(SUB, "minjun@example.com"));
    }

    @Test
    void joinCreatesPasswordlessVerifiedAccountLinkedToGoogle() {
        long id = google.join(pending(SUB, "new@gmail.com"), joinRequest("새회원"));

        User user = users.findById(id).orElseThrow();
        assertThat(user.getEmail()).isEqualTo("new@gmail.com");
        assertThat(user.getNickname()).isEqualTo("새회원");
        assertThat(user.getGoogleSub()).isEqualTo(SUB);
        assertThat(user.hasPassword()).isFalse();
        assertThat(user.getEmailVerifiedAt()).isNotNull();
        assertThat(google.resolve(SUB, "new@gmail.com", true)).isEqualTo(new GoogleLoginResult.Login(id));
    }

    @Test
    void joinWithEmailTakenMeanwhileIsConflict() {
        testUsers.create("new@gmail.com", "먼저가입");

        assertThatThrownBy(() -> google.join(pending(SUB, "new@gmail.com"), joinRequest("새회원")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("이미 가입된 이메일입니다.");
    }

    @Test
    void joinWithGoogleAccountAlreadyUsedIsConflict() {
        google.join(pending(SUB, "new@gmail.com"), joinRequest("새회원"));

        assertThatThrownBy(() -> google.join(pending(SUB, "another@gmail.com"), joinRequest("다른회원")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("이미 가입된 구글 계정입니다. Google로 계속하기로 로그인해 주세요.");
    }

    @Test
    void verifiedGoogleEmailDoesNotLinkAccountWhoseEmailWasNeverVerified() {
        User attacker = unverifiedLocal("victim@gmail.com");

        GoogleLoginResult result = google.resolve(SUB, "victim@gmail.com", true);

        assertThat(result).isEqualTo(new GoogleLoginResult.Rejected(Reason.UNVERIFIED_LOCAL));
        User account = users.findById(attacker.getId()).orElseThrow();
        assertThat(account.getGoogleSub()).isNull();
        assertThat(account.getEmailVerifiedAt()).isNull();
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void passwordResetVerifiesEmailSoGoogleThenLinks() {
        User account = unverifiedLocal("victim@gmail.com");
        emailTokens.issuePasswordReset("victim@gmail.com", "127.0.0.1");
        Matcher matcher = Pattern.compile("/password/reset\\?token=([\\w-]+)").matcher(mail.lastTo("victim@gmail.com").text());
        assertThat(matcher.find()).isTrue();

        accounts.resetPassword(matcher.group(1), "newpassword34");

        assertThat(users.findById(account.getId()).orElseThrow().getEmailVerifiedAt()).isNotNull();
        assertThat(google.resolve(SUB, "victim@gmail.com", true)).isEqualTo(new GoogleLoginResult.Login(account.getId()));
        assertThat(users.findById(account.getId()).orElseThrow().getGoogleSub()).isEqualTo(SUB);
    }
}
