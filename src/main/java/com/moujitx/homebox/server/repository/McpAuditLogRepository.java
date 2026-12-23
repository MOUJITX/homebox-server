package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.McpAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface McpAuditLogRepository extends JpaRepository<McpAuditLog, Long>, JpaSpecificationExecutor<McpAuditLog> {
}
