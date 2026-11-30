package org.codekraken.doc4ai;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.codekraken.doc4ai.changerequest.ChangeRequestService;
import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.codekraken.doc4ai.doctype.DocumentTypeService;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeRequest;
import org.codekraken.doc4ai.document.DocumentService;
import org.codekraken.doc4ai.document.SharingService;
import org.codekraken.doc4ai.document.SuggestionService;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.privategroup.PrivateGroupService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.codekraken.doc4ai.workspace.WorkspaceService;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
import org.springframework.beans.factory.annotation.Autowired;

/** Shared fixture for Phase 2: services plus small builders for users, structure and documents. */
public abstract class Phase2TestSupport extends FoundationTestSupport {

    protected static final String ORIGINAL = "Original content";
    protected static final String CHANGED = "Changed content";

    @Autowired
    protected WorkspaceService workspaceService;

    @Autowired
    protected DocGroupService docGroupService;

    @Autowired
    protected DocumentTypeService documentTypeService;

    @Autowired
    protected PrivateGroupService privateGroupService;

    @Autowired
    protected DocumentService documentService;

    @Autowired
    protected SharingService sharingService;

    @Autowired
    protected SuggestionService suggestionService;

    @Autowired
    protected ChangeRequestService changeRequestService;

    private final Map<String, Long> groupIdByUser = new HashMap<>();
    private final Map<String, Long> userIdByName = new HashMap<>();

    /** Creates the user (and a personal group) on first use and grants the actions at the scope. */
    protected UserSummary allow(String username, Scope scope, String entity, String... actions) {
        if (!groupIdByUser.containsKey(username)) {
            UserSummary user = createUser("Name of " + username, username);
            GroupSummary group = groupService.createGroup(SU, "Group of " + username);
            groupService.addUser(SU, group.id(), user.id());
            groupIdByUser.put(username, group.id());
            userIdByName.put(username, user.id());
        }
        for (String action : actions) {
            groupService.grantPermission(SU, groupIdByUser.get(username), scope, entity, action);
        }
        joinAllWorkspaces();
        return new UserSummary(userIdByName.get(username), "Name of " + username, username, true, false);
        // id is the real persisted id; other fields are descriptive only
    }

    /** Creates a user in a personal group that holds no grants. */
    protected UserSummary userWithoutGrants(String username) {
        return allow(username, Scope.global(), "NONE", new String[0]);
    }

    protected long userId(String username) {
        return userIdByName.get(username);
    }

    protected long groupIdOf(String username) {
        return groupIdByUser.get(username);
    }

    protected WorkspaceDto workspace(PublishingMode mode) {
        WorkspaceDto created = workspaceService.createWorkspace(SU,
                new WorkspaceRequest("Workspace " + mode, "desc", mode));
        joinAllWorkspaces();
        return created;
    }

    protected DocGroupDto docGroup(long workspaceId, String name, PublishingMode modeOrNull) {
        return docGroupService.createDocGroup(SU, workspaceId, new DocGroupRequest(name, "desc", modeOrNull));
    }

    protected DocumentTypeDto docType() {
        return documentTypeService.createDocumentType(SU, new DocumentTypeRequest("Guide", "How-to guide"));
    }

    protected DestinationRef inWorkspace(long id) {
        return new DestinationRef(DestinationType.WORKSPACE, id);
    }

    protected DestinationRef inDocGroup(long id) {
        return new DestinationRef(DestinationType.DOC_GROUP, id);
    }

    protected DestinationRef inPrivateGroup(long id) {
        return new DestinationRef(DestinationType.PRIVATE_GROUP, id);
    }

    protected DestinationRef privateRoot() {
        return new DestinationRef(DestinationType.PRIVATE, null);
    }

    protected DocumentDto createDoc(String actor, long typeId, DestinationRef destination, String title) {
        return documentService.createDocument(actor,
                new CreateDocumentRequest(title, typeId, ORIGINAL, Set.of(), destination));
    }
}
