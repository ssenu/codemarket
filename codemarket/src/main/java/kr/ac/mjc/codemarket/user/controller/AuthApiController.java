package kr.ac.mjc.codemarket.user.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.io.Serializable;
import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.EmailRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.JoinRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.ResetPasswordRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.VerifyCodeRequest;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.AccountService;
import kr.ac.mjc.codemarket.user.service.EmailTokenService;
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

    private final AccountService accounts;
    private final EmailTokenService emailTokens;
    private final Clock clock;

    public AuthApiController(AccountService accounts, EmailTokenService emailTokens, Clock clock) {
        this.accounts = accounts;
        this.emailTokens = emailTokens;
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
