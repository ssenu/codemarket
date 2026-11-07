package kr.ac.mjc.codemarket.notification.repository;

import kr.ac.mjc.codemarket.notification.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    long countByUserIdAndReadAtIsNull(Long userId);
}
