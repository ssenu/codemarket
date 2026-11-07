package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.service.UnreadChats;

/**
 * 상단 메뉴의 🔔 안 읽은 알림 수와 💬 안 읽은 대화 수. 템플릿이 값을 처음 읽을 때 한 번만 조회한다.
 * 모든 요청(API 포함)에 모델 값이 만들어지므로, 화면을 그리지 않는 API 요청은 DB를 조회하지 않게 미뤄 둔다. 폴링하지 않는다(스펙 7.7).
 */
public class HeaderBadges {

    private final long userId;
    private final NotificationService notifications;
    private final UnreadChats chats;
    private Long notificationCount;
    private Long chatCount;

    public HeaderBadges(long userId, NotificationService notifications, UnreadChats chats) {
        this.userId = userId;
        this.notifications = notifications;
        this.chats = chats;
    }

    public long getNotifications() {
        if (notificationCount == null) {
            notificationCount = notifications.unreadCount(userId);
        }
        return notificationCount;
    }

    /** 99를 넘으면 "99+"로 보인다. */
    public String getNotificationLabel() {
        return getNotifications() > 99 ? "99+" : String.valueOf(getNotifications());
    }

    public long getChats() {
        if (chatCount == null) {
            chatCount = chats.rooms(userId);
        }
        return chatCount;
    }
}
