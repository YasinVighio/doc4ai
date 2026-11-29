package org.codekraken.doc4ai.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.token.McpTokenService;
import org.codekraken.doc4ai.token.dto.CreatedToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@ExtendWith(OutputCaptureExtension.class)
class McpEndpointSecurityTests extends Phase3TestSupport {

    private static final String ENDPOINT = "/mcp";
    private static final String CREATE_WORKSPACE_CALL = """
            {"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"create_workspace",
            "arguments":{"name":"Injected","description":"d","publishingMode":"DIRECT"}}}""";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private McpTokenService tokenService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        userWithoutGrants("alice");
    }

    private MockHttpServletRequestBuilder mcpCall(String authorization) {
        MockHttpServletRequestBuilder request = post(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(CREATE_WORKSPACE_CALL);
        return authorization == null ? request : request.header("Authorization", authorization);
    }

    private int workspaceCount() {
        return jdbc.queryForObject("select count(*) from workspace", Integer.class);
    }

    @Test
    @DisplayName("P4-1: a request without a token is rejected with 401 and no tool runs")
    void shouldReturn401_whenTokenMissing() throws Exception {
        int before = workspaceCount();

        int status = mvc.perform(mcpCall(null)).andReturn().getResponse().getStatus();

        assertThat(status).isEqualTo(401);
        assertThat(workspaceCount()).isEqualTo(before);
    }

    @Test
    @DisplayName("P4-1: a request with an unknown token is rejected with 401 and no tool runs")
    void shouldReturn401_whenTokenInvalid() throws Exception {
        int before = workspaceCount();

        int status = mvc.perform(mcpCall("Bearer not-a-real-token")).andReturn().getResponse().getStatus();

        assertThat(status).isEqualTo(401);
        assertThat(workspaceCount()).isEqualTo(before);
    }

    @Test
    @DisplayName("P4-1: a request with an expired token is rejected with 401 and no tool runs")
    void shouldReturn401_whenTokenExpired() throws Exception {
        CreatedToken token = tokenService.createToken("alice", "short", 1);
        clock.advance(Duration.ofDays(2));
        int before = workspaceCount();

        int status = mvc.perform(mcpCall("Bearer " + token.secret())).andReturn().getResponse().getStatus();

        assertThat(status).isEqualTo(401);
        assertThat(workspaceCount()).isEqualTo(before);
    }

    @Test
    @DisplayName("P4-1: a request with a revoked token is rejected with 401")
    void shouldReturn401_whenTokenRevoked() throws Exception {
        CreatedToken token = tokenService.createToken("alice", "gone", null);
        tokenService.revokeToken("alice", token.id());

        int status = mvc.perform(mcpCall("Bearer " + token.secret())).andReturn().getResponse().getStatus();

        assertThat(status).isEqualTo(401);
    }

    @Test
    @DisplayName("P4-1: a valid token passes authentication (neither 401 nor 403) without a CSRF token")
    void shouldAuthenticate_whenTokenValid() throws Exception {
        CreatedToken token = tokenService.createToken("alice", "agent", null);

        int status = mvc.perform(mcpCall("Bearer " + token.secret())).andReturn().getResponse().getStatus();

        assertThat(status).isNotIn(401, 403);
    }

    @Test
    @DisplayName("P4-3: a tool call over HTTP runs as the token's user, so a user without permission creates nothing")
    void shouldRunToolAsTokenUser_whenCalledOverHttp() throws Exception {
        CreatedToken token = tokenService.createToken("alice", "agent", null);
        int before = workspaceCount();

        mvc.perform(mcpCall("Bearer " + token.secret()));

        assertThat(workspaceCount()).isEqualTo(before);
    }

    @Test
    @DisplayName("P4-6: a rejected token never appears in the response or the logs")
    void shouldNotLeakToken_whenTokenRejected(CapturedOutput output) throws Exception {
        String leaked = "leaky-secret-token-value-123";

        MvcResult result = mvc.perform(mcpCall("Bearer " + leaked)).andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain(leaked);
        assertThat(result.getResponse().getHeaderNames()).noneMatch(
                name -> result.getResponse().getHeader(name).contains(leaked));
        assertThat(output.getAll()).doesNotContain(leaked);
    }

    @Test
    @DisplayName("P4-6: a valid token never appears in the response body or the logs, including failing calls")
    void shouldNotLeakToken_whenValidTokenUsedForFailingCall(CapturedOutput output) throws Exception {
        CreatedToken token = tokenService.createToken("alice", "agent", null);

        MvcResult result = mvc.perform(mcpCall("Bearer " + token.secret())).andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain(token.secret());
        assertThat(output.getAll()).doesNotContain(token.secret());
    }
}
