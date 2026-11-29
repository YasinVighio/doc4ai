package org.codekraken.doc4ai.group;

import org.codekraken.doc4ai.group.domain.UserGroup;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface UserGroupRepository extends JpaRepository<UserGroup, Long> {

    Optional<UserGroup> findByName(String name);

    boolean existsByName(String name);
}
