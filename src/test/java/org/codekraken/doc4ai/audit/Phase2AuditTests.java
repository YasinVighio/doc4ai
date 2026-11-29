package org.codekraken.doc4ai.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.changerequest.dto.ChangeRequestDto;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeRequest;
import org.codekraken.doc4ai.privategroup.dto.PrivateGroupDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class Phase2AuditTests extends Phase2TestSupport {

    private static final String SECRET = "TOP-SECRET-BODY-TEXT";

    private List<String> actions() {
        return auditService.findAll(SU).stream().map(AuditRecord::action).toList();
    }

    @Test
    @DisplayName("P2-38: structure mutations are audited with the actor")
    void shouldAuditStructureMutations() {
        WorkspaceDto ws = workspaceService.createWorkspace(SU, new WorkspaceRequest("W", "d", PublishingMode.DIRECT));
        workspaceService.updateWorkspace(SU, ws.id(), new WorkspaceRequest("W2", "d", PublishingMode.DIRECT));
        DocGroupDto group = docGroupService.createDocGroup(SU, ws.id(), new DocGroupRequest("G", "d", null));
        docGroupService.updateDocGroup(SU, group.id(), new DocGroupRequest("G2", "d", null));
        docGroupService.deleteDocGroup(SU, group.id());
        DocumentTypeDto type = documentTypeService.createDocumentType(SU, new DocumentTypeRequest("T", "d"));
        documentTypeService.updateDocumentType(SU, type.id(), new DocumentTypeRequest("T2", "d"));
        documentTypeService.deleteDocumentType(SU, type.id());

        assertThat(actions()).contains("WORKSPACE_CREATED", "WORKSPACE_UPDATED", "DOC_GROUP_CREATED",
                "DOC_GROUP_UPDATED", "DOC_GROUP_DELETED", "DOCUMENT_TYPE_CREATED", "DOCUMENT_TYPE_UPDATED",
                "DOCUMENT_TYPE_DELETED");
        assertThat(auditService.findAll(SU)).filteredOn(r -> r.action().equals("WORKSPACE_CREATED"))
                .extracting(AuditRecord::actor).containsExactly(SU);
    }

    @Test
    @DisplayName("P2-38: private group create and delete are audited")
    void shouldAuditPrivateGroupMutations() {
        userWithoutGrants("owner");
        PrivateGroupDto group = privateGroupService.createPrivateGroup("owner", "Drafts");
        privateGroupService.deletePrivateGroup("owner", group.id());

        assertThat(actions()).contains("PRIVATE_GROUP_CREATED", "PRIVATE_GROUP_DELETED");
    }

    @Test
    @DisplayName("P2-38: document lifecycle mutations are audited")
    void shouldAuditDocumentLifecycle() {
        DocumentTypeDto type = docType();
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        WorkspaceDto target = workspace(PublishingMode.DIRECT);
        DocumentDto approved = createDoc(SU, type.id(), inWorkspace(ws.id()), "A");
        DocumentDto rejected = createDoc(SU, type.id(), inWorkspace(ws.id()), "B");
        documentService.approveDocument(SU, approved.id());
        documentService.rejectDocument(SU, rejected.id());
        documentService.updateDocument(SU, approved.id(), new UpdateDocumentRequest("A", type.id(), CHANGED, Set.of()));
        documentService.moveDocument(SU, approved.id(), inWorkspace(target.id()));
        documentService.deleteDocument(SU, approved.id());

        assertThat(actions()).contains("DOCUMENT_CREATED", "DOCUMENT_UPDATED", "DOCUMENT_APPROVED",
                "DOCUMENT_REJECTED", "DOCUMENT_MOVED", "DOCUMENT_DELETED");
    }

    @Test
    @DisplayName("P2-38: sharing a document is audited")
    void shouldAuditSharing() {
        DocumentTypeDto type = docType();
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocumentDto doc = createDoc(SU, type.id(), privateRoot(), "Mine");

        sharingService.shareDocument(SU, doc.id(), inWorkspace(ws.id()));

        assertThat(actions()).contains("DOCUMENT_SHARED");
    }

    @Test
    @DisplayName("P2-38: change request submit, assign and complete are audited")
    void shouldAuditChangeRequests() {
        DocumentTypeDto type = docType();
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Doc");
        allow("assignee", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "UPDATE");
        ChangeRequestDto cr = changeRequestService.submit(SU, doc.id(),
                new SubmitChangeRequest("fix", RecipientType.WORKSPACE, null));
        changeRequestService.reassign(SU, cr.id(), userId("assignee"));
        changeRequestService.complete(SU, cr.id());

        assertThat(actions()).contains("CHANGE_REQUEST_SUBMITTED", "CHANGE_REQUEST_ASSIGNED",
                "CHANGE_REQUEST_COMPLETED");
    }

    @Test
    @DisplayName("P2-38: audit details never contain document content")
    void shouldNotLeakDocumentContent_whenAuditing() {
        DocumentTypeDto type = docType();
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocumentDto doc = documentService.createDocument(SU, new CreateDocumentRequest("Secret doc", type.id(),
                SECRET, Set.of(), inWorkspace(ws.id())));
        documentService.updateDocument(SU, doc.id(),
                new UpdateDocumentRequest("Secret doc", type.id(), SECRET + " v2", Set.of()));
        documentService.deleteDocument(SU, doc.id());

        assertThat(auditService.findAll(SU)).extracting(AuditRecord::details)
                .allSatisfy(details -> assertThat(details == null ? "" : details).doesNotContain(SECRET));
    }
}
