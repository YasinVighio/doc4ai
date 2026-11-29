package org.codekraken.doc4ai.notification;

import java.util.List;
import java.util.Optional;

import org.codekraken.doc4ai.notification.domain.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdOrderByIdDesc(long userId);

    long countByUserIdAndReadFalse(long userId);

    Optional<Notification> findByIdAndUserId(long id, long userId);
}
