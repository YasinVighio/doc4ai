package org.codekraken.doc4ai.mcp;

import java.util.List;
import java.util.Map;

import org.codekraken.doc4ai.mcp.exception.McpToolException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Exposes every {@link McpToolService} tool to the Spring AI MCP server. A tool failure is thrown as a
 * {@link McpToolException}, which the server turns into an MCP error result carrying the same message.
 */
@Configuration
class McpToolConfig {

    @Bean
    ToolCallbackProvider mcpToolCallbackProvider(McpToolService tools, JsonMapper jsonMapper) {
        ToolCallback[] callbacks = tools.describe().stream()
                .map(description -> (ToolCallback) new ServiceToolCallback(tools, jsonMapper, definition(
                        description, jsonMapper)))
                .toArray(ToolCallback[]::new);
        return ToolCallbackProvider.from(callbacks);
    }

    private static ToolDefinition definition(Map<String, Object> description, JsonMapper jsonMapper) {
        return DefaultToolDefinition.builder()
                .name((String) description.get("name"))
                .description((String) description.get("description"))
                .inputSchema(jsonMapper.writeValueAsString(description.get("inputSchema")))
                .build();
    }

    /** Runs one tool as the user the bearer-token filter authenticated for the current request. */
    private record ServiceToolCallback(McpToolService tools, JsonMapper jsonMapper, ToolDefinition definition)
            implements ToolCallback {

        @Override
        public ToolDefinition getToolDefinition() {
            return definition;
        }

        @Override
        public String call(String toolInput) {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()) {
                throw new McpToolException("Access denied");
            }
            try {
                Map<String, Object> arguments = toolInput == null || toolInput.isBlank() ? Map.of()
                        : jsonMapper.readValue(toolInput, new TypeReference<Map<String, Object>>() { });
                return jsonMapper.writeValueAsString(tools.call(authentication.getName(), definition.name(),
                        arguments == null ? Map.of() : arguments));
            } catch (JacksonException e) {
                throw new McpToolException("Invalid tool arguments");
            }
        }
    }
}
