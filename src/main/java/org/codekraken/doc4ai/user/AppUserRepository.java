package org.codekraken.doc4ai.user;

import org.codekraken.doc4ai.user.domain.AppUser;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsernameKey(String usernameKey);

    boolean existsByUsernameKey(String usernameKey);

    Optional<AppUser> findFirstBySuperUserTrue();

    List<AppUser> findTop10ByNameContainingIgnoreCaseOrUsernameContainingIgnoreCaseOrderByUsernameAsc(
            String name, String username);

    @Query("""
            select u from AppUser u where u.active = true
            and (lower(u.name) like lower(concat('%', :term, '%')) or lower(u.username) like lower(concat('%', :term, '%')))
            order by u.username
            """)
    List<AppUser> searchActive(@Param("term") String term, Pageable page);

    List<AppUser> findByActiveTrueOrderByIdAsc();
}
