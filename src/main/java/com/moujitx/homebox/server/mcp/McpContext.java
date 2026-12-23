package com.moujitx.homebox.server.mcp;

import com.moujitx.homebox.server.security.ApiKeyPrincipal;

public record McpContext(
        ApiKeyPrincipal principal,
        String clientName
) {
    public boolean hasScope(String scope) {
        return principal != null && principal.hasScope(scope);
    }

    public void requireScope(String scope) {
        if (!hasScope(scope)) {
            throw new McpAccessDeniedException("Missing required MCP scope: " + scope);
        }
    }
}
