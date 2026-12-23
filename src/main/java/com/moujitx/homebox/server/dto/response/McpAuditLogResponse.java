package com.moujitx.homebox.server.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class McpAuditLogResponse {
    private Long id;
    private Long userId;
    private String username;
    private Long apiKeyId;
    private String apiKeyName;
    private String clientName;
    private String toolName;
    private String module;
    private String action;
    private String targetId;
    private String requestSummary;
    private String beforeSnapshot;
    private String afterSnapshot;
    private String status;
    private String errorMessage;
    private Long durationMs;
    private LocalDateTime createdAt;
}
