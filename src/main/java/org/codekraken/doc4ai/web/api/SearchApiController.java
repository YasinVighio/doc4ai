package org.codekraken.doc4ai.web.api;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.document.DocumentSearchService;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.privategroup.PrivateGroupService;
import org.codekraken.doc4ai.user.UserService;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.codekraken.doc4ai.web.dto.DestinationOption;
import org.codekraken.doc4ai.workspace.WorkspaceService;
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

    private static final int MAX_DESTINATIONS = 10;

    private final DocumentSearchService searchService;
    private final UserService userService;
    private final WorkspaceService workspaceService;
    private final DocGroupService docGroupService;
    private final PrivateGroupService privateGroupService;

    @GetMapping("/search")
    List<DocumentDto> searchByTags(Authentication user, @RequestParam Set<String> tags) {
        return searchService.searchByTags(user.getName(), tags);
    }

    @GetMapping("/destinations/search")
    List<DestinationOption> searchDestinations(Authentication user, @RequestParam DestinationType type,
            @RequestParam(name = "q", defaultValue = "") String text) {
        String actor = user.getName();
        String wanted = text.strip().toLowerCase(Locale.ROOT);

        return switch (type) {
            case WORKSPACE -> workspaceService.findWorkspaces(actor, text).stream()
                    .map(workspace -> new DestinationOption(workspace.id(), workspace.name()))
                    .limit(MAX_DESTINATIONS)
                    .toList();
            case DOC_GROUP -> docGroupService.findDocGroups(actor, text).stream()
                    .map(group -> new DestinationOption(group.id(), group.name()))
                    .limit(MAX_DESTINATIONS)
                    .toList();
            case PRIVATE_GROUP -> privateGroupService.listPrivateGroups(actor).stream()
                    .filter(group -> group.name().toLowerCase(Locale.ROOT).contains(wanted))
                    .map(group -> new DestinationOption(group.id(), group.name()))
                    .limit(MAX_DESTINATIONS)
                    .toList();
            case PRIVATE -> List.of();
        };
    }

    @GetMapping("/users/search")
    List<UserSummary> searchUsers(Authentication user, @RequestParam(name = "q", defaultValue = "") String text) {
        return userService.searchUsers(user.getName(), text);
    }
}
