package com.moujitx.homebox.server.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class McpScopeResponse {
    private String code;
    private String module;
    private String action;
    private boolean sensitive;
    private boolean defaultSelected;
}
