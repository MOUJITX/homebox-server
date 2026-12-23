package com.moujitx.homebox.server.mcp;

import com.moujitx.homebox.server.security.ApiKeyPrincipal;
import com.moujitx.homebox.server.service.McpAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class McpProtocolService {

    private static final String DEFAULT_PROTOCOL_VERSION = "2025-03-26";
    private static final Set<String> SUPPORTED_VERSIONS = Set.of("2024-11-05", "2025-03-26", "2025-06-18");

    private final McpToolRegistry toolRegistry;
    private final McpAuditLogService auditLogService;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<BuildProperties> buildPropertiesProvider;

    public Map<String, Object> handleRequest(JsonNode request, ApiKeyPrincipal principal, String clientHint) {
        if (request == null || !request.isObject()) {
            return jsonRpcError(null, -32600, "Invalid JSON-RPC request");
        }

        JsonNode idNode = request.get("id");
        Object id = extractId(idNode);
        String method = request.has("method") && !request.get("method").isNull()
                ? request.get("method").asString()
                : null;
        JsonNode params = request.get("params");

        if (method == null || method.isBlank()) {
            return jsonRpcError(id, -32600, "Missing JSON-RPC method");
        }

        // JSON-RPC notifications have no id and expect 202 Accepted with empty body
        if (idNode == null || idNode.isNull()) {
            return null;
        }

        try {
            Object result = switch (method) {
                case "initialize" -> handleInitialize(params);
                case "ping" -> Map.of();
                case "tools/list" -> handleToolsList(principal);
                case "tools/call" -> handleToolsCall(params, principal, clientHint);
                case "prompts/list" -> handlePromptsList();
                case "prompts/get" -> handlePromptsGet(params);
                case "resources/list" -> Map.of("resources", List.of());
                case "resources/read" -> throw new IllegalArgumentException("Resource not found");
                default -> {
                    yield null;
                }
            };

            if (result == null) {
                return jsonRpcError(id, -32601, "Method not found: " + method);
            }
            return jsonRpcResult(id, result);
        } catch (McpAccessDeniedException e) {
            return jsonRpcError(id, -32003, e.getMessage());
        } catch (IllegalArgumentException e) {
            return jsonRpcError(id, -32602, e.getMessage());
        } catch (Exception e) {
            log.error("MCP method {} failed: {}", method, e.getMessage(), e);
            return jsonRpcError(id, -32603, "Internal error: " + e.getMessage());
        }
    }

    private Map<String, Object> handleInitialize(JsonNode params) {
        String requestedVersion = params != null && params.has("protocolVersion")
                ? params.get("protocolVersion").asString()
                : DEFAULT_PROTOCOL_VERSION;
        String negotiated = SUPPORTED_VERSIONS.contains(requestedVersion)
                ? requestedVersion
                : DEFAULT_PROTOCOL_VERSION;

        BuildProperties props = buildPropertiesProvider.getIfAvailable();
        String version = props != null && props.getVersion() != null ? props.getVersion() : "dev";

        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("tools", Map.of("listChanged", false));
        capabilities.put("prompts", Map.of("listChanged", false));
        capabilities.put("resources", Map.of("listChanged", false));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("protocolVersion", negotiated);
        result.put("capabilities", capabilities);
        result.put("serverInfo", Map.of(
                "name", "homebox-mcp",
                "version", version
        ));
        result.put("instructions",
                "HomeBox Personal & Family Asset/Life Management MCP Server. "
                        + "Workflow guidelines: "
                        + "1) Use search_homebox or module list_* tools to look up existing records before creating duplicates. "
                        + "2) When ingesting documents/images/tickets, first extract structured fields and call create_*; "
                        + "only call upload_attachment (via url or base64) when retaining the original file is valuable. "
                        + "3) Deletions are permanent hard deletes—ALWAYS call prepare_delete, show the summary to the user, "
                        + "and obtain explicit user confirmation before calling confirm_delete.");
        return result;
    }

    private Map<String, Object> handleToolsList(ApiKeyPrincipal principal) {
        List<Map<String, Object>> tools = toolRegistry.getToolsFor(principal).stream()
                .map(t -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("name", t.name());
                    item.put("description", t.description());
                    item.put("inputSchema", t.inputSchema());
                    return item;
                })
                .toList();
        return Map.of("tools", tools);
    }

    private Map<String, Object> handleToolsCall(JsonNode params, ApiKeyPrincipal principal, String clientHint) {
        if (params == null || !params.has("name") || params.get("name").isNull()) {
            throw new IllegalArgumentException("Missing tool name in tools/call");
        }
        String toolName = params.get("name").asString();
        JsonNode arguments = params.get("arguments");
        McpToolDefinition tool = toolRegistry.findByName(toolName)
                .orElseThrow(() -> new IllegalArgumentException("Unknown MCP tool: " + toolName));

        long startMs = System.currentTimeMillis();
        String sanitizedRequest = sanitizeArgumentsForAudit(arguments);

        if (!toolRegistry.hasAllScopes(principal, tool.requiredScopes())) {
            String msg = "Access denied: missing required scope(s) " + tool.requiredScopes() + " for tool " + toolName;
            auditLogService.record(
                    principal, clientHint, toolName, tool.module(), tool.action(),
                    null, sanitizedRequest, null, null, "DENIED", msg,
                    System.currentTimeMillis() - startMs
            );
            return toolErrorResult(msg);
        }

        McpContext context = new McpContext(principal, clientHint);
        try {
            McpToolResult result = tool.handler().execute(context, arguments);
            long duration = System.currentTimeMillis() - startMs;
            String payloadJson = objectMapper.writeValueAsString(result.payload());

            auditLogService.record(
                    principal, clientHint, toolName, tool.module(), tool.action(),
                    result.targetId(), sanitizedRequest, result.beforeSnapshot(), result.afterSnapshot(),
                    "SUCCESS", null, duration
            );

            return Map.of(
                    "content", List.of(Map.of("type", "text", "text", payloadJson)),
                    "isError", false
            );
        } catch (McpAccessDeniedException e) {
            long duration = System.currentTimeMillis() - startMs;
            auditLogService.record(
                    principal, clientHint, toolName, tool.module(), tool.action(),
                    null, sanitizedRequest, null, null, "DENIED", e.getMessage(), duration
            );
            return toolErrorResult(e.getMessage());
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startMs;
            log.warn("MCP tool {} execution error: {}", toolName, e.getMessage());
            auditLogService.record(
                    principal, clientHint, toolName, tool.module(), tool.action(),
                    null, sanitizedRequest, null, null, "ERROR", e.getMessage(), duration
            );
            return toolErrorResult(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }
    }

    private Map<String, Object> handlePromptsList() {
        Map<String, Object> intakePrompt = new LinkedHashMap<>();
        intakePrompt.put("name", "homebox_record_intake");
        intakePrompt.put("description", "Standard workflow for extracting structured data from user messages/images and saving into HomeBox.");
        intakePrompt.put("arguments", List.of(
                Map.of("name", "module", "description", "Target HomeBox module (e.g., trip, invoice, asset, subscription, book, good, document, visit)", "required", false)
        ));
        return Map.of("prompts", List.of(intakePrompt));
    }

    private Map<String, Object> handlePromptsGet(JsonNode params) {
        String name = params != null && params.has("name") ? params.get("name").asString() : "";
        if (!"homebox_record_intake".equals(name)) {
            throw new IllegalArgumentException("Unknown prompt: " + name);
        }
        String module = params != null && params.has("arguments") && params.get("arguments").has("module")
                ? params.get("arguments").get("module").asString()
                : "the appropriate HomeBox module";

        String text = "Follow this HomeBox ingestion workflow for " + module + ":\n"
                + "1. First call list_dictionaries (or search_homebox) if needed to match existing categories, locations, platforms, or avoid duplicates.\n"
                + "2. Extract all structured fields from the user's text/image and call the corresponding create_* tool.\n"
                + "3. If the original file/image should be archived and you have a direct URL or Base64 payload, call upload_attachment to attach it to the newly created targetId. Avoid asking the user to re-upload via an external link unless neither URL nor Base64 is available.\n"
                + "4. For any deletion request, always call prepare_delete first, show the summary to the user, and wait for explicit confirmation before calling confirm_delete.";

        return Map.of(
                "description", "HomeBox structured record intake workflow",
                "messages", List.of(
                        Map.of("role", "user", "content", Map.of("type", "text", "text", text))
                )
        );
    }

    private Map<String, Object> toolErrorResult(String message) {
        return Map.of(
                "content", List.of(Map.of("type", "text", "text", "Error: " + message)),
                "isError", true
        );
    }

    private String sanitizeArgumentsForAudit(JsonNode arguments) {
        if (arguments == null || arguments.isNull()) return null;
        try {
            if (arguments.isObject() && arguments.has("base64Data")) {
                ObjectNode copy = ((ObjectNode) arguments).deepCopy();
                String raw = copy.get("base64Data").asString();
                copy.put("base64Data", "[REDACTED base64 length=" + (raw != null ? raw.length() : 0) + "]");
                return objectMapper.writeValueAsString(copy);
            }
            return objectMapper.writeValueAsString(arguments);
        } catch (Exception e) {
            return arguments.toString();
        }
    }

    private Object extractId(JsonNode idNode) {
        if (idNode == null || idNode.isNull()) return null;
        if (idNode.isNumber()) return idNode.longValue();
        return idNode.asString();
    }

    private Map<String, Object> jsonRpcResult(Object id, Object result) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("jsonrpc", "2.0");
        resp.put("id", id);
        resp.put("result", result);
        return resp;
    }

    private Map<String, Object> jsonRpcError(Object id, int code, String message) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("jsonrpc", "2.0");
        resp.put("id", id);
        resp.put("error", Map.of("code", code, "message", message != null ? message : "Unknown error"));
        return resp;
    }
}
