package kr.ac.mjc.codemarket.notification.service;

import kr.ac.mjc.codemarket.notification.model.Notification;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.repository.NotificationRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;

    public NotificationService(NotificationRepository notifications, UserRepository users) {
        this.notifications = notifications;
        this.users = users;
    }

    @Transactional
    public void notify(long userId, NotificationType type, String message, String link) {
        notifications.save(new Notification(users.getReferenceById(userId), type, message, link));
    }

    @Transactional(readOnly = true)
    public long unreadCount(long userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }
}
