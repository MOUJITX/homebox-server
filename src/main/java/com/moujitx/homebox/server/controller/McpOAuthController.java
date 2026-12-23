package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.entity.OAuthClient;
import com.moujitx.homebox.server.service.McpOAuthService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class McpOAuthController {

    private final McpOAuthService oauthService;

    @PostMapping("/oauth/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(oauthService.registerClient(body));
    }

    @GetMapping("/oauth/authorize")
    public ResponseEntity<Void> authorize(
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam(value = "response_type", defaultValue = "code") String responseType,
            @RequestParam(value = "scope", required = false) String scope,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam("code_challenge") String codeChallenge,
            @RequestParam(value = "code_challenge_method", defaultValue = "S256") String codeChallengeMethod,
            HttpServletRequest request
    ) {
        if (!"code".equals(responseType)) {
            throw new IllegalArgumentException("Only response_type=code is supported");
        }
        oauthService.validateClientAndRedirect(clientId, redirectUri);

        String baseUrl = McpOAuthWellKnownController.resolveBaseUrl(request);
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(baseUrl + "/oauth/consent")
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("code_challenge", codeChallenge)
                .queryParam("code_challenge_method", codeChallengeMethod);
        if (scope != null && !scope.isBlank()) {
            builder.queryParam("scope", scope);
        }
        if (state != null && !state.isBlank()) {
            builder.queryParam("state", state);
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, builder.build().encode().toUriString())
                .build();
    }

    @PostMapping(value = "/oauth/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Map<String, Object>> tokenForm(
            @RequestParam("grant_type") String grantType,
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "redirect_uri", required = false) String redirectUri,
            @RequestParam(value = "client_id", required = false) String clientId,
            @RequestParam(value = "code_verifier", required = false) String codeVerifier,
            @RequestParam(value = "refresh_token", required = false) String refreshToken
    ) {
        return ResponseEntity.ok(oauthService.exchangeToken(
                grantType, code, redirectUri, clientId, codeVerifier, refreshToken));
    }

    @PostMapping(value = "/oauth/token", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> tokenJson(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(oauthService.exchangeToken(
                str(body.get("grant_type")),
                str(body.get("code")),
                str(body.get("redirect_uri")),
                str(body.get("client_id")),
                str(body.get("code_verifier")),
                str(body.get("refresh_token"))
        ));
    }

    @PostMapping(value = "/oauth/revoke", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Void> revokeForm(@RequestParam("token") String token) {
        oauthService.revokeToken(token);
        return ResponseEntity.ok().build();
    }

    @PostMapping(value = "/oauth/revoke", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> revokeJson(@RequestBody Map<String, Object> body) {
        oauthService.revokeToken(str(body.get("token")));
        return ResponseEntity.ok().build();
    }

    @GetMapping("/api/mcp/oauth/client-info")
    public ResponseEntity<Map<String, Object>> clientInfo(
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri
    ) {
        OAuthClient client = oauthService.validateClientAndRedirect(clientId, redirectUri);
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("clientId", client.getClientId());
        info.put("clientName", client.getClientName());
        info.put("redirectUri", redirectUri);
        return ResponseEntity.ok(info);
    }

    @PostMapping("/api/mcp/oauth/approve")
    public ResponseEntity<Map<String, Object>> approve(
            @RequestBody Map<String, Object> body,
            Authentication authentication
    ) {
        String clientId = str(body.get("clientId"));
        String redirectUri = str(body.get("redirectUri"));
        String codeChallenge = str(body.get("codeChallenge"));
        String codeChallengeMethod = str(body.get("codeChallengeMethod"));
        String state = str(body.get("state"));
        List<String> scopes = extractScopes(body.get("scopes"));

        String code = oauthService.issueAuthorizationCode(
                authentication.getName(), clientId, redirectUri, codeChallenge, codeChallengeMethod, scopes);

        UriComponentsBuilder redirect = UriComponentsBuilder.fromUri(URI.create(redirectUri))
                .queryParam("code", code);
        if (state != null && !state.isBlank()) {
            redirect.queryParam("state", state);
        }
        return ResponseEntity.ok(Map.of("redirectUrl", redirect.build().encode().toUriString()));
    }

    @GetMapping("/api/mcp/oauth/tokens")
    public ResponseEntity<List<Map<String, Object>>> listTokens() {
        return ResponseEntity.ok(oauthService.listTokens());
    }

    @DeleteMapping("/api/mcp/oauth/tokens/{id}")
    public ResponseEntity<Void> revokeTokenById(@PathVariable Long id) {
        oauthService.revokeTokenById(id);
        return ResponseEntity.noContent().build();
    }

    private String str(Object obj) {
        return obj != null ? obj.toString() : null;
    }

    private List<String> extractScopes(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().filter(i -> i != null && !i.toString().isBlank()).map(Object::toString).toList();
        }
        if (raw instanceof String s && !s.isBlank()) {
            return Arrays.stream(s.split("\\s+")).filter(i -> !i.isBlank()).toList();
        }
        return List.of();
    }
}
