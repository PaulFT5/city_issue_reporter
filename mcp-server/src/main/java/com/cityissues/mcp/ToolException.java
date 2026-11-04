package com.cityissues.mcp;

/** Unchecked on purpose: the MCP server turns it into an error result that the model can read and act on. */
class ToolException extends RuntimeException {
    ToolException(String message) {
        super(message);
    }
}
