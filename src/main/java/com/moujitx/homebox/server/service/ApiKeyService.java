package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.request.CreateApiKeyRequest;
import com.moujitx.homebox.server.dto.request.UpdateApiKeyRequest;
import com.moujitx.homebox.server.dto.response.ApiKeyResponse;
import com.moujitx.homebox.server.dto.response.CreateApiKeyResponse;
import com.moujitx.homebox.server.dto.response.McpScopeResponse;
import com.moujitx.homebox.server.entity.ApiKey;
import com.moujitx.homebox.server.entity.User;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.ApiKeyRepository;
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
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApiKeyService {

    public static final String KEY_PREFIX = "hb_live_";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ApiKeyRepository apiKeyRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public List<McpScopeResponse> listAvailableScopes() {
        return Arrays.stream(McpScope.values())
                .map(s -> new McpScopeResponse(
                        s.getCode(),
                        s.getModule(),
                        s.getAction(),
                        s.isSensitive(),
                        s.isDefaultSelected()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ApiKeyResponse> listAllKeys() {
        return apiKeyRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CreateApiKeyResponse createKey(String username, CreateApiKeyRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        List<String> normalizedScopes = normalizeScopes(request.getScopes(), true);
        String plainTextKey = generatePlainTextKey();

        ApiKey apiKey = new ApiKey();
        apiKey.setUser(user);
        apiKey.setName(request.getName().trim());
        apiKey.setKeyPrefix(plainTextKey.substring(0, Math.min(16, plainTextKey.length())));
        apiKey.setKeyHash(sha256Hex(plainTextKey));
        apiKey.setScopesJson(writeScopesJson(normalizedScopes));
        apiKey.setExpiresAt(request.getExpiresAt());
        apiKey.setRevoked(false);

        ApiKey saved = apiKeyRepository.save(apiKey);
        return CreateApiKeyResponse.builder()
                .apiKey(toResponse(saved))
                .plainTextKey(plainTextKey)
                .build();
    }

    @Transactional
    public ApiKeyResponse updateKey(Long id, UpdateApiKeyRequest request) {
        ApiKey apiKey = apiKeyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found with id: " + id));

        if (request.getName() != null && !request.getName().isBlank()) {
            apiKey.setName(request.getName().trim());
        }
        if (request.getScopes() != null) {
            List<String> normalizedScopes = normalizeScopes(request.getScopes(), false);
            apiKey.setScopesJson(writeScopesJson(normalizedScopes));
        }
        if (Boolean.TRUE.equals(request.getClearExpiresAt())) {
            apiKey.setExpiresAt(null);
        } else if (request.getExpiresAt() != null) {
            apiKey.setExpiresAt(request.getExpiresAt());
        }

        return toResponse(apiKeyRepository.save(apiKey));
    }

    @Transactional
    public ApiKeyResponse revokeKey(Long id) {
        ApiKey apiKey = apiKeyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found with id: " + id));
        apiKey.setRevoked(true);
        return toResponse(apiKeyRepository.save(apiKey));
    }

    @Transactional
    public ApiKeyResponse enableKey(Long id) {
        ApiKey apiKey = apiKeyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found with id: " + id));
        apiKey.setRevoked(false);
        return toResponse(apiKeyRepository.save(apiKey));
    }

    @Transactional
    public CreateApiKeyResponse renewKey(Long id) {
        ApiKey apiKey = apiKeyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found with id: " + id));
        String plainTextKey = generatePlainTextKey();
        apiKey.setKeyPrefix(plainTextKey.substring(0, Math.min(16, plainTextKey.length())));
        apiKey.setKeyHash(sha256Hex(plainTextKey));
        apiKey.setRevoked(false);
        ApiKey saved = apiKeyRepository.save(apiKey);
        return CreateApiKeyResponse.builder()
                .apiKey(toResponse(saved))
                .plainTextKey(plainTextKey)
                .build();
    }

    @Transactional
    public void deleteKey(Long id) {
        ApiKey apiKey = apiKeyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found with id: " + id));
        apiKeyRepository.delete(apiKey);
    }

    @Transactional
    public Optional<ApiKeyPrincipal> authenticate(String plainTextKey, String clientIp) {
        if (plainTextKey == null || !plainTextKey.startsWith(KEY_PREFIX)) {
            return Optional.empty();
        }
        String hash = sha256Hex(plainTextKey);
        Optional<ApiKey> opt = apiKeyRepository.findByKeyHash(hash);
        if (opt.isEmpty()) {
            return Optional.empty();
        }
        ApiKey apiKey = opt.get();
        LocalDateTime now = LocalDateTime.now();
        if (apiKey.isRevoked()) {
            return Optional.empty();
        }
        if (apiKey.getExpiresAt() != null && apiKey.getExpiresAt().isBefore(now)) {
            return Optional.empty();
        }

        boolean shouldUpdateUsage = apiKey.getLastUsedAt() == null
                || apiKey.getLastUsedAt().isBefore(now.minusSeconds(60))
                || (clientIp != null && !clientIp.equals(apiKey.getLastUsedIp()));
        if (shouldUpdateUsage) {
            apiKey.setLastUsedAt(now);
            apiKey.setLastUsedIp(clientIp);
            apiKeyRepository.save(apiKey);
        }

        Set<String> scopes = new LinkedHashSet<>(parseScopesJson(apiKey.getScopesJson()));
        User user = apiKey.getUser();
        String roleName = user.getRole() != null ? user.getRole().getName() : "user";
        return Optional.of(new ApiKeyPrincipal(
                user.getId(),
                user.getUsername(),
                roleName,
                apiKey.getId(),
                apiKey.getName(),
                Collections.unmodifiableSet(scopes),
                "API_KEY"
        ));
    }

    private List<String> normalizeScopes(List<String> input, boolean fallbackToDefault) {
        if (input == null || input.isEmpty()) {
            if (fallbackToDefault) {
                return new ArrayList<>(McpScope.defaultCodes());
            }
            return List.of();
        }
        LinkedHashSet<String> valid = new LinkedHashSet<>();
        for (String raw : input) {
            McpScope scope = McpScope.fromCode(raw)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown MCP scope: " + raw));
            valid.add(scope.getCode());
        }
        return new ArrayList<>(valid);
    }

    private String generatePlainTextKey() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return KEY_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    private String writeScopesJson(List<String> scopes) {
        return objectMapper.writeValueAsString(scopes);
    }

    private List<String> parseScopesJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse API key scopes JSON: {}", e.getMessage());
            return List.of();
        }
    }

    private ApiKeyResponse toResponse(ApiKey apiKey) {
        LocalDateTime now = LocalDateTime.now();
        boolean expired = apiKey.getExpiresAt() != null && apiKey.getExpiresAt().isBefore(now);
        return ApiKeyResponse.builder()
                .id(apiKey.getId())
                .userId(apiKey.getUser() != null ? apiKey.getUser().getId() : null)
                .username(apiKey.getUser() != null ? apiKey.getUser().getUsername() : null)
                .name(apiKey.getName())
                .keyPrefix(apiKey.getKeyPrefix())
                .scopes(parseScopesJson(apiKey.getScopesJson()))
                .expiresAt(apiKey.getExpiresAt())
                .lastUsedAt(apiKey.getLastUsedAt())
                .lastUsedIp(apiKey.getLastUsedIp())
                .revoked(apiKey.isRevoked())
                .expired(expired)
                .createdAt(apiKey.getCreatedAt())
                .updatedAt(apiKey.getUpdatedAt())
                .build();
    }
}
