package com.moujitx.homebox.server.mcp;

import tools.jackson.databind.JsonNode;

@FunctionalInterface
public interface McpToolHandler {
    McpToolResult execute(McpContext context, JsonNode arguments) throws Exception;
}
