package com.moujitx.homebox.server.security;

import com.moujitx.homebox.server.service.ApiKeyService;
import com.moujitx.homebox.server.service.McpOAuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private final ApiKeyService apiKeyService;
    private final McpOAuthService oauthService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        // API keys and MCP OAuth tokens are strictly restricted to the MCP endpoint so external AI cannot
        // bypass MCP scope checks, two-phase deletion, or audit logging via raw /api/** calls.
        return path == null || !(path.equals("/mcp") || path.startsWith("/mcp/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                String token = header.substring(7).trim();
                Optional<ApiKeyPrincipal> principalOpt = Optional.empty();
                if (token.startsWith(ApiKeyService.KEY_PREFIX)) {
                    String clientIp = extractClientIp(request);
                    principalOpt = apiKeyService.authenticate(token, clientIp);
                } else if (token.startsWith(McpOAuthService.ACCESS_TOKEN_PREFIX)) {
                    principalOpt = oauthService.authenticateAccessToken(token);
                }
                if (principalOpt.isPresent()) {
                    ApiKeyPrincipal principal = principalOpt.get();
                    List<GrantedAuthority> authorities = new ArrayList<>();
                    authorities.add(new SimpleGrantedAuthority("AUTH_" + principal.authType()));
                    for (String scope : principal.scopes()) {
                        authorities.add(new SimpleGrantedAuthority("SCOPE_" + scope));
                    }
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(principal, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
