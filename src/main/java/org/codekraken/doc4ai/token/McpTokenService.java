package org.codekraken.doc4ai.token;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.token.domain.McpToken;
import org.codekraken.doc4ai.token.dto.CreatedToken;
import org.codekraken.doc4ai.token.dto.McpTokenDto;
import org.codekraken.doc4ai.token.exception.McpTokenNotFoundException;
import org.codekraken.doc4ai.token.util.TokenSecrets;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class McpTokenService {

    private static final String TARGET_TYPE = "MCP_TOKEN";

    private final McpTokenRepository repository;
    private final UserAccountService userAccounts;
    private final AuditService auditService;
    private final Clock clock;

    @Transactional
    public CreatedToken createToken(String actor, String name, Integer expiresInDays) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Token name is required");
        }
        if (expiresInDays != null && expiresInDays < 1) {
            throw new IllegalArgumentException("Expiry must be at least one day");
        }
        UserAccount user = activeUser(actor);
        Instant now = clock.instant();
        Instant expiresAt = expiresInDays == null ? null : now.plus(Duration.ofDays(expiresInDays));
        String secret = TokenSecrets.generate();
        McpToken token = repository.save(
                new McpToken(user.id(), name.strip(), TokenSecrets.hash(secret), expiresAt, now));
        auditService.record(actor, "MCP_TOKEN_CREATE", TARGET_TYPE, String.valueOf(token.getId()), null);
        return new CreatedToken(token.getId(), token.getName(), secret, expiresAt);
    }

    @Transactional(readOnly = true)
    public List<McpTokenDto> listTokens(String actor) {
        return userAccounts.findByUsername(actor).stream()
                .flatMap(user -> repository.findByUserIdOrderByIdAsc(user.id()).stream())
                .map(token -> new McpTokenDto(token.getId(), token.getName(), token.getExpiresAt(),
                        token.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void revokeToken(String actor, long tokenId) {
        UserAccount user = activeUser(actor);
        McpToken token = repository.findByIdAndUserId(tokenId, user.id())
                .orElseThrow(() -> new McpTokenNotFoundException(tokenId));
        repository.delete(token);
        auditService.record(actor, "MCP_TOKEN_REVOKE", TARGET_TYPE, String.valueOf(tokenId), null);
    }

    /** Returns the owner's username when the secret is known, not expired and the owner is active. */
    @Transactional(readOnly = true)
    public Optional<String> validate(String secret) {
        if (secret == null || secret.isBlank()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        return repository.findByTokenHash(TokenSecrets.hash(secret))
                .filter(token -> token.getExpiresAt() == null || now.isBefore(token.getExpiresAt()))
                .flatMap(token -> userAccounts.findById(token.getUserId()))
                .filter(UserAccount::active)
                .map(UserAccount::username);
    }

    @Transactional
    public void deleteAllTokensOf(long userId) {
        repository.deleteByUserId(userId);
    }

    private UserAccount activeUser(String username) {
        return userAccounts.findByUsername(username).filter(UserAccount::active)
                .orElseThrow(() -> new AccessDeniedException("Unknown or inactive user"));
    }
}
