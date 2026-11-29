package org.codekraken.doc4ai.group;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.domain.ScopeType;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.group.domain.GroupPermission;
import org.codekraken.doc4ai.group.domain.UserGroup;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.group.exception.GroupHasMembersException;
import org.codekraken.doc4ai.group.exception.GroupNotFoundException;
import org.codekraken.doc4ai.user.exception.UserNotFoundException;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserGroupService {

    static final String DEFAULT_GROUP_NAME = "Default View Only";
    private static final String ENTITY = "USER_GROUP";
    private static final String TARGET_TYPE = "USER_GROUP";

    private final UserGroupRepository repository;
    private final UserAccountService userAccounts;
    private final PermissionService permissionService;
    private final AuditService auditService;

    @Transactional
    public GroupSummary createGroup(String actor, String name) {
        requirePermission(actor, "CREATE");
        if (repository.existsByName(name)) {
            throw new IllegalArgumentException("Group name already exists: " + name);
        }
        UserGroup group = repository.save(new UserGroup(name));
        auditService.record(actor, "GROUP_CREATED", TARGET_TYPE, String.valueOf(group.getId()), null);
        return toSummary(group);
    }

    @Transactional
    public void grantPermission(String actor, long groupId, String entity, String action) {
        grantPermission(actor, groupId, Scope.global(), entity, action);
    }

    @Transactional
    public void grantPermission(String actor, long groupId, Scope scope, String entity, String action) {
        requirePermission(actor, "UPDATE");
        if (load(groupId).getPermissions().add(GroupPermission.of(entity, action, scope))) {
            auditService.record(actor, "PERMISSION_GRANTED", TARGET_TYPE, String.valueOf(groupId),
                    describe(scope, entity, action));
        }
    }

    @Transactional
    public void revokePermission(String actor, long groupId, String entity, String action) {
        revokePermission(actor, groupId, Scope.global(), entity, action);
    }

    @Transactional
    public void revokePermission(String actor, long groupId, Scope scope, String entity, String action) {
        requirePermission(actor, "UPDATE");
        if (load(groupId).getPermissions().remove(GroupPermission.of(entity, action, scope))) {
            auditService.record(actor, "PERMISSION_REVOKED", TARGET_TYPE, String.valueOf(groupId),
                    describe(scope, entity, action));
        }
    }

    /** Removes every grant tied to a scope that no longer exists (for example a deleted doc group). */
    @Transactional
    public void removeScopeGrants(Scope scope) {
        for (UserGroup group : repository.findAll()) {
            group.getPermissions().removeIf(permission -> permission.scopeType().equals(scope.type().name())
                    && permission.scopeId() == scope.id());
        }
    }

    private static String describe(Scope scope, String entity, String action) {
        String base = entity + ":" + action;
        return scope.type() == ScopeType.GLOBAL ? base : base + " @ " + scope.asText();
    }

    @Transactional
    public void addUser(String actor, long groupId, long userId) {
        requirePermission(actor, "UPDATE");
        if (!userAccounts.exists(userId)) {
            throw new UserNotFoundException(userId);
        }
        if (load(groupId).getMemberIds().add(userId)) {
            auditService.record(actor, "GROUP_MEMBER_ADDED", TARGET_TYPE, String.valueOf(groupId),
                    "user " + userId);
        }
    }

    @Transactional
    public void removeUser(String actor, long groupId, long userId) {
        requirePermission(actor, "UPDATE");
        if (load(groupId).getMemberIds().remove(userId)) {
            auditService.record(actor, "GROUP_MEMBER_REMOVED", TARGET_TYPE, String.valueOf(groupId),
                    "user " + userId);
        }
    }

    /** Deletes the group; its members move to "Default View Only", which must exist when members exist. */
    @Transactional
    public void deleteGroup(String actor, long groupId) {
        requirePermission(actor, "DELETE");
        UserGroup group = load(groupId);
        Set<Long> members = new HashSet<>(group.getMemberIds());
        if (!members.isEmpty()) {
            UserGroup fallback = repository.findByName(DEFAULT_GROUP_NAME)
                    .filter(candidate -> !candidate.getId().equals(groupId))
                    .orElseThrow(() -> new GroupHasMembersException(group.getName(), DEFAULT_GROUP_NAME));
            fallback.getMemberIds().addAll(members);
        }
        repository.delete(group);
        repository.flush();
        auditService.record(actor, "GROUP_DELETED", TARGET_TYPE, String.valueOf(groupId),
                members.isEmpty() ? null : members.size() + " member(s) moved to " + DEFAULT_GROUP_NAME);
    }

    @Transactional(readOnly = true)
    public List<GroupSummary> listGroups(String actor) {
        requirePermission(actor, "VIEW");
        return repository.findAll(Sort.by("id")).stream().map(UserGroupService::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public Set<Long> memberIds(long groupId) {
        return Set.copyOf(load(groupId).getMemberIds());
    }

    @Transactional(readOnly = true)
    public Set<String> permissionsOf(long groupId) {
        return load(groupId).getPermissions().stream().map(GroupPermission::asText).collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public Optional<GroupSummary> findByName(String name) {
        return repository.findByName(name).map(UserGroupService::toSummary);
    }

    private void requirePermission(String actor, String action) {
        if (!permissionService.isAllowed(actor, ENTITY, action)) {
            throw new AccessDeniedException("Missing permission " + ENTITY + ":" + action);
        }
    }

    private UserGroup load(long groupId) {
        return repository.findById(groupId).orElseThrow(() -> new GroupNotFoundException(groupId));
    }

    private static GroupSummary toSummary(UserGroup group) {
        return new GroupSummary(group.getId(), group.getName());
    }
}
