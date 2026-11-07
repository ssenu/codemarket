package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.user.service.CreatorProfileService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** 제작자 프로필(O01). 공개 페이지다(SecurityConfig의 /creators/*). 제작자 목록 /creators는 팀원 3의 화면이다. */
@Controller
public class CreatorPageController {

    private final CreatorProfileService creators;

    public CreatorPageController(CreatorProfileService creators) {
        this.creators = creators;
    }

    @GetMapping("/creators/{userId:\\d+}")
    public String profile(@PathVariable long userId, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("creator", creators.profile(userId, principal == null ? null : principal.getId()));
        return "user/creator";
    }
}
