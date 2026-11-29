package org.codekraken.doc4ai.security;

import java.util.List;
import java.util.Optional;

import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;

/** Decides whether a user may perform an action on an entity type, optionally within a scope. */
@Service
@RequiredArgsConstructor
public class PermissionService {

    private static final String SCOPE_GRANT_COUNT = """
            select count(*) from group_permission gp
            join user_group_member m on m.group_id = gp.group_id
            where m.user_id = :userId and gp.scope_type = :scopeType and gp.scope_id = :scopeId
            """;

    private static final String PERMISSION_COUNT =
            SCOPE_GRANT_COUNT + " and gp.entity = :entity and gp.action = :action";

    private static final String WORKSPACE_OF_DOC_GROUP = "select workspace_id from doc_group where id = :id";

    private final UserAccountService userAccounts;
    private final EntityManager entityManager;

    /** Global check: Super User is always allowed; others need the permission through one of their groups. */
    @Transactional(readOnly = true)
    public boolean isAllowed(String username, String entity, String action) {
        return isAllowed(username, entity, action, Scope.global());
    }

    /**
     * Scoped check. The narrowest level that has any grant for the user decides: doc group, else workspace,
     * else global. Super User is always allowed.
     */
    @Transactional(readOnly = true)
    public boolean isAllowed(String username, String entity, String action, Scope scope) {
        return userAccounts.findByUsername(username)
                .filter(UserAccount::active)
                .map(user -> user.superUser() || decide(user.id(), entity, action, scope))
                .orElse(false);
    }

    /** Throws {@link AccessDeniedException} unless the user is allowed in the scope. */
    @Transactional(readOnly = true)
    public void requireAllowed(String username, String entity, String action, Scope scope) {
        if (!isAllowed(username, entity, action, scope)) {
            throw new AccessDeniedException("Missing permission " + entity + ":" + action);
        }
    }

    private boolean decide(long userId, String entity, String action, Scope scope) {
        for (Scope level : levelsOf(scope)) {
            if (count(entityManager.createNativeQuery(SCOPE_GRANT_COUNT), userId, level) > 0) {
                Query query = entityManager.createNativeQuery(PERMISSION_COUNT)
                        .setParameter("entity", entity)
                        .setParameter("action", action);
                return count(query, userId, level) > 0;
            }
        }
        return false;
    }

    /** From the narrowest level to the global one. */
    private List<Scope> levelsOf(Scope scope) {
        return switch (scope.type()) {
            case GLOBAL -> List.of(scope);
            case WORKSPACE -> List.of(scope, Scope.global());
            case DOC_GROUP -> workspaceOfDocGroup(scope.id())
                    .map(workspaceId -> List.of(scope, Scope.workspace(workspaceId), Scope.global()))
                    .orElse(List.of(scope, Scope.global()));
        };
    }

    private Optional<Long> workspaceOfDocGroup(long docGroupId) {
        List<?> rows = entityManager.createNativeQuery(WORKSPACE_OF_DOC_GROUP)
                .setParameter("id", docGroupId).getResultList();
        return rows.stream().findFirst().map(row -> ((Number) row).longValue());
    }

    private static long count(Query query, long userId, Scope level) {
        return ((Number) query
                .setParameter("userId", userId)
                .setParameter("scopeType", level.type().name())
                .setParameter("scopeId", level.id())
                .getSingleResult()).longValue();
    }
}
