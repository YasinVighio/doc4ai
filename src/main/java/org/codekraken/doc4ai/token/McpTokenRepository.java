package org.codekraken.doc4ai.token;

import java.util.List;
import java.util.Optional;

import org.codekraken.doc4ai.token.domain.McpToken;
import org.springframework.data.jpa.repository.JpaRepository;

interface McpTokenRepository extends JpaRepository<McpToken, Long> {

    List<McpToken> findByUserIdOrderByIdAsc(long userId);

    Optional<McpToken> findByIdAndUserId(long id, long userId);

    Optional<McpToken> findByTokenHash(String tokenHash);

    void deleteByUserId(long userId);
}
