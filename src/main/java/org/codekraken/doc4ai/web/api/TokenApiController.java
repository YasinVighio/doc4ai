package org.codekraken.doc4ai.web.api;

import java.util.List;

import org.codekraken.doc4ai.token.McpTokenService;
import org.codekraken.doc4ai.token.dto.CreatedToken;
import org.codekraken.doc4ai.token.dto.McpTokenDto;
import org.codekraken.doc4ai.web.dto.TokenRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/tokens")
@RequiredArgsConstructor
class TokenApiController {

    private final McpTokenService tokenService;

    /** The only response that ever carries the secret. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CreatedToken create(Authentication user, @RequestBody TokenRequest request) {
        return tokenService.createToken(user.getName(), request.name(), request.expiresInDays());
    }

    @GetMapping
    List<McpTokenDto> list(Authentication user) {
        return tokenService.listTokens(user.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(Authentication user, @PathVariable long id) {
        tokenService.revokeToken(user.getName(), id);
    }
}
