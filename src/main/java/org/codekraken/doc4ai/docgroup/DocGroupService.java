package org.codekraken.doc4ai.docgroup;

import java.util.List;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.docgroup.domain.DocGroup;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupInfo;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.codekraken.doc4ai.docgroup.exception.DocGroupNotEmptyException;
import org.codekraken.doc4ai.docgroup.exception.DocGroupNotFoundException;
import org.codekraken.doc4ai.document.DocumentUsageService;
import org.codekraken.doc4ai.group.UserGroupService;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.WorkspaceService;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DocGroupService {

    private static final String ENTITY = "DOC_GROUP";

    private final DocGroupRepository repository;
    private final WorkspaceService workspaceService;
    private final DocumentUsageService documentUsage;
    private final UserGroupService userGroupService;
    private final PermissionService permissionService;
    private final AuditService auditService;

    @Transactional
    public DocGroupDto createDocGroup(String actor, long workspaceId, DocGroupRequest request) {
        permissionService.requireAllowed(actor, ENTITY, "CREATE", Scope.workspace(workspaceId));
        validate(request);
        PublishingMode workspaceMode = workspaceService.publishingModeOf(workspaceId);
        DocGroup group = repository.save(new DocGroup(workspaceId, request.name().strip(), request.description(),
                request.publishingMode()));
        auditService.record(actor, "DOC_GROUP_CREATED", ENTITY, String.valueOf(group.getId()), null);
        return toDto(group, workspaceMode);
    }

    @Transactional
    public DocGroupDto updateDocGroup(String actor, long id, DocGroupRequest request) {
        permissionService.requireAllowed(actor, ENTITY, "UPDATE", Scope.docGroup(id));
        validate(request);
        DocGroup group = load(id);
        group.setName(request.name().strip());
        group.setDescription(request.description());
        group.setPublishingMode(request.publishingMode());
        auditService.record(actor, "DOC_GROUP_UPDATED", ENTITY, String.valueOf(id), null);
        return toDto(group, workspaceService.publishingModeOf(group.getWorkspaceId()));
    }

    @Transactional(readOnly = true)
    public DocGroupDto getDocGroup(String actor, long id) {
        permissionService.requireAllowed(actor, ENTITY, "VIEW", Scope.docGroup(id));
        DocGroup group = load(id);
        return toDto(group, workspaceService.publishingModeOf(group.getWorkspaceId()));
    }

    @Transactional(readOnly = true)
    public List<DocGroupDto> listDocGroups(String actor, long workspaceId) {
        PublishingMode workspaceMode = workspaceService.publishingModeOf(workspaceId);
        return repository.findByWorkspaceIdOrderByIdAsc(workspaceId).stream()
                .filter(group -> permissionService.isAllowed(actor, ENTITY, "VIEW", Scope.docGroup(group.getId())))
                .map(group -> toDto(group, workspaceMode))
                .toList();
    }

    /** Viewable doc groups of any workspace whose name contains the text, ignoring case. */
    @Transactional(readOnly = true)
    public List<DocGroupDto> findDocGroups(String actor, String name) {
        String wanted = name == null ? "" : name.strip().toLowerCase(java.util.Locale.ROOT);
        return repository.findAll().stream()
                .filter(group -> group.getName().toLowerCase(java.util.Locale.ROOT).contains(wanted))
                .filter(group -> permissionService.isAllowed(actor, ENTITY, "VIEW", Scope.docGroup(group.getId())))
                .map(group -> toDto(group, workspaceService.publishingModeOf(group.getWorkspaceId())))
                .toList();
    }

    @Transactional
    public void deleteDocGroup(String actor, long id) {
        permissionService.requireAllowed(actor, ENTITY, "DELETE", Scope.docGroup(id));
        DocGroup group = load(id);
        if (documentUsage.hasDocumentsInDocGroup(id)) {
            throw new DocGroupNotEmptyException(id);
        }
        repository.delete(group);
        repository.flush();
        userGroupService.removeScopeGrants(Scope.docGroup(id));
        auditService.record(actor, "DOC_GROUP_DELETED", ENTITY, String.valueOf(id), null);
    }

    /** Internal lookup without a permission check, for services that apply their own rules. */
    @Transactional(readOnly = true)
    public DocGroupInfo describe(long id) {
        DocGroup group = load(id);
        return new DocGroupInfo(id, group.getWorkspaceId(),
                effectiveMode(group, workspaceService.publishingModeOf(group.getWorkspaceId())));
    }

    private DocGroup load(long id) {
        return repository.findById(id).orElseThrow(() -> new DocGroupNotFoundException(id));
    }

    private static PublishingMode effectiveMode(DocGroup group, PublishingMode workspaceMode) {
        return group.getPublishingMode() != null ? group.getPublishingMode() : workspaceMode;
    }

    private static DocGroupDto toDto(DocGroup group, PublishingMode workspaceMode) {
        return new DocGroupDto(group.getId(), group.getWorkspaceId(), group.getName(), group.getDescription(),
                group.getPublishingMode(), effectiveMode(group, workspaceMode));
    }

    private static void validate(DocGroupRequest request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Doc group name is required");
        }
    }
}
