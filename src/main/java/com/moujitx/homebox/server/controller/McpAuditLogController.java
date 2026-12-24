package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.dto.response.McpAuditLogKeyOptionResponse;
import com.moujitx.homebox.server.dto.response.McpAuditLogResponse;
import com.moujitx.homebox.server.service.McpAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/mcp/audit-logs")
@RequiredArgsConstructor
public class McpAuditLogController {

    private final McpAuditLogService auditLogService;

    @GetMapping("/key-options")
    public ResponseEntity<List<McpAuditLogKeyOptionResponse>> getKeyOptions() {
        return ResponseEntity.ok(auditLogService.listKeyFilterOptions());
    }

    @GetMapping
    public ResponseEntity<Page<McpAuditLogResponse>> getAuditLogs(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long apiKeyId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending());
        return ResponseEntity.ok(auditLogService.queryLogs(module, action, status, apiKeyId, search, pageable));
    }
}
