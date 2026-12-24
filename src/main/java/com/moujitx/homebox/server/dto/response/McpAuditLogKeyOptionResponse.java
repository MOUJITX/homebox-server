package com.moujitx.homebox.server.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class McpAuditLogKeyOptionResponse {
    private Long apiKeyId;
    private String name;
    private boolean deleted;
}
