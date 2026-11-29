package org.codekraken.doc4ai.web.api;

import java.util.List;
import java.util.Set;

import org.codekraken.doc4ai.document.DocumentSearchService;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.user.UserService;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class SearchApiController {

    private final DocumentSearchService searchService;
    private final UserService userService;

    @GetMapping("/search")
    List<DocumentDto> searchByTags(Authentication user, @RequestParam Set<String> tags) {
        return searchService.searchByTags(user.getName(), tags);
    }

    @GetMapping("/users/search")
    List<UserSummary> searchUsers(Authentication user, @RequestParam(name = "q", defaultValue = "") String text) {
        return userService.searchUsers(user.getName(), text);
    }
}
