package org.codekraken.doc4ai.security;

import java.util.List;
import java.util.Optional;

import org.codekraken.doc4ai.security.domain.ScopeType;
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

    private static final String MEMBER_COUNT =
            "select count(*) from workspace_member where workspace_id = :workspaceId and user_id = :userId";

    private static final String CREATOR_COUNT =
            "select count(*) from workspace where id = :workspaceId and created_by = :userId";

    private static final String WORKSPACE_ENTITY = "WORKSPACE";
    private static final String VIEW_ACTION = "VIEW";

    private final UserAccountService userAccounts;
    private final EntityManager entityManager;

    /** Global check: Super User is always allowed; others need the permission through one of their groups. */
    @Transactional(readOnly = true)
    public boolean isAllowed(String username, String entity, String action) {
        return isAllowed(username, entity, action, Scope.global());
    }

    /**
     * Scoped check. Inside a workspace or doc group the user must be a member of the workspace (the creator may
     * always view it). Then the narrowest level that has any grant for the user decides: doc group, else
     * workspace, else global. Super User is always allowed.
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
        if (ScopeType.GLOBAL == scope.type()) {
            return decideAtLevels(userId, entity, action, List.of(scope));
        }

        Optional<Long> workspaceId = workspaceOf(scope);
        if (workspaceId.isEmpty()) {
            return false;
        }

        long workspace = workspaceId.get();
        if (isCreatorViewing(userId, entity, action, scope, workspace)) {
            return true;
        }
        if (!isMember(userId, workspace)) {
            return false;
        }

        return decideAtLevels(userId, entity, action, levelsOf(scope, workspace));
    }

    private boolean decideAtLevels(long userId, String entity, String action, List<Scope> levels) {
        for (Scope level : levels) {
            if (count(entityManager.createNativeQuery(SCOPE_GRANT_COUNT), userId, level) > 0) {
                Query query = entityManager.createNativeQuery(PERMISSION_COUNT)
                        .setParameter("entity", entity)
                        .setParameter("action", action);
                return count(query, userId, level) > 0;
            }
        }
        return false;
    }

    private boolean isCreatorViewing(long userId, String entity, String action, Scope scope, long workspaceId) {
        boolean workspaceView = ScopeType.WORKSPACE == scope.type() && WORKSPACE_ENTITY.equals(entity)
                && VIEW_ACTION.equals(action);
        return workspaceView && countInWorkspace(CREATOR_COUNT, userId, workspaceId) > 0;
    }

    private boolean isMember(long userId, long workspaceId) {
        return countInWorkspace(MEMBER_COUNT, userId, workspaceId) > 0;
    }

    private long countInWorkspace(String sql, long userId, long workspaceId) {
        return ((Number) entityManager.createNativeQuery(sql)
                .setParameter("workspaceId", workspaceId)
                .setParameter("userId", userId)
                .getSingleResult()).longValue();
    }

    private Optional<Long> workspaceOf(Scope scope) {
        return switch (scope.type()) {
            case GLOBAL -> Optional.empty();
            case WORKSPACE -> Optional.of(scope.id());
            case DOC_GROUP -> workspaceOfDocGroup(scope.id());
        };
    }

    /** From the narrowest level to the global one. */
    private static List<Scope> levelsOf(Scope scope, long workspaceId) {
        return switch (scope.type()) {
            case GLOBAL -> List.of(scope);
            case WORKSPACE -> List.of(scope, Scope.global());
            case DOC_GROUP -> List.of(scope, Scope.workspace(workspaceId), Scope.global());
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
