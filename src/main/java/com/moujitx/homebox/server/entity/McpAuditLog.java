package com.moujitx.homebox.server.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "mcp_audit_logs", indexes = {
        @Index(name = "idx_mcp_audit_created_at", columnList = "createdAt"),
        @Index(name = "idx_mcp_audit_module", columnList = "module"),
        @Index(name = "idx_mcp_audit_action", columnList = "action"),
        @Index(name = "idx_mcp_audit_api_key_id", columnList = "apiKeyId")
})
@Getter
@Setter
@NoArgsConstructor
public class McpAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Column(length = 100)
    private String username;

    private Long apiKeyId;

    @Column(length = 100)
    private String apiKeyName;

    @Column(length = 100)
    private String clientName;

    @Column(nullable = false, length = 100)
    private String toolName;

    @Column(length = 64)
    private String module;

    @Column(nullable = false, length = 32)
    private String action;

    @Column(length = 64)
    private String targetId;

    @Column(columnDefinition = "TEXT")
    private String requestSummary;

    @Column(columnDefinition = "LONGTEXT")
    private String beforeSnapshot;

    @Column(columnDefinition = "LONGTEXT")
    private String afterSnapshot;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    private Long durationMs;

    @Setter(AccessLevel.NONE)
    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;
}
