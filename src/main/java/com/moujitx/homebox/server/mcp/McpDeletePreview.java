package com.moujitx.homebox.server.mcp;

import java.util.List;
import java.util.Map;

public record McpDeletePreview(
        String title,
        Map<String, Object> details,
        List<String> warnings,
        boolean blocked,
        String blockReason
) {
    public static McpDeletePreview allowed(String title, Map<String, Object> details, List<String> warnings) {
        return new McpDeletePreview(title, details, warnings != null ? warnings : List.of(), false, null);
    }

    public static McpDeletePreview blocked(String title, Map<String, Object> details, String blockReason) {
        return new McpDeletePreview(title, details, List.of(), true, blockReason);
    }
}
