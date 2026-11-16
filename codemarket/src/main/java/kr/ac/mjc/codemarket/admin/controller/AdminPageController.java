package kr.ac.mjc.codemarket.admin.controller;

import kr.ac.mjc.codemarket.admin.service.AdminQueryService;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 관리자 화면(X01). SecurityConfig가 /admin/**를 관리자에게만 연다. */
@Controller
public class AdminPageController {

    private final AdminQueryService admin;

    public AdminPageController(AdminQueryService admin) {
        this.admin = admin;
    }

    @GetMapping("/admin")
    public String index(@RequestParam(defaultValue = "1") int page, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("adminName", principal.getNickname());
        model.addAttribute("summary", admin.summary());
        model.addAttribute("reviews", admin.reviewQueue());
        model.addAttribute("members", admin.members(page));
        return "admin/index";
    }
}
