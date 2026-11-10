package kr.ac.mjc.codemarket.user.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthRequests {

    /** 보이는 ASCII 문자만 허용한다. DB 비교와 메일 수신처를 헷갈리게 하는 비ASCII 주소와 긴 주소를 막는다. */
    public static final String EMAIL_ASCII = "[\\x21-\\x7E]{1,254}";
    private static final String EMAIL_ASCII_MESSAGE = "이메일 형식을 확인해 주세요.";

    private AuthRequests() {
    }

    public record EmailRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Email(message = "이메일 형식을 확인해 주세요.") @Pattern(regexp = EMAIL_ASCII, message = EMAIL_ASCII_MESSAGE) String email) {
    }

    public record VerifyCodeRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Email(message = "이메일 형식을 확인해 주세요.") @Pattern(regexp = EMAIL_ASCII, message = EMAIL_ASCII_MESSAGE) String email,
            @NotBlank(message = "6자리 코드를 입력해 주세요.") @Pattern(regexp = "\\d{6}", message = "6자리 코드를 입력해 주세요.") String code) {
    }

    public record JoinRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Email(message = "이메일 형식을 확인해 주세요.") @Pattern(regexp = EMAIL_ASCII, message = EMAIL_ASCII_MESSAGE) String email,
            @NotBlank(message = "닉네임을 입력해 주세요.") @Size(min = 2, max = 12, message = "닉네임은 2~12자로 입력해 주세요.") String nickname,
            @NotBlank(message = "비밀번호를 입력해 주세요.") String password,
            @AssertTrue(message = "이용약관에 동의해 주세요.") boolean termsAgreed,
            @AssertTrue(message = "개인정보 수집·이용에 동의해 주세요.") boolean privacyAgreed,
            @AssertTrue(message = "만 14세 이상만 가입할 수 있습니다.") boolean ageConfirmed,
            boolean marketingAgreed) {
        public JoinRequest {
            nickname = nickname == null ? null : nickname.strip();
        }
    }

    /** 구글로 처음 온 사람의 가입. 이메일은 세션의 가입 대기(GoogleSignup)에서 가져오고, 닉네임·동의 규칙은 일반 가입과 같다. */
    public record GoogleJoinRequest(
            @NotBlank(message = "닉네임을 입력해 주세요.") @Size(min = 2, max = 12, message = "닉네임은 2~12자로 입력해 주세요.") String nickname,
            @AssertTrue(message = "이용약관에 동의해 주세요.") boolean termsAgreed,
            @AssertTrue(message = "개인정보 수집·이용에 동의해 주세요.") boolean privacyAgreed,
            @AssertTrue(message = "만 14세 이상만 가입할 수 있습니다.") boolean ageConfirmed,
            boolean marketingAgreed) {
        public GoogleJoinRequest {
            nickname = nickname == null ? null : nickname.strip();
        }
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "링크가 올바르지 않습니다.") String token,
            @NotBlank(message = "새 비밀번호를 입력해 주세요.") String newPassword) {
    }
}
