package kr.ac.mjc.codemarket.user.controller;

import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.ReturnPath;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.user.dto.GoogleSignup;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthPageController {

    private final AppProperties properties;
    private final ObjectProvider<ClientRegistrationRepository> googleRegistrations;
    private final Clock clock;

    public AuthPageController(AppProperties properties, ObjectProvider<ClientRegistrationRepository> googleRegistrations, Clock clock) {
        this.properties = properties;
        this.googleRegistrations = googleRegistrations;
        this.clock = clock;
    }

    /** 키가 있어 구글 로그인이 켜졌을 때만 버튼을 그린다(GoogleLoginConfig). */
    private boolean googleLogin() {
        return googleRegistrations.getIfAvailable() != null;
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String next, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        String safeNext = ReturnPath.sanitize(next);
        if (principal != null) {
            return "redirect:" + (safeNext != null ? safeNext : "/home");
        }
        model.addAttribute("next", safeNext);
        model.addAttribute("googleLogin", googleLogin());
        return "auth/login";
    }

    @GetMapping("/join")
    public String join(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        if (principal != null) {
            return "redirect:/home";
        }
        model.addAttribute("emailVerificationRequired", properties.auth().emailVerificationRequired());
        model.addAttribute("googleLogin", googleLogin());
        return "auth/join";
    }

    /** 구글로 처음 온 사람의 닉네임 화면. 구글 이름은 실명일 수 있어 닉네임 초기값으로 쓰지 않는다. */
    @GetMapping("/join/google")
    public String joinGoogle(@AuthenticationPrincipal UserPrincipal principal, HttpSession session, Model model) {
        if (principal != null) {
            return "redirect:/home";
        }
        if (!(session.getAttribute(GoogleSignup.SESSION_KEY) instanceof GoogleSignup pending)) {
            return "redirect:/login";
        }
        if (!pending.isValid(LocalDateTime.now(clock))) {
            session.removeAttribute(GoogleSignup.SESSION_KEY);
            return "redirect:/login?google=expired";
        }
        model.addAttribute("email", pending.email());
        return "auth/join-google";
    }

    @GetMapping("/password/forgot")
    public String passwordForgot() {
        return "auth/password-forgot";
    }

    @GetMapping("/password/reset")
    public String passwordReset(@RequestParam(required = false) String token, Model model) {
        model.addAttribute("token", token);
        return "auth/password-reset";
    }
}
