package org.codekraken.doc4ai.notification;

import java.time.Clock;
import java.util.List;

import org.codekraken.doc4ai.notification.domain.Notification;
import org.codekraken.doc4ai.notification.domain.NotificationType;
import org.codekraken.doc4ai.notification.dto.NotificationDto;
import org.codekraken.doc4ai.notification.exception.NotificationNotFoundException;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** In-app notifications: other services publish them, users read and acknowledge their own. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repository;
    private final UserAccountService userAccounts;
    private final PermissionService permissionService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<NotificationDto> list(String username) {
        return repository.findByUserIdOrderByIdDesc(userOf(username).id()).stream()
                .map(NotificationService::toDto).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(String username) {
        return repository.countByUserIdAndReadFalse(userOf(username).id());
    }

    /** Marks the user's own notification as read; someone else's notification looks like it does not exist. */
    @Transactional
    public void markRead(String username, long notificationId) {
        repository.findByIdAndUserId(notificationId, userOf(username).id())
                .orElseThrow(() -> new NotificationNotFoundException(notificationId))
                .setRead(true);
    }

    /** Internal: notifies one user. Does nothing when the user id is null. */
    @Transactional
    public void notifyUser(Long userId, NotificationType type, Long documentId, String message) {
        if (userId != null) {
            repository.save(new Notification(userId, type, documentId, message, clock.instant()));
        }
    }

    /** Internal: notifies every active user who holds the document permission in the scope, except one user. */
    @Transactional
    public void notifyUsersAllowed(String action, Scope scope, Long exceptUserId, NotificationType type,
            Long documentId, String message) {
        for (UserAccount account : userAccounts.findAllActive()) {
            if (!Long.valueOf(account.id()).equals(exceptUserId)
                    && permissionService.isAllowed(account.username(), "DOCUMENT", action, scope)) {
                notifyUser(account.id(), type, documentId, message);
            }
        }
    }

    private UserAccount userOf(String username) {
        return userAccounts.findByUsername(username).filter(UserAccount::active)
                .orElseThrow(() -> new AccessDeniedException("Unknown or inactive user"));
    }

    private static NotificationDto toDto(Notification notification) {
        return new NotificationDto(notification.getId(), notification.getType().name(),
                notification.getDocumentId(), notification.getMessage(), notification.isRead(),
                notification.getCreatedAt());
    }
}
