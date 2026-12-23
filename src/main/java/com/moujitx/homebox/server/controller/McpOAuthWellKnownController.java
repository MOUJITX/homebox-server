package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.enums.McpScope;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/.well-known")
public class McpOAuthWellKnownController {

    @GetMapping("/oauth-protected-resource")
    public ResponseEntity<Map<String, Object>> protectedResourceMetadata(HttpServletRequest request) {
        String baseUrl = resolveBaseUrl(request);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("resource", baseUrl + "/mcp");
        body.put("authorization_servers", List.of(baseUrl));
        body.put("bearer_methods_supported", List.of("header"));
        body.put("scopes_supported", List.copyOf(McpScope.allCodes()));
        return ResponseEntity.ok(body);
    }

    @GetMapping("/oauth-authorization-server")
    public ResponseEntity<Map<String, Object>> authorizationServerMetadata(HttpServletRequest request) {
        String baseUrl = resolveBaseUrl(request);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("issuer", baseUrl);
        body.put("authorization_endpoint", baseUrl + "/oauth/authorize");
        body.put("token_endpoint", baseUrl + "/oauth/token");
        body.put("registration_endpoint", baseUrl + "/oauth/register");
        body.put("revocation_endpoint", baseUrl + "/oauth/revoke");
        body.put("response_types_supported", List.of("code"));
        body.put("grant_types_supported", List.of("authorization_code", "refresh_token"));
        body.put("code_challenge_methods_supported", List.of("S256"));
        body.put("token_endpoint_auth_methods_supported", List.of("none"));
        body.put("scopes_supported", List.copyOf(McpScope.allCodes()));
        return ResponseEntity.ok(body);
    }

    public static String resolveBaseUrl(HttpServletRequest request) {
        String proto = request.getHeader("X-Forwarded-Proto");
        if (proto == null || proto.isBlank()) {
            proto = request.getScheme();
        }
        String host = request.getHeader("X-Forwarded-Host");
        if (host == null || host.isBlank()) {
            host = request.getHeader("Host");
        }
        if (host == null || host.isBlank()) {
            int port = request.getServerPort();
            boolean defaultPort = ("http".equalsIgnoreCase(proto) && port == 80)
                    || ("https".equalsIgnoreCase(proto) && port == 443);
            host = request.getServerName() + (defaultPort ? "" : ":" + port);
        }
        return proto + "://" + host;
    }
}
