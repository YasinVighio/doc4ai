package org.codekraken.doc4ai;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.group.UserGroupService;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.user.UserService;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.BeforeEach;

import jakarta.persistence.EntityManager;

/**
 * Shared fixture: Spring context on the test profile (H2 + Liquibase), rolled back per test,
 * with a Super User already present.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
public abstract class FoundationTestSupport {

    protected static final String SU = "root";
    protected static final String SU_PASSWORD = "RootPassw0rd!";
    protected static final String USER_PASSWORD = "UserPassw0rd!";

    @Autowired
    protected UserService userService;

    @Autowired
    protected UserGroupService groupService;

    @Autowired
    protected PermissionService permissionService;

    @Autowired
    protected AuditService auditService;

    @Autowired
    protected AuthenticationManager authenticationManager;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected EntityManager entityManager;

    @BeforeEach
    void createSuperUser() {
        userService.ensureSuperUser(SU, SU_PASSWORD);
    }

    protected UserSummary createUser(String name, String username) {
        return userService.createUser(SU, name, username, USER_PASSWORD);
    }

    protected Authentication authenticate(String username, String password) {
        return authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
    }

    /** Creates a regular user that belongs to a new group holding the given permission. */
    protected UserSummary createUserWithPermission(String username, String entity, String action) {
        UserSummary user = createUser("Name of " + username, username);
        GroupSummary group = groupService.createGroup(SU, "Group of " + username);
        groupService.grantPermission(SU, group.id(), entity, action);
        groupService.addUser(SU, group.id(), user.id());
        joinAllWorkspaces();
        return user;
    }

    /**
     * Makes every regular user a member of every workspace, so tests that predate workspace membership keep
     * testing their own rule. Membership itself is tested without this helper.
     */
    protected void joinAllWorkspaces() {
        entityManager.flush();
        jdbc.update("""
                insert into workspace_member (workspace_id, user_id)
                select w.id, u.id from workspace w cross join app_user u
                where u.super_user = false
                  and not exists (select 1 from workspace_member m where m.workspace_id = w.id and m.user_id = u.id)
                """);
    }
}
