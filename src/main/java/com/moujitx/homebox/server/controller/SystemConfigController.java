package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.dto.response.SystemConfigGroupResponse;
import com.moujitx.homebox.server.dto.response.SystemVersionResponse;
import com.moujitx.homebox.server.dto.response.TestConnectionResponse;
import com.moujitx.homebox.server.service.AiService;
import com.moujitx.homebox.server.service.DoubanService;
import com.moujitx.homebox.server.service.EsClientProvider;
import com.moujitx.homebox.server.service.FileStorageStrategyProvider;
import com.moujitx.homebox.server.service.OidcService;
import com.moujitx.homebox.server.service.QiniuStorageStrategy;
import com.moujitx.homebox.server.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/system-config")
@RequiredArgsConstructor
public class SystemConfigController {

    private final SystemConfigService systemConfigService;
    private final FileStorageStrategyProvider fileStorageStrategyProvider;
    private final AiService aiService;
    private final EsClientProvider esClientProvider;
    private final DoubanService doubanService;
    private final OidcService oidcService;
    private final ObjectProvider<BuildProperties> buildPropertiesProvider;

    @GetMapping
    public ResponseEntity<SystemConfigGroupResponse> getByGroup(@RequestParam String group) {
        return ResponseEntity.ok(systemConfigService.getByGroup(group));
    }

    @GetMapping("/version")
    public ResponseEntity<SystemVersionResponse> getVersion() {
        BuildProperties buildProperties = buildPropertiesProvider.getIfAvailable();
        String version = buildProperties != null ? buildProperties.getVersion() : null;
        if (version == null || version.isBlank()) {
            version = getClass().getPackage().getImplementationVersion();
        }
        if (version == null || version.isBlank()) {
            version = "dev";
        }
        return ResponseEntity.ok(new SystemVersionResponse(version));
    }

    @PutMapping("/{group}")
    public ResponseEntity<Void> saveGroup(@PathVariable String group, @RequestBody Map<String, String> values) {
        systemConfigService.saveGroup(group, values);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/test/qiniu")
    public ResponseEntity<TestConnectionResponse> testQiniuConnection() {
        try {
            var strategy = fileStorageStrategyProvider.getStrategy();
            if (strategy instanceof QiniuStorageStrategy qiniu) {
                qiniu.testConnection();
                return ResponseEntity.ok(new TestConnectionResponse(true, "Qiniu connection successful"));
            }
            return ResponseEntity.ok(new TestConnectionResponse(false, "Qiniu storage is not configured"));
        } catch (Exception e) {
            return ResponseEntity.ok(new TestConnectionResponse(false, "Qiniu connection failed: " + e.getMessage()));
        }
    }

    @PostMapping("/test/ai")
    public ResponseEntity<TestConnectionResponse> testAiConnection() {
        return ResponseEntity.ok(aiService.testConnection());
    }

    @PostMapping("/test/elasticsearch")
    public ResponseEntity<TestConnectionResponse> testElasticsearchConnection() {
        boolean success = esClientProvider.testConnection();
        if (success) {
            return ResponseEntity.ok(new TestConnectionResponse(true, "Elasticsearch connection successful"));
        }
        return ResponseEntity.ok(new TestConnectionResponse(false, "Elasticsearch connection failed"));
    }

    @PostMapping("/test/douban")
    public ResponseEntity<TestConnectionResponse> testDoubanConnection() {
        return ResponseEntity.ok(doubanService.testConnection());
    }

    @PostMapping("/test/oidc")
    public ResponseEntity<TestConnectionResponse> testOidcConnection(
            @RequestBody(required = false) Map<String, String> overrides) {
        return ResponseEntity.ok(oidcService.testConnection(overrides));
    }
}
