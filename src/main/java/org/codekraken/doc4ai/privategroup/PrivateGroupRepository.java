package org.codekraken.doc4ai.privategroup;

import java.util.List;

import org.codekraken.doc4ai.privategroup.domain.PrivateGroup;
import org.springframework.data.jpa.repository.JpaRepository;

interface PrivateGroupRepository extends JpaRepository<PrivateGroup, Long> {

    List<PrivateGroup> findByOwnerIdOrderByIdAsc(long ownerId);
}
