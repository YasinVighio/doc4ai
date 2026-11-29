package org.codekraken.doc4ai.changerequest;

import java.util.List;

import org.codekraken.doc4ai.changerequest.domain.ChangeRequest;
import org.codekraken.doc4ai.changerequest.domain.ChangeRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

interface ChangeRequestRepository extends JpaRepository<ChangeRequest, Long> {

    List<ChangeRequest> findByDocumentIdOrderByIdAsc(long documentId);

    List<ChangeRequest> findByAssigneeUserIdIsNullAndStatusNotOrderByIdAsc(ChangeRequestStatus status);

    List<ChangeRequest> findByAssigneeUserId(Long assigneeUserId);
}
