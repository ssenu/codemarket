package kr.ac.mjc.codemarket.notification.controller;

import java.util.List;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.notification.dto.NotificationView;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 🔔 알림 목록(스펙 7.7). 로그인한 회원 본인의 알림만 보인다(SecurityConfig가 로그인을 요구한다). */
@Controller
public class NotificationPageController {

    private final NotificationService notifications;

    public NotificationPageController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/notifications")
    public String list(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        List<NotificationView> items = notifications.recent(principal.getId());
        model.addAttribute("items", items);
        model.addAttribute("unread", items.stream().filter(NotificationView::unread).count());
        return "notification/list";
    }
}
