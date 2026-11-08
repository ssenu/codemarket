package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.ReturnPath;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthPageController {

    private final AppProperties properties;

    public AuthPageController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String next, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        String safeNext = ReturnPath.sanitize(next);
        if (principal != null) {
            return "redirect:" + (safeNext != null ? safeNext : "/home");
        }
        model.addAttribute("next", safeNext);
        return "auth/login";
    }

    @GetMapping("/join")
    public String join(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        if (principal != null) {
            return "redirect:/home";
        }
        model.addAttribute("emailVerificationRequired", properties.auth().emailVerificationRequired());
        return "auth/join";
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
