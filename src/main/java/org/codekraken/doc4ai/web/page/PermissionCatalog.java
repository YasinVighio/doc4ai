package org.codekraken.doc4ai.web.page;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** The grantable entity/action pairs, as shown in the group permission checkboxes. */
final class PermissionCatalog {

    static final Map<String, List<String>> ACTIONS_BY_ENTITY = new java.util.LinkedHashMap<>();

    static {
        ACTIONS_BY_ENTITY.put("USER", List.of("CREATE", "VIEW", "DEACTIVATE", "REACTIVATE", "DELETE", "RESET_PASSWORD"));
        ACTIONS_BY_ENTITY.put("USER_GROUP", List.of("CREATE", "VIEW", "UPDATE", "DELETE"));
        ACTIONS_BY_ENTITY.put("WORKSPACE", List.of("CREATE", "VIEW", "UPDATE"));
        ACTIONS_BY_ENTITY.put("DOC_GROUP", List.of("CREATE", "VIEW", "UPDATE", "DELETE"));
        ACTIONS_BY_ENTITY.put("DOCUMENT_TYPE", List.of("CREATE", "VIEW", "UPDATE", "DELETE"));
        ACTIONS_BY_ENTITY.put("DOCUMENT", List.of("CREATE", "VIEW", "UPDATE", "DELETE", "APPROVE", "REJECT",
                "ADD_SUGGESTION", "SUBMIT_CHANGE_REQUEST", "ASSIGN_CHANGE_REQUEST"));
        ACTIONS_BY_ENTITY.put("AUDIT_LOG", List.of("VIEW"));
    }

    private PermissionCatalog() {
    }

    /** All grantable permissions as {@code ENTITY:ACTION}. */
    static Set<String> all() {
        return ACTIONS_BY_ENTITY.entrySet().stream()
                .flatMap(e -> e.getValue().stream().map(action -> e.getKey() + ":" + action))
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }
}
