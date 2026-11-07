package kr.ac.mjc.codemarket.notification.controller;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 알림 API(스펙 8.2). 회원 본인의 알림만 바꾼다. 남의 알림은 404다. */
@RestController
public class NotificationApiController {

    /** 읽은 뒤 옮겨 갈 주소. */
    public record Opened(String link) {
    }

    private final NotificationService notifications;

    public NotificationApiController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @PostMapping("/api/notifications/{id}/read")
    public ApiResponse<Opened> read(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new Opened(notifications.markRead(id, principal.getId())));
    }

    @PostMapping("/api/notifications/read-all")
    public ApiResponse<Void> readAll(@AuthenticationPrincipal UserPrincipal principal) {
        notifications.markAllRead(principal.getId());
        return ApiResponse.ok();
    }
}
