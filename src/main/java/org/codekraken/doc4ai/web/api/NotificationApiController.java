package org.codekraken.doc4ai.web.api;

import java.util.List;

import org.codekraken.doc4ai.notification.NotificationService;
import org.codekraken.doc4ai.notification.dto.NotificationDto;
import org.codekraken.doc4ai.web.dto.CountDto;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
class NotificationApiController {

    private final NotificationService notificationService;

    @GetMapping
    List<NotificationDto> list(Authentication user) {
        return notificationService.list(user.getName());
    }

    @GetMapping("/unread-count")
    CountDto unreadCount(Authentication user) {
        return new CountDto(notificationService.unreadCount(user.getName()));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(Authentication user, @PathVariable long id) {
        notificationService.markRead(user.getName(), id);
    }
}
