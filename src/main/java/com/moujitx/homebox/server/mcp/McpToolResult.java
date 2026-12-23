package com.moujitx.homebox.server.mcp;

public record McpToolResult(
        Object payload,
        String targetId,
        Object beforeSnapshot,
        Object afterSnapshot
) {
    public static McpToolResult of(Object payload) {
        return new McpToolResult(payload, null, null, null);
    }

    public static McpToolResult of(Object payload, String targetId, Object beforeSnapshot, Object afterSnapshot) {
        return new McpToolResult(payload, targetId, beforeSnapshot, afterSnapshot);
    }
}
