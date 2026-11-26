package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.outsourcing.service.UnreadChats;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** 모든 템플릿에서 쓰는 값. 공통 레이아웃이 읽는다. */
@ControllerAdvice
public class GlobalModelAdvice {

    private final AppProperties properties;
    private final NotificationService notifications;
    private final UnreadChats chats;

    public GlobalModelAdvice(AppProperties properties, NotificationService notifications, UnreadChats chats) {
        this.properties = properties;
        this.notifications = notifications;
        this.chats = chats;
    }

    @ModelAttribute("appName")
    public String appName() {
        return properties.name();
    }

    @ModelAttribute("currentUser")
    public UserPrincipal currentUser(@AuthenticationPrincipal UserPrincipal principal) {
        return principal;
    }

    /** 상단 메뉴의 🔔·💬 수. 레이아웃이 읽을 때만 조회한다(HeaderBadges). 로그인하지 않았으면 null이다. */
    @ModelAttribute("headerBadges")
    public HeaderBadges headerBadges(@AuthenticationPrincipal UserPrincipal principal) {
        return principal == null ? null : new HeaderBadges(principal.getId(), notifications, chats);
    }

    /** 좁은 화면 하단 탭 바에서 켜질 탭(NavTab). 표에 없는 경로면 null이다. */
    @ModelAttribute("navTab")
    public String navTab(HttpServletRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return NavTab.of(request.getRequestURI().substring(request.getContextPath().length()), principal != null);
    }
}
