package kr.ac.mjc.codemarket.user.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.io.Serializable;
import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.security.GoogleLogin;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.EmailRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.GoogleJoinRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.JoinRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.ResetPasswordRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.VerifyCodeRequest;
import kr.ac.mjc.codemarket.user.dto.GoogleSignup;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.AccountService;
import kr.ac.mjc.codemarket.user.service.EmailTokenService;
import kr.ac.mjc.codemarket.user.service.GoogleAccountService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    private static final String VERIFIED_EMAIL = "verifiedEmail";
    private static final int VERIFIED_MINUTES = 30;

    private record VerifiedEmail(String email, LocalDateTime expiresAt) implements Serializable {
    }

    /** 구글 가입 뒤 브라우저가 옮겨 갈 주소. 로그인 화면의 next 또는 /home이다. */
    public record GoogleJoinResult(String redirect) {
    }

    private final AccountService accounts;
    private final EmailTokenService emailTokens;
    private final GoogleAccountService googleAccounts;
    private final GoogleLogin googleLogin;
    private final Clock clock;

    public AuthApiController(AccountService accounts, EmailTokenService emailTokens, GoogleAccountService googleAccounts,
            GoogleLogin googleLogin, Clock clock) {
        this.accounts = accounts;
        this.emailTokens = emailTokens;
        this.googleAccounts = googleAccounts;
        this.googleLogin = googleLogin;
        this.clock = clock;
    }

    @PostMapping("/email-code")
    public ApiResponse<Void> sendCode(@Valid @RequestBody EmailRequest request, HttpServletRequest http) {
        emailTokens.issueSignupCode(User.normalizeEmail(request.email()), http.getRemoteAddr());
        return ApiResponse.ok();
    }

    @PostMapping("/email-code/verify")
    public ApiResponse<Void> verifyCode(@Valid @RequestBody VerifyCodeRequest request, HttpSession session) {
        String email = User.normalizeEmail(request.email());
        emailTokens.verifySignupCode(email, request.code());
        session.setAttribute(VERIFIED_EMAIL, new VerifiedEmail(email, LocalDateTime.now(clock).plusMinutes(VERIFIED_MINUTES)));
        return ApiResponse.ok();
    }

    @PostMapping("/join")
    public ApiResponse<Void> join(@Valid @RequestBody JoinRequest request, HttpSession session) {
        accounts.join(request, verifiedEmail(session));
        session.removeAttribute(VERIFIED_EMAIL);
        return ApiResponse.ok();
    }

    /** 구글 가입 대기(세션, 10분)가 있어야 한다. 계정을 만들고 바로 로그인시킨다. */
    @PostMapping("/join/google")
    public ApiResponse<GoogleJoinResult> joinWithGoogle(@AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody GoogleJoinRequest request, HttpServletRequest http, HttpServletResponse response) {
        if (principal != null) {
            throw BusinessException.conflict("이미 로그인되어 있습니다. 로그아웃한 뒤 다시 시도해 주세요.");
        }
        HttpSession session = http.getSession(false);
        if (session == null || !(session.getAttribute(GoogleSignup.SESSION_KEY) instanceof GoogleSignup pending)
                || !pending.isValid(LocalDateTime.now(clock))) {
            throw BusinessException.badRequest("구글 로그인 시간이 지났습니다. Google로 계속하기를 다시 눌러 주세요.");
        }
        long userId = googleAccounts.join(pending, request);
        session.removeAttribute(GoogleSignup.SESSION_KEY);
        googleLogin.logIn(http, response, userId);
        String next = googleLogin.takeNext(http);
        return ApiResponse.ok(new GoogleJoinResult(next != null ? next : "/home"));
    }

    @PostMapping("/password/forgot")
    public ApiResponse<Void> forgotPassword(@Valid @RequestBody EmailRequest request, HttpServletRequest http) {
        emailTokens.issuePasswordReset(User.normalizeEmail(request.email()), http.getRemoteAddr());
        return ApiResponse.ok();
    }

    @PostMapping("/password/reset")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        accounts.resetPassword(request.token(), request.newPassword());
        return ApiResponse.ok();
    }

    private String verifiedEmail(HttpSession session) {
        if (session.getAttribute(VERIFIED_EMAIL) instanceof VerifiedEmail verified
                && verified.expiresAt().isAfter(LocalDateTime.now(clock))) {
            return verified.email();
        }
        return null;
    }
}
