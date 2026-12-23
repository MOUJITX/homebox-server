package com.moujitx.homebox.server.security;

import java.security.Principal;
import java.util.Set;

public record ApiKeyPrincipal(
        Long userId,
        String username,
        String roleName,
        Long apiKeyId,
        String apiKeyName,
        Set<String> scopes,
        String authType
) implements Principal {

    @Override
    public String getName() {
        return username;
    }

    public boolean hasScope(String scopeCode) {
        return scopes != null && scopes.contains(scopeCode);
    }
}
