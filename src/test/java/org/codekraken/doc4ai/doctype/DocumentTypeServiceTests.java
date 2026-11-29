package org.codekraken.doc4ai.doctype;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeRequest;
import org.codekraken.doc4ai.doctype.exception.DocumentTypeInUseException;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class DocumentTypeServiceTests extends Phase2TestSupport {

    @Test
    @DisplayName("P2-7: user with DOCUMENT_TYPE:CREATE creates a type that can be read back and listed")
    void shouldCreateAndReadType_whenUserMayCreate() {
        allow("admin", Scope.global(), "DOCUMENT_TYPE", "CREATE", "VIEW");

        DocumentTypeDto created = documentTypeService.createDocumentType("admin",
                new DocumentTypeRequest("Runbook", "Ops runbooks"));

        assertThat(documentTypeService.getDocumentType("admin", created.id()).name()).isEqualTo("Runbook");
        assertThat(documentTypeService.listDocumentTypes("admin")).extracting(DocumentTypeDto::name)
                .contains("Runbook");
    }

    @Test
    @DisplayName("P2-7: creating a type without permission is denied")
    void shouldDenyCreate_whenUserLacksPermission() {
        allow("viewer", Scope.global(), "DOCUMENT_TYPE", "VIEW");

        assertThatThrownBy(() -> documentTypeService.createDocumentType("viewer",
                new DocumentTypeRequest("X", "y"))).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-7: update changes name and description")
    void shouldUpdateType_whenUserMayUpdate() {
        DocumentTypeDto type = docType();
        allow("admin", Scope.global(), "DOCUMENT_TYPE", "UPDATE", "VIEW");

        documentTypeService.updateDocumentType("admin", type.id(), new DocumentTypeRequest("Policy", "Policies"));

        assertThat(documentTypeService.getDocumentType("admin", type.id()).name()).isEqualTo("Policy");
    }

    @Test
    @DisplayName("P2-7: unused type can be deleted")
    void shouldDeleteType_whenNotInUse() {
        DocumentTypeDto type = docType();
        allow("admin", Scope.global(), "DOCUMENT_TYPE", "DELETE");

        documentTypeService.deleteDocumentType("admin", type.id());

        assertThat(documentTypeService.listDocumentTypes(SU)).extracting(DocumentTypeDto::id)
                .doesNotContain(type.id());
    }

    @Test
    @DisplayName("P2-7: delete without permission is denied")
    void shouldDenyDelete_whenUserLacksPermission() {
        DocumentTypeDto type = docType();
        allow("admin", Scope.global(), "DOCUMENT_TYPE", "UPDATE");

        assertThatThrownBy(() -> documentTypeService.deleteDocumentType("admin", type.id()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-7: type used by a document cannot be deleted")
    void shouldRefuseDelete_whenTypeIsInUse() {
        DocumentTypeDto type = docType();
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        createDoc(SU, type.id(), inWorkspace(ws.id()), "Doc");

        assertThatThrownBy(() -> documentTypeService.deleteDocumentType(SU, type.id()))
                .isInstanceOf(DocumentTypeInUseException.class);
        assertThat(documentTypeService.listDocumentTypes(SU)).extracting(DocumentTypeDto::id).contains(type.id());
    }
}
