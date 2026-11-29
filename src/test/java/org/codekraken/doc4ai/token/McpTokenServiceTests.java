package org.codekraken.doc4ai.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.token.dto.CreatedToken;
import org.codekraken.doc4ai.token.dto.McpTokenDto;
import org.codekraken.doc4ai.token.exception.McpTokenNotFoundException;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class McpTokenServiceTests extends Phase3TestSupport {

    @Autowired
    private McpTokenService tokenService;

    private UserSummary alice;

    @BeforeEach
    void setUp() {
        alice = userWithoutGrants("alice");
        userWithoutGrants("bob");
    }

    @Test
    @DisplayName("P3-1: a generated token returns its raw secret once and carries the given name")
    void shouldReturnSecretAndName_whenTokenCreated() {
        CreatedToken created = tokenService.createToken("alice", "CI agent", null);

        assertThat(created.name()).isEqualTo("CI agent");
        assertThat(created.secret()).isNotBlank();
        assertThat(tokenService.validate(created.secret())).contains("alice");
    }

    @Test
    @DisplayName("P3-1: two tokens never share a secret")
    void shouldGenerateDifferentSecrets_whenTwoTokensCreated() {
        CreatedToken first = tokenService.createToken("alice", "first", null);
        CreatedToken second = tokenService.createToken("alice", "second", null);

        assertThat(first.secret()).isNotEqualTo(second.secret());
    }

    @Test
    @DisplayName("P3-1: only a hash of the secret is stored")
    void shouldStoreOnlyHash_whenTokenCreated() {
        CreatedToken created = tokenService.createToken("alice", "CI agent", null);

        List<Map<String, Object>> rows = jdbc.queryForList("select * from mcp_token");

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).values()).extracting(String::valueOf)
                .noneMatch(value -> value.contains(created.secret()));
    }

    @Test
    @DisplayName("P3-2: a token without expiry days has no expiry and stays valid")
    void shouldStayValid_whenTokenHasNoExpiry() {
        CreatedToken created = tokenService.createToken("alice", "forever", null);

        clock.advance(Duration.ofDays(3650));

        assertThat(created.expiresAt()).isNull();
        assertThat(tokenService.validate(created.secret())).contains("alice");
    }

    @Test
    @DisplayName("P3-2: a token with N days expires at now plus N days")
    void shouldExpireAfterGivenDays_whenTokenCreatedWithExpiry() {
        CreatedToken created = tokenService.createToken("alice", "week", 7);

        assertThat(created.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
    }

    @Test
    @DisplayName("P3-2: a token is valid one second before expiry")
    void shouldBeValid_whenOneSecondBeforeExpiry() {
        CreatedToken created = tokenService.createToken("alice", "week", 7);

        clock.setInstant(NOW.plus(Duration.ofDays(7)).minusSeconds(1));

        assertThat(tokenService.validate(created.secret())).contains("alice");
    }

    @Test
    @DisplayName("P3-2: a token is invalid exactly at expiry")
    void shouldBeInvalid_whenExactlyAtExpiry() {
        CreatedToken created = tokenService.createToken("alice", "week", 7);

        clock.setInstant(NOW.plus(Duration.ofDays(7)));

        assertThat(tokenService.validate(created.secret())).isEmpty();
    }

    @Test
    @DisplayName("P3-3: validating a token returns the owning username")
    void shouldReturnOwner_whenTokenIsValid() {
        CreatedToken created = tokenService.createToken("bob", "bob token", 1);

        assertThat(tokenService.validate(created.secret())).contains("bob");
    }

    @Test
    @DisplayName("P3-3: an unknown secret is rejected")
    void shouldRejectToken_whenSecretIsUnknown() {
        tokenService.createToken("alice", "CI agent", null);

        assertThat(tokenService.validate("not-a-real-secret")).isEmpty();
    }

    @Test
    @DisplayName("P3-3: an expired token is rejected")
    void shouldRejectToken_whenExpired() {
        CreatedToken created = tokenService.createToken("alice", "day", 1);

        clock.advance(Duration.ofDays(2));

        assertThat(tokenService.validate(created.secret())).isEmpty();
    }

    @Test
    @DisplayName("P3-3: a revoked token is rejected")
    void shouldRejectToken_whenRevoked() {
        CreatedToken created = tokenService.createToken("alice", "CI agent", null);

        tokenService.revokeToken("alice", created.id());

        assertThat(tokenService.validate(created.secret())).isEmpty();
    }

    @Test
    @DisplayName("P3-4: a user lists own tokens with name and expiry")
    void shouldListOwnTokens_whenUserHasTokens() {
        tokenService.createToken("alice", "no expiry", null);
        tokenService.createToken("alice", "week", 7);

        List<McpTokenDto> tokens = tokenService.listTokens("alice");

        assertThat(tokens).extracting(McpTokenDto::name).containsExactlyInAnyOrder("no expiry", "week");
        assertThat(tokens).extracting(McpTokenDto::expiresAt)
                .containsExactlyInAnyOrder(null, NOW.plus(Duration.ofDays(7)));
        assertThat(tokens).extracting(McpTokenDto::createdAt).containsOnly(NOW);
    }

    @Test
    @DisplayName("P3-4: the token list never exposes the secret")
    void shouldNotExposeSecret_whenTokensListed() {
        CreatedToken created = tokenService.createToken("alice", "CI agent", null);

        List<McpTokenDto> tokens = tokenService.listTokens("alice");

        assertThat(tokens).hasSize(1);
        assertThat(tokens.get(0).toString()).doesNotContain(created.secret());
    }

    @Test
    @DisplayName("P3-4: a user does not see another user's tokens")
    void shouldNotListTokens_whenTheyBelongToAnotherUser() {
        tokenService.createToken("alice", "alice token", null);

        assertThat(tokenService.listTokens("bob")).isEmpty();
    }

    @Test
    @DisplayName("P3-4: a user cannot revoke another user's token")
    void shouldRefuseRevoke_whenTokenBelongsToAnotherUser() {
        CreatedToken created = tokenService.createToken("alice", "alice token", null);

        assertThatThrownBy(() -> tokenService.revokeToken("bob", created.id()))
                .isInstanceOf(McpTokenNotFoundException.class);
        assertThat(tokenService.validate(created.secret())).contains("alice");
    }

    @Test
    @DisplayName("P3-4: revoking a missing token is reported as not found")
    void shouldRefuseRevoke_whenTokenDoesNotExist() {
        assertThatThrownBy(() -> tokenService.revokeToken("alice", 987654L))
                .isInstanceOf(McpTokenNotFoundException.class);
    }

    @Test
    @DisplayName("P3-5: revoking deletes the token from the list")
    void shouldRemoveToken_whenRevoked() {
        CreatedToken revoked = tokenService.createToken("alice", "old", null);
        tokenService.createToken("alice", "current", null);

        tokenService.revokeToken("alice", revoked.id());

        assertThat(tokenService.listTokens("alice")).extracting(McpTokenDto::name).containsExactly("current");
    }

    @Test
    @DisplayName("P3-6: deactivating a user deletes all their tokens")
    void shouldDeleteTokens_whenUserDeactivated() {
        CreatedToken first = tokenService.createToken("alice", "first", null);
        CreatedToken second = tokenService.createToken("alice", "second", 5);
        CreatedToken other = tokenService.createToken("bob", "bob token", null);

        userService.deactivateUser(SU, alice.id());

        assertThat(tokenService.validate(first.secret())).isEmpty();
        assertThat(tokenService.validate(second.secret())).isEmpty();
        assertThat(tokenService.listTokens("alice")).isEmpty();
        assertThat(tokenService.validate(other.secret())).contains("bob");
    }

    @Test
    @DisplayName("P3-6: deleting a user deletes all their tokens")
    void shouldDeleteTokens_whenUserDeleted() {
        CreatedToken first = tokenService.createToken("alice", "first", null);
        CreatedToken other = tokenService.createToken("bob", "bob token", null);

        userService.deleteUser(SU, alice.id());

        assertThat(tokenService.validate(first.secret())).isEmpty();
        assertThat(tokenService.validate(other.secret())).contains("bob");
    }

    @Test
    @DisplayName("P3-7: creating and revoking a token are audited without the secret")
    void shouldAuditCreateAndRevoke_withoutSecret() {
        CreatedToken created = tokenService.createToken("alice", "CI agent", null);
        tokenService.revokeToken("alice", created.id());

        List<AuditRecord> records = auditService.findAll(SU);

        assertThat(records).filteredOn(record -> "MCP_TOKEN_CREATE".equals(record.action())).hasSize(1)
                .allMatch(record -> "alice".equals(record.actor()));
        assertThat(records).filteredOn(record -> "MCP_TOKEN_REVOKE".equals(record.action())).hasSize(1)
                .allMatch(record -> "alice".equals(record.actor()));
        assertThat(records).extracting(AuditRecord::details).filteredOn(Objects::nonNull)
                .noneMatch(details -> details.contains(created.secret()));
    }
}
