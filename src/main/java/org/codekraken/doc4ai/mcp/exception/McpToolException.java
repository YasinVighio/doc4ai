package org.codekraken.doc4ai.mcp.exception;

/** A tool call failed; the message is safe to show to the calling agent. */
public class McpToolException extends RuntimeException {

    public McpToolException(String message) {
        super(message);
    }
}
