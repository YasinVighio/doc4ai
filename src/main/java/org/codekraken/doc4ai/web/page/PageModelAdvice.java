package org.codekraken.doc4ai.web.page;

import java.util.Objects;

import org.codekraken.doc4ai.notification.NotificationService;
import org.codekraken.doc4ai.security.PermissionService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import lombok.RequiredArgsConstructor;

/** Gives every page the logged-in user for the navigation bar. */
@ControllerAdvice(basePackages = "org.codekraken.doc4ai.web.page")
@RequiredArgsConstructor
class PageModelAdvice {

    private static final String SUPER_USER_AUTHORITY = "ROLE_SUPER_USER";

    private final NotificationService notificationService;
    private final PermissionService permissionService;

    @ModelAttribute("account")
    AccountView account(Authentication authentication) {
        if (Objects.isNull(authentication) || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }

        boolean superUser = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(SUPER_USER_AUTHORITY::equals);

        String username = authentication.getName();
        return new AccountView(username, superUser, notificationService.unreadCount(username),
                permissionService.isAllowed(username, "WORKSPACE", "CREATE"),
                permissionService.isAllowed(username, "DOCUMENT_TYPE", "VIEW"));
    }
}
