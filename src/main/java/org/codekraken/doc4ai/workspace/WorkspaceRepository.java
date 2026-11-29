package org.codekraken.doc4ai.workspace;

import org.codekraken.doc4ai.workspace.domain.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;

interface WorkspaceRepository extends JpaRepository<Workspace, Long> {
}
