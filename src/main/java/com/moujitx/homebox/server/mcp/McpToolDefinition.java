package com.moujitx.homebox.server.mcp;

import java.util.Map;
import java.util.Set;

public record McpToolDefinition(
        String name,
        String description,
        String module,
        String action,
        Set<String> requiredScopes,
        Map<String, Object> inputSchema,
        McpToolHandler handler
) {
}
