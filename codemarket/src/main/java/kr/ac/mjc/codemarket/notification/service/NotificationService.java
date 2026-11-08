package kr.ac.mjc.codemarket.notification.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.notification.dto.NotificationView;
import kr.ac.mjc.codemarket.notification.model.Notification;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.repository.NotificationRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 사이트 안 알림(스펙 7.7). 각 기능이 notify()를 부르고, 회원은 🔔 목록(/notifications)에서 본다. 페이지를 열 때 안 읽은 수를 보여 주며
 * 폴링하지 않는다. 일반 채팅 메시지는 알림을 만들지 않는다(💬 표시로만 알린다).
 */
@Service
public class NotificationService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, UserRepository users, Clock clock) {
        this.notifications = notifications;
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public void notify(long userId, NotificationType type, String message, String link) {
        notifications.save(new Notification(users.getReferenceById(userId), type, message, link));
    }

    @Transactional(readOnly = true)
    public long unreadCount(long userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }

    /** 최근 50개를 새것부터. */
    @Transactional(readOnly = true)
    public List<NotificationView> recent(long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return notifications.findTop50ByUserIdOrderByIdDesc(userId).stream()
                .map(n -> new NotificationView(n.getId(), icon(n.getType()), n.getMessage(), n.getLink(), when(n.getCreatedAt(), now),
                        n.getReadAt() == null))
                .toList();
    }

    /** 읽은 것으로 남기고 옮겨 갈 주소를 돌려준다. 남의 알림은 있는지 알리지 않는다(404). */
    @Transactional
    public String markRead(long notificationId, long userId) {
        Notification notification = notifications.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> BusinessException.notFound("알림을 찾을 수 없습니다."));
        notification.markRead(LocalDateTime.now(clock));
        return notification.getLink();
    }

    @Transactional
    public void markAllRead(long userId) {
        notifications.markAllRead(userId, LocalDateTime.now(clock));
    }

    private static String when(LocalDateTime at, LocalDateTime now) {
        Duration ago = Duration.between(at, now);
        if (ago.toMinutes() < 1) {
            return "방금 전";
        }
        if (ago.toHours() < 1) {
            return ago.toMinutes() + "분 전";
        }
        if (ago.toDays() < 1) {
            return ago.toHours() + "시간 전";
        }
        return at.toLocalDate().equals(now.toLocalDate().minusDays(1)) ? "어제" : at.format(DAY);
    }

    private static String icon(NotificationType type) {
        return switch (type) {
            case ORDER_RECEIVED -> "cart";
            case REQUEST_RECEIVED -> "inbox";
            case PROPOSAL_RECEIVED, PROPOSAL_SELECTED -> "send";
            case QUOTE_RECEIVED, QUOTE_ACCEPTED -> "clipboard";
            case CONTRACT_AGREED, CONTRACT_PAID, CONTRACT_CANCELLED -> "file-text";
            case DELIVERY_SUBMITTED, DELIVERY_APPROVED -> "box";
            case REVISION_REQUESTED -> "refresh";
            case ISSUE_OPENED, ISSUE_STATUS_CHANGED, ISSUE_COMMENTED -> "bug";
            case PRODUCT_APPROVED, PRODUCT_REJECTED -> "tag";
        };
    }
}
