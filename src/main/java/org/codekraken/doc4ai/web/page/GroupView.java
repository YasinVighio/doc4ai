package org.codekraken.doc4ai.web.page;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.codekraken.doc4ai.user.dto.UserSummary;

/**
 * A user group on the admin page: its members, its assigned permissions as action labels per entity (scoped
 * grants carry their scope), and the global grants that drive the permission checkboxes.
 */
public record GroupView(long id, String name, List<UserSummary> members, Map<String, List<String>> permissionsByEntity,
        int permissionCount, Set<String> globalPermissions) {
}
