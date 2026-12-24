package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.dto.request.CreateApiKeyRequest;
import com.moujitx.homebox.server.dto.request.UpdateApiKeyRequest;
import com.moujitx.homebox.server.dto.response.ApiKeyResponse;
import com.moujitx.homebox.server.dto.response.CreateApiKeyResponse;
import com.moujitx.homebox.server.dto.response.McpScopeResponse;
import com.moujitx.homebox.server.service.ApiKeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/api-keys")
@RequiredArgsConstructor
public class ApiKeyController {

    private final ApiKeyService apiKeyService;

    @GetMapping("/scopes")
    public ResponseEntity<List<McpScopeResponse>> listScopes() {
        return ResponseEntity.ok(apiKeyService.listAvailableScopes());
    }

    @GetMapping
    public ResponseEntity<List<ApiKeyResponse>> listKeys() {
        return ResponseEntity.ok(apiKeyService.listAllKeys());
    }

    @PostMapping
    public ResponseEntity<CreateApiKeyResponse> createKey(
            @Valid @RequestBody CreateApiKeyRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(apiKeyService.createKey(authentication.getName(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiKeyResponse> updateKey(
            @PathVariable Long id,
            @Valid @RequestBody UpdateApiKeyRequest request) {
        return ResponseEntity.ok(apiKeyService.updateKey(id, request));
    }

    @PostMapping("/{id}/revoke")
    public ResponseEntity<ApiKeyResponse> revokeKey(@PathVariable Long id) {
        return ResponseEntity.ok(apiKeyService.revokeKey(id));
    }

    @PostMapping("/{id}/enable")
    public ResponseEntity<ApiKeyResponse> enableKey(@PathVariable Long id) {
        return ResponseEntity.ok(apiKeyService.enableKey(id));
    }

    @PostMapping("/{id}/renew")
    public ResponseEntity<CreateApiKeyResponse> renewKey(@PathVariable Long id) {
        return ResponseEntity.ok(apiKeyService.renewKey(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteKey(@PathVariable Long id) {
        apiKeyService.deleteKey(id);
        return ResponseEntity.noContent().build();
    }
}
