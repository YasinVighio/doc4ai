package org.codekraken.doc4ai.privategroup;

import java.util.List;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.document.DocumentCleanupService;
import org.codekraken.doc4ai.privategroup.domain.PrivateGroup;
import org.codekraken.doc4ai.privategroup.dto.PrivateGroupDto;
import org.codekraken.doc4ai.privategroup.exception.PrivateGroupNotFoundException;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Private groups belong to one user and are invisible to everybody else. */
@Service
@RequiredArgsConstructor
public class PrivateGroupService {

    private static final String TARGET_TYPE = "PRIVATE_GROUP";

    private final PrivateGroupRepository repository;
    private final DocumentCleanupService documentCleanup;
    private final UserAccountService userAccounts;
    private final AuditService auditService;

    @Transactional
    public PrivateGroupDto createPrivateGroup(String actor, String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Private group name is required");
        }
        PrivateGroup group = repository.save(new PrivateGroup(account(actor).id(), name.strip()));
        auditService.record(actor, "PRIVATE_GROUP_CREATED", TARGET_TYPE, String.valueOf(group.getId()), null);
        return toDto(group);
    }

    @Transactional
    public PrivateGroupDto renamePrivateGroup(String actor, long id, String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Private group name is required");
        }
        PrivateGroup group = loadOwned(actor, id);
        group.setName(name.strip());
        return toDto(group);
    }

    /** Deletes the group together with the private documents inside it. */
    @Transactional
    public void deletePrivateGroup(String actor, long id) {
        PrivateGroup group = loadOwned(actor, id);
        documentCleanup.deleteInPrivateGroup(id);
        repository.delete(group);
        auditService.record(actor, "PRIVATE_GROUP_DELETED", TARGET_TYPE, String.valueOf(id), null);
    }

    @Transactional(readOnly = true)
    public List<PrivateGroupDto> listPrivateGroups(String actor) {
        return repository.findByOwnerIdOrderByIdAsc(account(actor).id()).stream()
                .map(PrivateGroupService::toDto).toList();
    }

    /** Fails with {@link PrivateGroupNotFoundException} unless the group exists and belongs to the actor. */
    @Transactional(readOnly = true)
    public void requireOwned(String actor, long id) {
        loadOwned(actor, id);
    }

    @Transactional(readOnly = true)
    public PrivateGroupDto getPrivateGroup(String actor, long id) {
        return toDto(loadOwned(actor, id));
    }

    /** Removes all private groups of a user, with their documents. Used when a user is deleted. */
    @Transactional
    public void deleteAllOwnedBy(long userId) {
        for (PrivateGroup group : repository.findByOwnerIdOrderByIdAsc(userId)) {
            documentCleanup.deleteInPrivateGroup(group.getId());
            repository.delete(group);
        }
        repository.flush();
    }

    private PrivateGroup loadOwned(String actor, long id) {
        long ownerId = account(actor).id();
        return repository.findById(id).filter(group -> group.getOwnerId() == ownerId)
                .orElseThrow(() -> new PrivateGroupNotFoundException(id));
    }

    private UserAccount account(String actor) {
        return userAccounts.findByUsername(actor).filter(UserAccount::active)
                .orElseThrow(() -> new AccessDeniedException("Unknown or inactive user"));
    }

    private static PrivateGroupDto toDto(PrivateGroup group) {
        return new PrivateGroupDto(group.getId(), group.getName());
    }
}
