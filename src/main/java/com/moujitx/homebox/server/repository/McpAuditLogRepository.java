package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.McpAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface McpAuditLogRepository extends JpaRepository<McpAuditLog, Long>, JpaSpecificationExecutor<McpAuditLog> {

    @Query("SELECT l.apiKeyId, MAX(l.id) FROM McpAuditLog l WHERE l.apiKeyId IS NOT NULL GROUP BY l.apiKeyId ORDER BY MAX(l.id) DESC")
    List<Object[]> findLatestLogIdPerApiKey();
}
