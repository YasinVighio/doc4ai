package org.codekraken.doc4ai.token.exception;

public class McpTokenNotFoundException extends RuntimeException {

    public McpTokenNotFoundException(long tokenId) {
        super("MCP token " + tokenId + " not found");
    }
}
