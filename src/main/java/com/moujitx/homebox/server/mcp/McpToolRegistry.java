package com.moujitx.homebox.server.mcp;

import com.moujitx.homebox.server.security.ApiKeyPrincipal;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class McpToolRegistry {

    private final Map<String, McpToolDefinition> toolsByName;

    public McpToolRegistry(List<McpToolProvider> providers) {
        Map<String, McpToolDefinition> map = new LinkedHashMap<>();
        for (McpToolProvider provider : providers) {
            for (McpToolDefinition tool : provider.getTools()) {
                if (map.containsKey(tool.name())) {
                    throw new IllegalStateException("Duplicate MCP tool name registered: " + tool.name());
                }
                map.put(tool.name(), tool);
            }
        }
        this.toolsByName = Collections.unmodifiableMap(map);
    }

    public Collection<McpToolDefinition> getAllTools() {
        return toolsByName.values();
    }

    public List<McpToolDefinition> getToolsFor(ApiKeyPrincipal principal) {
        if (principal == null) return List.of();
        return toolsByName.values().stream()
                .filter(tool -> hasAllScopes(principal, tool.requiredScopes()))
                .toList();
    }

    public Optional<McpToolDefinition> findByName(String name) {
        return Optional.ofNullable(toolsByName.get(name));
    }

    public boolean hasAllScopes(ApiKeyPrincipal principal, Set<String> requiredScopes) {
        if (requiredScopes == null || requiredScopes.isEmpty()) {
            return true;
        }
        for (String scope : requiredScopes) {
            if (!principal.hasScope(scope)) {
                return false;
            }
        }
        return true;
    }
}
