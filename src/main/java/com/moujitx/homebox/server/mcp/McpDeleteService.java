package com.moujitx.homebox.server.mcp;

import com.moujitx.homebox.server.entity.McpDeleteConfirmation;
import com.moujitx.homebox.server.repository.McpDeleteConfirmationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class McpDeleteService {

    private static final int CONFIRM_TTL_MINUTES = 5;

    private final Map<String, McpDeleteHandler> handlersByModule;
    private final McpDeleteConfirmationRepository confirmationRepository;
    private final ObjectMapper objectMapper;

    public McpDeleteService(
            List<McpDeleteHandler> handlers,
            McpDeleteConfirmationRepository confirmationRepository,
            ObjectMapper objectMapper
    ) {
        this.handlersByModule = handlers.stream()
                .collect(Collectors.toMap(
                        h -> h.module().toLowerCase(Locale.ROOT),
                        h -> h,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
        this.confirmationRepository = confirmationRepository;
        this.objectMapper = objectMapper;
    }

    public Set<String> getSupportedModules() {
        return Collections.unmodifiableSet(handlersByModule.keySet());
    }

    @Transactional
    public McpToolResult prepareDelete(McpContext context, String module, Long id) {
        if (module == null || module.isBlank()) {
            throw new IllegalArgumentException("module is required");
        }
        if (id == null) {
            throw new IllegalArgumentException("id is required");
        }
        String normalizedModule = module.trim().toLowerCase(Locale.ROOT);
        McpDeleteHandler handler = handlersByModule.get(normalizedModule);
        if (handler == null) {
            throw new IllegalArgumentException(
                    "Unsupported module for delete: " + module + ". Supported: " + handlersByModule.keySet());
        }

        context.requireScope(handler.requiredDeleteScope());

        McpDeletePreview preview = handler.preview(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("module", normalizedModule);
        result.put("id", id);
        result.put("title", preview.title());
        result.put("details", preview.details());
        result.put("warnings", preview.warnings());

        if (preview.blocked()) {
            result.put("canDelete", false);
            result.put("blockReason", preview.blockReason());
            return McpToolResult.of(result, String.valueOf(id), null, null);
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(CONFIRM_TTL_MINUTES);

        McpDeleteConfirmation confirmation = new McpDeleteConfirmation();
        confirmation.setToken(token);
        confirmation.setUserId(context.principal().userId());
        confirmation.setApiKeyId(context.principal().apiKeyId());
        confirmation.setModule(normalizedModule);
        confirmation.setTargetId(id);
        confirmation.setSummaryJson(objectMapper.writeValueAsString(preview));
        confirmation.setExpiresAt(expiresAt);
        confirmation.setUsed(false);
        confirmationRepository.save(confirmation);

        result.put("canDelete", true);
        result.put("confirmToken", token);
        result.put("expiresAt", expiresAt.toString());
        result.put("instruction",
                "HARD DELETE WARNING: This action permanently deletes the record and its associated files. "
                        + "You MUST present the above summary to the user and get explicit confirmation before calling confirm_delete with this confirmToken.");

        return McpToolResult.of(result, String.valueOf(id), null, null);
    }

    @Transactional
    public McpToolResult confirmDelete(McpContext context, String confirmToken) {
        if (confirmToken == null || confirmToken.isBlank()) {
            throw new IllegalArgumentException("confirmToken is required");
        }
        McpDeleteConfirmation confirmation = confirmationRepository.findByToken(confirmToken.trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or unknown confirmToken"));

        if (confirmation.isUsed()) {
            throw new IllegalArgumentException("This confirmToken has already been used");
        }
        if (confirmation.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("This confirmToken has expired. Please call prepare_delete again.");
        }
        if (!Objects.equals(confirmation.getUserId(), context.principal().userId())
                || !Objects.equals(confirmation.getApiKeyId(), context.principal().apiKeyId())) {
            throw new McpAccessDeniedException("This confirmToken does not belong to the current caller");
        }

        McpDeleteHandler handler = handlersByModule.get(confirmation.getModule());
        if (handler == null) {
            throw new IllegalStateException("Delete handler no longer available for module: " + confirmation.getModule());
        }
        context.requireScope(handler.requiredDeleteScope());

        Object beforeSnapshot = handler.captureSnapshot(confirmation.getTargetId());
        confirmation.setUsed(true);
        confirmationRepository.save(confirmation);

        handler.executeDelete(confirmation.getTargetId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deleted", true);
        result.put("module", confirmation.getModule());
        result.put("id", confirmation.getTargetId());
        result.put("message", "Record permanently deleted. A pre-deletion snapshot has been saved to MCP audit logs.");

        return McpToolResult.of(result, String.valueOf(confirmation.getTargetId()), beforeSnapshot, null);
    }
}
