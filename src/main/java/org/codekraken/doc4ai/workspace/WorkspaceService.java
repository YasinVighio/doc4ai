package org.codekraken.doc4ai.workspace;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.codekraken.doc4ai.user.exception.UserNotFoundException;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.domain.Workspace;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceMember;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
import org.codekraken.doc4ai.workspace.exception.WorkspaceNotFoundException;
import org.codekraken.doc4ai.workspace.util.WorkspaceMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Workspaces are never deleted; they can only be created and updated. */
@Service
@RequiredArgsConstructor
public class WorkspaceService {

    private static final String ENTITY = "WORKSPACE";

    private final WorkspaceRepository repository;
    private final PermissionService permissionService;
    private final UserAccountService userAccounts;
    private final AuditService auditService;

    @Transactional
    public WorkspaceDto createWorkspace(String actor, WorkspaceRequest request) {
        permissionService.requireAllowed(actor, ENTITY, "CREATE", Scope.global());
        validate(request);
        long creatorId = userAccounts.findByUsername(actor).map(UserAccount::id)
                .orElseThrow(() -> new AccessDeniedException("Unknown user"));
        Workspace workspace = repository.save(new Workspace(request.name().strip(), request.description(),
                request.publishingMode(), creatorId));
        auditService.record(actor, "WORKSPACE_CREATED", ENTITY, String.valueOf(workspace.getId()), null);
        return WorkspaceMapper.toDto(workspace);
    }

    /** Membership decides which workspaces a user reaches; their groups decide what they may do there. */
    @Transactional
    public void addMember(String actor, long workspaceId, long userId) {
        permissionService.requireAllowed(actor, ENTITY, "UPDATE", Scope.workspace(workspaceId));
        Workspace workspace = load(workspaceId);
        if (!userAccounts.exists(userId)) {
            throw new UserNotFoundException(userId);
        }

        if (workspace.getMemberIds().add(userId)) {
            auditService.record(actor, "WORKSPACE_MEMBER_ADDED", ENTITY, String.valueOf(workspaceId),
                    "user " + userId);
        }
    }

    @Transactional
    public void removeMember(String actor, long workspaceId, long userId) {
        permissionService.requireAllowed(actor, ENTITY, "UPDATE", Scope.workspace(workspaceId));
        if (load(workspaceId).getMemberIds().remove(userId)) {
            auditService.record(actor, "WORKSPACE_MEMBER_REMOVED", ENTITY, String.valueOf(workspaceId),
                    "user " + userId);
        }
    }

    @Transactional(readOnly = true)
    public List<WorkspaceMember> listMembers(String actor, long workspaceId) {
        permissionService.requireAllowed(actor, ENTITY, "VIEW", Scope.workspace(workspaceId));
        Workspace workspace = load(workspaceId);
        return workspace.getMemberIds().stream()
                .map(userAccounts::findById)
                .flatMap(Optional::stream)
                .map(account -> new WorkspaceMember(account.id(), account.username(),
                        Objects.equals(workspace.getCreatedBy(), account.id())))
                .sorted(Comparator.comparing(WorkspaceMember::username))
                .toList();
    }

    @Transactional
    public WorkspaceDto updateWorkspace(String actor, long id, WorkspaceRequest request) {
        permissionService.requireAllowed(actor, ENTITY, "UPDATE", Scope.workspace(id));
        validate(request);
        Workspace workspace = load(id);
        workspace.setName(request.name().strip());
        workspace.setDescription(request.description());
        workspace.setPublishingMode(request.publishingMode());
        auditService.record(actor, "WORKSPACE_UPDATED", ENTITY, String.valueOf(id), null);
        return WorkspaceMapper.toDto(workspace);
    }

    @Transactional(readOnly = true)
    public WorkspaceDto getWorkspace(String actor, long id) {
        permissionService.requireAllowed(actor, ENTITY, "VIEW", Scope.workspace(id));
        return WorkspaceMapper.toDto(load(id));
    }

    @Transactional(readOnly = true)
    public List<WorkspaceDto> listWorkspaces(String actor) {
        return repository.findAll().stream()
                .filter(workspace -> permissionService.isAllowed(actor, ENTITY, "VIEW",
                        Scope.workspace(workspace.getId())))
                .map(WorkspaceMapper::toDto)
                .toList();
    }

    /** Viewable workspaces whose name contains the text, ignoring case; all viewable ones when the text is blank. */
    @Transactional(readOnly = true)
    public List<WorkspaceDto> findWorkspaces(String actor, String name) {
        String wanted = name == null ? "" : name.strip().toLowerCase(java.util.Locale.ROOT);
        return listWorkspaces(actor).stream()
                .filter(workspace -> workspace.name().toLowerCase(java.util.Locale.ROOT).contains(wanted))
                .toList();
    }

    /** Internal lookup without a permission check, for services that apply their own rules. */
    @Transactional(readOnly = true)
    public PublishingMode publishingModeOf(long id) {
        return load(id).getPublishingMode();
    }

    private Workspace load(long id) {
        return repository.findById(id).orElseThrow(() -> new WorkspaceNotFoundException(id));
    }

    private static void validate(WorkspaceRequest request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Workspace name is required");
        }
        if (request.publishingMode() == null) {
            throw new IllegalArgumentException("Publishing mode is required");
        }
    }
}
