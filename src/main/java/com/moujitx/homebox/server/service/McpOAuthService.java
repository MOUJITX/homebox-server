package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.entity.OAuthAuthorizationCode;
import com.moujitx.homebox.server.entity.OAuthClient;
import com.moujitx.homebox.server.entity.OAuthToken;
import com.moujitx.homebox.server.entity.User;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.OAuthAuthorizationCodeRepository;
import com.moujitx.homebox.server.repository.OAuthClientRepository;
import com.moujitx.homebox.server.repository.OAuthTokenRepository;
import com.moujitx.homebox.server.repository.UserRepository;
import com.moujitx.homebox.server.security.ApiKeyPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class McpOAuthService {

    public static final String ACCESS_TOKEN_PREFIX = "hb_oauth_";
    public static final String REFRESH_TOKEN_PREFIX = "hb_rt_";
    private static final long ACCESS_TTL_SECONDS = 3600;
    private static final long REFRESH_TTL_DAYS = 30;
    private static final long AUTH_CODE_TTL_MINUTES = 5;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final OAuthClientRepository clientRepository;
    private final OAuthAuthorizationCodeRepository codeRepository;
    private final OAuthTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public Map<String, Object> registerClient(Map<String, Object> request) {
        Object redirectObj = request != null ? request.get("redirect_uris") : null;
        if (!(redirectObj instanceof List<?> rawList) || rawList.isEmpty()) {
            throw new IllegalArgumentException("redirect_uris must be a non-empty array");
        }
        List<String> redirectUris = new ArrayList<>();
        for (Object item : rawList) {
            if (item == null || item.toString().isBlank()) continue;
            String uri = item.toString().trim();
            if (!uri.startsWith("https://") && !uri.startsWith("http://localhost") && !uri.startsWith("http://127.0.0.1")) {
                throw new IllegalArgumentException("redirect_uri must use https or localhost: " + uri);
            }
            redirectUris.add(uri);
        }
        if (redirectUris.isEmpty()) {
            throw new IllegalArgumentException("At least one valid redirect_uri is required");
        }

        String clientName = request.get("client_name") != null && !request.get("client_name").toString().isBlank()
                ? request.get("client_name").toString().trim()
                : "MCP OAuth Client";
        if (clientName.length() > 200) {
            clientName = clientName.substring(0, 200);
        }

        String clientId = "hb_client_" + randomToken(18);
        OAuthClient client = new OAuthClient();
        client.setClientId(clientId);
        client.setClientName(clientName);
        client.setRedirectUrisJson(objectMapper.writeValueAsString(redirectUris));
        client.setRevoked(false);
        clientRepository.save(client);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("client_id", clientId);
        resp.put("client_name", clientName);
        resp.put("redirect_uris", redirectUris);
        resp.put("grant_types", List.of("authorization_code", "refresh_token"));
        resp.put("response_types", List.of("code"));
        resp.put("token_endpoint_auth_method", "none");
        return resp;
    }

    @Transactional(readOnly = true)
    public OAuthClient validateClientAndRedirect(String clientId, String redirectUri) {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalArgumentException("client_id is required");
        }
        if (redirectUri == null || redirectUri.isBlank()) {
            throw new IllegalArgumentException("redirect_uri is required");
        }
        OAuthClient client = clientRepository.findByClientId(clientId.trim())
                .orElseThrow(() -> new IllegalArgumentException("Unknown client_id"));
        if (client.isRevoked()) {
            throw new IllegalArgumentException("OAuth client has been revoked");
        }
        List<String> allowed = parseStringList(client.getRedirectUrisJson());
        if (!allowed.contains(redirectUri.trim())) {
            throw new IllegalArgumentException("redirect_uri does not match registered URIs");
        }
        return client;
    }

    @Transactional
    public String issueAuthorizationCode(
            String username,
            String clientId,
            String redirectUri,
            String codeChallenge,
            String codeChallengeMethod,
            List<String> requestedScopes
    ) {
        validateClientAndRedirect(clientId, redirectUri);
        if (codeChallenge == null || codeChallenge.isBlank()) {
            throw new IllegalArgumentException("code_challenge is required (PKCE S256)");
        }
        String method = (codeChallengeMethod == null || codeChallengeMethod.isBlank()) ? "S256" : codeChallengeMethod;
        if (!"S256".equalsIgnoreCase(method)) {
            throw new IllegalArgumentException("Only PKCE code_challenge_method=S256 is supported");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        List<String> scopes = normalizeScopes(requestedScopes);
        String code = "hb_code_" + randomToken(24);

        OAuthAuthorizationCode entity = new OAuthAuthorizationCode();
        entity.setCode(code);
        entity.setClientId(clientId.trim());
        entity.setUserId(user.getId());
        entity.setRedirectUri(redirectUri.trim());
        entity.setScopesJson(objectMapper.writeValueAsString(scopes));
        entity.setCodeChallenge(codeChallenge.trim());
        entity.setCodeChallengeMethod("S256");
        entity.setExpiresAt(LocalDateTime.now().plusMinutes(AUTH_CODE_TTL_MINUTES));
        entity.setUsed(false);
        codeRepository.save(entity);
        return code;
    }

    @Transactional
    public Map<String, Object> exchangeToken(
            String grantType,
            String code,
            String redirectUri,
            String clientId,
            String codeVerifier,
            String refreshToken
    ) {
        if ("authorization_code".equals(grantType)) {
            return exchangeAuthorizationCode(code, redirectUri, clientId, codeVerifier);
        }
        if ("refresh_token".equals(grantType)) {
            return exchangeRefreshToken(refreshToken, clientId);
        }
        throw new IllegalArgumentException("Unsupported grant_type: " + grantType);
    }

    private Map<String, Object> exchangeAuthorizationCode(
            String code, String redirectUri, String clientId, String codeVerifier
    ) {
        if (code == null || code.isBlank() || codeVerifier == null || codeVerifier.isBlank()) {
            throw new IllegalArgumentException("code and code_verifier are required");
        }
        OAuthAuthorizationCode authCode = codeRepository.findByCode(code.trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid authorization code"));

        if (authCode.isUsed() || authCode.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Authorization code is expired or already used");
        }
        if (clientId != null && !clientId.isBlank() && !authCode.getClientId().equals(clientId.trim())) {
            throw new IllegalArgumentException("client_id mismatch");
        }
        if (redirectUri != null && !redirectUri.isBlank() && !authCode.getRedirectUri().equals(redirectUri.trim())) {
            throw new IllegalArgumentException("redirect_uri mismatch");
        }

        String computedChallenge = sha256Base64Url(codeVerifier.trim());
        if (!computedChallenge.equals(authCode.getCodeChallenge())) {
            throw new IllegalArgumentException("PKCE code_verifier verification failed");
        }

        authCode.setUsed(true);
        codeRepository.save(authCode);

        OAuthClient client = clientRepository.findByClientId(authCode.getClientId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown client_id"));
        User user = userRepository.findById(authCode.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User no longer exists"));
        List<String> scopes = parseStringList(authCode.getScopesJson());

        return mintTokenPair(client, user, scopes);
    }

    private Map<String, Object> exchangeRefreshToken(String rawRefreshToken, String clientId) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new IllegalArgumentException("refresh_token is required");
        }
        String hash = ApiKeyService.sha256Hex(rawRefreshToken.trim());
        OAuthToken existing = tokenRepository.findByRefreshTokenHash(hash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh_token"));
        if (existing.isRevoked() || existing.getRefreshExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Refresh token is revoked or expired");
        }
        if (clientId != null && !clientId.isBlank() && !existing.getClientId().equals(clientId.trim())) {
            throw new IllegalArgumentException("client_id mismatch");
        }

        OAuthClient client = clientRepository.findByClientId(existing.getClientId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown client_id"));
        if (client.isRevoked()) {
            throw new IllegalArgumentException("OAuth client has been revoked");
        }

        existing.setRevoked(true);
        tokenRepository.save(existing);

        List<String> scopes = parseStringList(existing.getScopesJson());
        return mintTokenPair(client, existing.getUser(), scopes);
    }

    private Map<String, Object> mintTokenPair(OAuthClient client, User user, List<String> scopes) {
        String accessToken = ACCESS_TOKEN_PREFIX + randomToken(32);
        String refreshToken = REFRESH_TOKEN_PREFIX + randomToken(32);
        LocalDateTime now = LocalDateTime.now();

        OAuthToken token = new OAuthToken();
        token.setClientId(client.getClientId());
        token.setClientName(client.getClientName());
        token.setUser(user);
        token.setAccessTokenHash(ApiKeyService.sha256Hex(accessToken));
        token.setRefreshTokenHash(ApiKeyService.sha256Hex(refreshToken));
        token.setScopesJson(objectMapper.writeValueAsString(scopes));
        token.setAccessExpiresAt(now.plusSeconds(ACCESS_TTL_SECONDS));
        token.setRefreshExpiresAt(now.plusDays(REFRESH_TTL_DAYS));
        token.setRevoked(false);
        tokenRepository.save(token);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("access_token", accessToken);
        resp.put("token_type", "Bearer");
        resp.put("expires_in", ACCESS_TTL_SECONDS);
        resp.put("refresh_token", refreshToken);
        resp.put("scope", String.join(" ", scopes));
        return resp;
    }

    @Transactional
    public void revokeToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        String hash = ApiKeyService.sha256Hex(rawToken.trim());
        tokenRepository.findByAccessTokenHash(hash).ifPresent(t -> {
            t.setRevoked(true);
            tokenRepository.save(t);
        });
        tokenRepository.findByRefreshTokenHash(hash).ifPresent(t -> {
            t.setRevoked(true);
            tokenRepository.save(t);
        });
    }

    @Transactional
    public Optional<ApiKeyPrincipal> authenticateAccessToken(String rawToken) {
        if (rawToken == null || !rawToken.startsWith(ACCESS_TOKEN_PREFIX)) {
            return Optional.empty();
        }
        String hash = ApiKeyService.sha256Hex(rawToken);
        Optional<OAuthToken> opt = tokenRepository.findByAccessTokenHash(hash);
        if (opt.isEmpty()) return Optional.empty();
        OAuthToken token = opt.get();
        LocalDateTime now = LocalDateTime.now();
        if (token.isRevoked() || token.getAccessExpiresAt().isBefore(now)) {
            return Optional.empty();
        }
        if (token.getLastUsedAt() == null || token.getLastUsedAt().isBefore(now.minusSeconds(60))) {
            token.setLastUsedAt(now);
            tokenRepository.save(token);
        }
        User user = token.getUser();
        String roleName = user.getRole() != null ? user.getRole().getName() : "user";
        Set<String> scopes = new LinkedHashSet<>(parseStringList(token.getScopesJson()));
        return Optional.of(new ApiKeyPrincipal(
                user.getId(),
                user.getUsername(),
                roleName,
                null,
                "OAuth: " + token.getClientName(),
                Collections.unmodifiableSet(scopes),
                "OAUTH"
        ));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listTokens() {
        LocalDateTime now = LocalDateTime.now();
        return tokenRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(t -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", t.getId());
                    m.put("clientId", t.getClientId());
                    m.put("clientName", t.getClientName());
                    m.put("username", t.getUser() != null ? t.getUser().getUsername() : null);
                    m.put("scopes", parseStringList(t.getScopesJson()));
                    m.put("revoked", t.isRevoked());
                    m.put("expired", t.getRefreshExpiresAt().isBefore(now));
                    m.put("lastUsedAt", t.getLastUsedAt());
                    m.put("createdAt", t.getCreatedAt());
                    return m;
                })
                .toList();
    }

    @Transactional
    public void revokeTokenById(Long id) {
        OAuthToken token = tokenRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("OAuth token not found with id: " + id));
        token.setRevoked(true);
        tokenRepository.save(token);
    }

    private List<String> normalizeScopes(List<String> input) {
        if (input == null || input.isEmpty()) {
            return new ArrayList<>(McpScope.defaultCodes());
        }
        LinkedHashSet<String> valid = new LinkedHashSet<>();
        for (String s : input) {
            McpScope.fromCode(s).ifPresent(ms -> valid.add(ms.getCode()));
        }
        return valid.isEmpty() ? new ArrayList<>(McpScope.defaultCodes()) : new ArrayList<>(valid);
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private String randomToken(int byteLen) {
        byte[] bytes = new byte[byteLen];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Base64Url(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
