package org.codekraken.doc4ai.web.page;

import org.codekraken.doc4ai.notification.NotificationService;
import org.codekraken.doc4ai.token.McpTokenService;
import org.codekraken.doc4ai.token.dto.CreatedToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import lombok.RequiredArgsConstructor;

/** The user's own tokens and notifications. */
@Controller
@RequiredArgsConstructor
class AccountPageController {

    private final McpTokenService tokenService;
    private final NotificationService notificationService;

    @GetMapping("/tokens")
    String tokens(Authentication user, Model model) {
        model.addAttribute("tokens", tokenService.listTokens(user.getName()));
        return "tokens";
    }

    /** Shows the new secret on this response only; it cannot be read again. */
    @PostMapping("/tokens")
    String createToken(Authentication user, @RequestParam String name,
            @RequestParam(required = false) Integer expiresInDays, Model model) {
        CreatedToken created = tokenService.createToken(user.getName(), name, expiresInDays);
        model.addAttribute("createdSecret", created.secret());
        model.addAttribute("createdName", created.name());
        return tokens(user, model);
    }

    @PostMapping("/tokens/{id}/revoke")
    String revokeToken(Authentication user, @PathVariable long id) {
        tokenService.revokeToken(user.getName(), id);
        return "redirect:/tokens";
    }

    @GetMapping("/notifications")
    String notifications(Authentication user, Model model) {
        model.addAttribute("notifications", notificationService.list(user.getName()));
        return "notifications";
    }

    @PostMapping("/notifications/{id}/read")
    String markRead(Authentication user, @PathVariable long id) {
        notificationService.markRead(user.getName(), id);
        return "redirect:/notifications";
    }
}
