package com.moujitx.homebox.server.mcp;

import com.moujitx.homebox.server.security.ApiKeyPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class McpController {

    private static final String SESSION_HEADER = "Mcp-Session-Id";

    private final McpProtocolService protocolService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> handlePost(
            @RequestBody JsonNode payload,
            @RequestHeader(value = SESSION_HEADER, required = false) String sessionId,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
            Authentication authentication,
            HttpServletRequest request
    ) {
        ApiKeyPrincipal principal = extractPrincipal(authentication);
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Valid API Key or OAuth Bearer token required for MCP endpoint"));
        }

        String resolvedSessionId = (sessionId != null && !sessionId.isBlank())
                ? sessionId
                : UUID.randomUUID().toString();

        Map<String, Object> responseBody = protocolService.handleRequest(payload, principal, userAgent);
        if (responseBody == null) {
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .header(SESSION_HEADER, resolvedSessionId)
                    .build();
        }

        return ResponseEntity.ok()
                .header(SESSION_HEADER, resolvedSessionId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(responseBody);
    }

    @GetMapping
    public ResponseEntity<Void> handleGet(Authentication authentication) {
        if (extractPrincipal(authentication) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        // Stateless Streamable HTTP server without server-initiated SSE push stream
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }

    @DeleteMapping
    public ResponseEntity<Void> handleDelete(Authentication authentication) {
        if (extractPrincipal(authentication) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.noContent().build();
    }

    private ApiKeyPrincipal extractPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof ApiKeyPrincipal principal) {
            return principal;
        }
        return null;
    }
}
