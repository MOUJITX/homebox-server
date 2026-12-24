package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.response.McpAuditLogKeyOptionResponse;
import com.moujitx.homebox.server.dto.response.McpAuditLogResponse;
import com.moujitx.homebox.server.entity.ApiKey;
import com.moujitx.homebox.server.entity.McpAuditLog;
import com.moujitx.homebox.server.repository.ApiKeyRepository;
import com.moujitx.homebox.server.repository.McpAuditLogRepository;
import com.moujitx.homebox.server.security.ApiKeyPrincipal;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class McpAuditLogService {

    private static final int MAX_SUMMARY_LENGTH = 2000;

    private final McpAuditLogRepository auditLogRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(
            ApiKeyPrincipal principal,
            String clientName,
            String toolName,
            String module,
            String action,
            String targetId,
            String requestSummary,
            Object beforeObj,
            Object afterObj,
            String status,
            String errorMessage,
            Long durationMs
    ) {
        try {
            McpAuditLog entry = new McpAuditLog();
            if (principal != null) {
                entry.setUserId(principal.userId());
                entry.setUsername(principal.username());
                entry.setApiKeyId(principal.apiKeyId());
                entry.setApiKeyName(principal.apiKeyName());
            }
            entry.setClientName(truncate(clientName, 100));
            entry.setToolName(truncate(toolName, 100));
            entry.setModule(truncate(module, 64));
            entry.setAction(truncate(action != null ? action : "UNKNOWN", 32));
            entry.setTargetId(truncate(targetId, 64));
            entry.setRequestSummary(truncate(requestSummary, MAX_SUMMARY_LENGTH));
            entry.setBeforeSnapshot(toJsonSafe(beforeObj));
            entry.setAfterSnapshot(toJsonSafe(afterObj));
            entry.setStatus(truncate(status != null ? status : "SUCCESS", 32));
            entry.setErrorMessage(truncate(errorMessage, MAX_SUMMARY_LENGTH));
            entry.setDurationMs(durationMs);
            auditLogRepository.save(entry);
        } catch (Exception e) {
            log.error("Failed to persist MCP audit log for tool {}: {}", toolName, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Page<McpAuditLogResponse> queryLogs(
            String module,
            String action,
            String status,
            Long apiKeyId,
            String search,
            Pageable pageable
    ) {
        Specification<McpAuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (module != null && !module.isBlank()) {
                predicates.add(cb.equal(root.get("module"), module.trim()));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(root.get("action"), action.trim().toUpperCase()));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status.trim().toUpperCase()));
            }
            if (apiKeyId != null) {
                predicates.add(cb.equal(root.get("apiKeyId"), apiKeyId));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("toolName")), pattern),
                        cb.like(cb.lower(root.get("requestSummary")), pattern),
                        cb.like(cb.lower(root.get("targetId")), pattern),
                        cb.like(cb.lower(root.get("apiKeyName")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return auditLogRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<McpAuditLogKeyOptionResponse> listKeyFilterOptions() {
        List<McpAuditLogKeyOptionResponse> options = new ArrayList<>();
        Set<Long> existingKeyIds = new HashSet<>();

        // 1. Active (non-deleted) API keys first, using their latest name
        for (ApiKey key : apiKeyRepository.findAllByOrderByCreatedAtDesc()) {
            existingKeyIds.add(key.getId());
            options.add(new McpAuditLogKeyOptionResponse(key.getId(), key.getName(), false));
        }

        // 2. Deleted API keys that still have historical audit logs, ordered by most recent log
        List<Object[]> latestPerKey = auditLogRepository.findLatestLogIdPerApiKey();
        List<Long> deletedKeyLatestLogIds = new ArrayList<>();
        List<Long> deletedKeyOrder = new ArrayList<>();
        Map<Long, Long> deletedKeyToLogId = new HashMap<>();

        for (Object[] row : latestPerKey) {
            Long keyId = (Long) row[0];
            Long maxLogId = (Long) row[1];
            if (keyId != null && !existingKeyIds.contains(keyId)) {
                deletedKeyOrder.add(keyId);
                deletedKeyLatestLogIds.add(maxLogId);
                deletedKeyToLogId.put(keyId, maxLogId);
            }
        }

        if (!deletedKeyLatestLogIds.isEmpty()) {
            Map<Long, McpAuditLog> logById = auditLogRepository.findAllById(deletedKeyLatestLogIds).stream()
                    .collect(Collectors.toMap(McpAuditLog::getId, Function.identity()));
            for (Long keyId : deletedKeyOrder) {
                McpAuditLog latestLog = logById.get(deletedKeyToLogId.get(keyId));
                String name = (latestLog != null && latestLog.getApiKeyName() != null && !latestLog.getApiKeyName().isBlank())
                        ? latestLog.getApiKeyName()
                        : "Key #" + keyId;
                options.add(new McpAuditLogKeyOptionResponse(keyId, name, true));
            }
        }

        return options;
    }

    private String toJsonSafe(Object obj) {
        if (obj == null) return null;
        if (obj instanceof String s) return s;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("Failed to serialize audit snapshot: {}", e.getMessage());
            return "{\"_serializationError\":true}";
        }
    }

    private String truncate(String val, int maxLen) {
        if (val == null || val.length() <= maxLen) return val;
        return val.substring(0, maxLen) + "...";
    }

    private McpAuditLogResponse toResponse(McpAuditLog entity) {
        return McpAuditLogResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .username(entity.getUsername())
                .apiKeyId(entity.getApiKeyId())
                .apiKeyName(entity.getApiKeyName())
                .clientName(entity.getClientName())
                .toolName(entity.getToolName())
                .module(entity.getModule())
                .action(entity.getAction())
                .targetId(entity.getTargetId())
                .requestSummary(entity.getRequestSummary())
                .beforeSnapshot(entity.getBeforeSnapshot())
                .afterSnapshot(entity.getAfterSnapshot())
                .status(entity.getStatus())
                .errorMessage(entity.getErrorMessage())
                .durationMs(entity.getDurationMs())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
