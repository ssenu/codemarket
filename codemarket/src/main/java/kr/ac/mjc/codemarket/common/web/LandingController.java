package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 처음 온 사람에게 서비스를 소개하는 랜딩(/). 로그인한 사람은 바로 홈(/home)으로 보낸다. 랜딩은 DB를 읽지 않는다. */
@Controller
public class LandingController {

    @GetMapping("/")
    public String landing(@AuthenticationPrincipal UserPrincipal principal) {
        return principal != null ? "redirect:/home" : "landing/index";
    }
}
