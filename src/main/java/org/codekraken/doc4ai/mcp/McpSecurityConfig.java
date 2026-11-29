package org.codekraken.doc4ai.mcp;

import java.io.IOException;
import java.util.List;

import org.codekraken.doc4ai.token.McpTokenService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** The MCP endpoint is stateless, CSRF-exempt and authenticated by a bearer token only. */
@Configuration
class McpSecurityConfig {

    private static final String BEARER_PREFIX = "Bearer ";

    @Bean
    @Order(0)
    SecurityFilterChain mcpFilterChain(HttpSecurity http, McpTokenService tokenService) throws Exception {
        http.securityMatcher("/mcp")
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .addFilterBefore(new BearerTokenFilter(tokenService), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .csrf(csrf -> csrf.disable())
                .formLogin(login -> login.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    /** Authenticates the request as the token's owner; a bad token authenticates nobody and is never logged. */
    private static final class BearerTokenFilter extends OncePerRequestFilter {

        private final McpTokenService tokenService;

        BearerTokenFilter(McpTokenService tokenService) {
            this.tokenService = tokenService;
        }

        /** The transport completes responses in an async dispatch, which must be authenticated again. */
        @Override
        protected boolean shouldNotFilterAsyncDispatch() {
            return false;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                FilterChain chain) throws ServletException, IOException {
            String header = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (header != null && header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
                tokenService.validate(header.substring(BEARER_PREFIX.length()).strip()).ifPresent(username ->
                        SecurityContextHolder.getContext().setAuthentication(
                                UsernamePasswordAuthenticationToken.authenticated(username, null, List.of())));
            }
            chain.doFilter(request, response);
        }
    }
}
