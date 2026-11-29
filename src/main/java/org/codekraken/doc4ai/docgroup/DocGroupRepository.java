package org.codekraken.doc4ai.docgroup;

import java.util.List;

import org.codekraken.doc4ai.docgroup.domain.DocGroup;
import org.springframework.data.jpa.repository.JpaRepository;

interface DocGroupRepository extends JpaRepository<DocGroup, Long> {

    List<DocGroup> findByWorkspaceIdOrderByIdAsc(long workspaceId);
}
