package org.codekraken.doc4ai.user;

import java.util.List;
import java.util.Locale;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.changerequest.ChangeRequestService;
import org.codekraken.doc4ai.document.DocumentCleanupService;
import org.codekraken.doc4ai.privategroup.PrivateGroupService;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.UserSessionService;
import org.codekraken.doc4ai.token.McpTokenService;
import org.codekraken.doc4ai.user.domain.AppUser;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.codekraken.doc4ai.user.exception.DuplicateUsernameException;
import org.codekraken.doc4ai.user.exception.SuperUserProtectedException;
import org.codekraken.doc4ai.user.exception.UserNotFoundException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final String ENTITY = "USER";
    private static final String TARGET_TYPE = "USER";

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final PermissionService permissionService;
    private final AuditService auditService;
    private final UserSessionService sessionService;
    private final PrivateGroupService privateGroupService;
    private final DocumentCleanupService documentCleanup;
    private final ChangeRequestService changeRequestService;
    private final McpTokenService tokenService;

    @Transactional
    public UserSummary createUser(String actor, String name, String username, String rawPassword) {
        requirePermission(actor, "CREATE");
        AppUser user = insert(name, username, rawPassword, false);
        auditService.record(actor, "USER_CREATED", TARGET_TYPE, String.valueOf(user.getId()), null);
        return toSummary(user);
    }

    @Transactional
    public void deactivateUser(String actor, long userId) {
        requirePermission(actor, "DEACTIVATE");
        AppUser user = load(userId);
        rejectSuperUser(user, "The Super User cannot be deactivated");
        user.setActive(false);
        tokenService.deleteAllTokensOf(userId);
        sessionService.expireSessions(user.getUsername());
        auditService.record(actor, "USER_DEACTIVATED", TARGET_TYPE, String.valueOf(userId), null);
    }

    @Transactional
    public void reactivateUser(String actor, long userId) {
        requirePermission(actor, "REACTIVATE");
        load(userId).setActive(true);
        auditService.record(actor, "USER_REACTIVATED", TARGET_TYPE, String.valueOf(userId), null);
    }

    @Transactional
    public void deleteUser(String actor, long userId) {
        requirePermission(actor, "DELETE");
        AppUser user = load(userId);
        rejectSuperUser(user, "The Super User cannot be deleted");
        tokenService.deleteAllTokensOf(userId);
        privateGroupService.deleteAllOwnedBy(userId);
        documentCleanup.removePersonalContentOf(userId);
        changeRequestService.unassignUser(userId);
        repository.delete(user);
        repository.flush();
        sessionService.expireSessions(user.getUsername());
        auditService.record(actor, "USER_DELETED", TARGET_TYPE, String.valueOf(userId), null);
    }

    @Transactional
    public void updatePassword(String actor, long userId, String newRawPassword) {
        resetPassword(actor, userId, newRawPassword);
    }

    /** Replaces the password; the audit entry never contains it. */
    @Transactional
    public void resetPassword(String actor, long userId, String newRawPassword) {
        requirePermission(actor, "RESET_PASSWORD");
        AppUser user = load(userId);
        user.setPasswordHash(passwordEncoder.encode(newRawPassword));
        repository.flush();
        auditService.record(actor, "USER_PASSWORD_RESET", TARGET_TYPE, String.valueOf(userId), null);
    }

    @Transactional(readOnly = true)
    public List<UserSummary> listUsers(String actor) {
        requirePermission(actor, "VIEW");
        return repository.findAll(Sort.by("id")).stream().map(UserService::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public List<UserSummary> searchUsers(String text) {
        String term = text == null ? "" : text.strip();
        return repository.findTop10ByNameContainingIgnoreCaseOrUsernameContainingIgnoreCaseOrderByUsernameAsc(
                term, term).stream().map(UserService::toSummary).toList();
    }

    /** Autocomplete: at most 10 active users whose name or username contains the text. */
    @Transactional(readOnly = true)
    public List<UserSummary> searchUsers(String actor, String text) {
        repository.findByUsernameKey(keyOf(actor)).filter(AppUser::isActive)
                .orElseThrow(() -> new AccessDeniedException("Unknown or inactive user"));
        String term = text == null ? "" : text.strip();
        return repository.searchActive(term, PageRequest.of(0, 10)).stream().map(UserService::toSummary).toList();
    }

    /** Creates the Super User, or replaces the password of the existing one. Used by bootstrap only. */
    @Transactional
    public void ensureSuperUser(String username, String rawPassword) {
        AppUser existing = repository.findByUsernameKey(keyOf(username)).orElse(null);
        if (existing == null) {
            AppUser created = insert(username, username, rawPassword, true);
            auditService.record("system", "USER_CREATED", TARGET_TYPE, String.valueOf(created.getId()),
                    "Super User bootstrap");
            return;
        }
        existing.setPasswordHash(passwordEncoder.encode(rawPassword));
        existing.setActive(true);
        existing.setSuperUser(true);
        repository.flush();
        auditService.record("system", "USER_PASSWORD_RESET", TARGET_TYPE, String.valueOf(existing.getId()),
                "Super User bootstrap");
    }

    @Transactional(readOnly = true)
    public boolean superUserExists() {
        return repository.findFirstBySuperUserTrue().isPresent();
    }

    /** Replaces username and password of the existing Super User. Used by bootstrap only. */
    @Transactional
    public void resetSuperUser(String newUsername, String newPassword) {
        AppUser superUser = repository.findFirstBySuperUserTrue()
                .orElseThrow(() -> new IllegalStateException("No Super User exists"));
        String key = keyOf(newUsername);
        if (!key.equals(superUser.getUsernameKey()) && repository.existsByUsernameKey(key)) {
            throw new DuplicateUsernameException(newUsername);
        }
        superUser.changeUsername(newUsername.strip(), key);
        superUser.setName(newUsername.strip());
        superUser.setPasswordHash(passwordEncoder.encode(newPassword));
        superUser.setActive(true);
        repository.flush();
        auditService.record("system", "USER_PASSWORD_RESET", TARGET_TYPE, String.valueOf(superUser.getId()),
                "Super User bootstrap reset");
    }

    private AppUser insert(String name, String username, String rawPassword, boolean superUser) {
        String key = keyOf(username);
        if (repository.existsByUsernameKey(key)) {
            throw new DuplicateUsernameException(username);
        }
        return repository.save(new AppUser(name, username.strip(), key, passwordEncoder.encode(rawPassword),
                superUser));
    }

    private void requirePermission(String actor, String action) {
        if (!permissionService.isAllowed(actor, ENTITY, action)) {
            throw new AccessDeniedException("Missing permission " + ENTITY + ":" + action);
        }
    }

    private AppUser load(long userId) {
        return repository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
    }

    private static void rejectSuperUser(AppUser user, String message) {
        if (user.isSuperUser()) {
            throw new SuperUserProtectedException(message);
        }
    }

    private static String keyOf(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }

    private static UserSummary toSummary(AppUser user) {
        return new UserSummary(user.getId(), user.getName(), user.getUsername(), user.isActive(),
                user.isSuperUser());
    }
}
