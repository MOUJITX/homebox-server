package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateMedicationReminderRequest;
import com.moujitx.homebox.server.dto.request.UpdateMedicationReminderRequest;
import com.moujitx.homebox.server.dto.response.MedicationReminderResponse;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.service.MedicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class MedicationMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private final MedicationService medicationService;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_medications",
                        "Lists medication reminders (sensitive scope: medical:read) with optional enabled filter.",
                        "medical",
                        "READ",
                        Set.of(McpScope.MEDICAL_READ.getCode()),
                        McpSchemaBuilder.object()
                                .bool("enabled", "Optional filter: true for active reminders, false for paused")
                                .integer("page", "Page number (0-indexed, default 0)")
                                .integer("size", "Page size (1-100, default 20)")
                                .build(),
                        (ctx, args) -> {
                            Boolean enabled = McpArgs.boolVal(args, "enabled");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(100, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            Page<MedicationReminderResponse> result = medicationService.list(
                                    PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")),
                                    enabled
                            );
                            Map<String, Object> payload = new LinkedHashMap<>();
                            payload.put("page", result.getNumber());
                            payload.put("size", result.getSize());
                            payload.put("totalElements", result.getTotalElements());
                            payload.put("totalPages", result.getTotalPages());
                            payload.put("items", result.getContent());
                            return McpToolResult.of(payload);
                        }
                ),
                new McpToolDefinition(
                        "get_medication_detail",
                        "Gets full details of a medication reminder by ID (sensitive scope: medical:read).",
                        "medical",
                        "READ",
                        Set.of(McpScope.MEDICAL_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Medication reminder ID")
                                .build(),
                        (ctx, args) -> McpToolResult.of(
                                medicationService.getById(McpArgs.longRequired(args, "id"))
                        )
                ),
                new McpToolDefinition(
                        "create_medication",
                        "Creates a new medication reminder linked to a good/medicine record (sensitive scope: medical:write).",
                        "medical",
                        "CREATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("goodId", "Good/medicine ID (from list_goods)")
                                .string("dosageMethod", "Administration method (e.g. 口服, 外用)")
                                .string("dosageQuantity", "Dosage quantity per intake (e.g. 1, 2)")
                                .string("dosageUnit", "Dosage unit (e.g. 粒, 片, ml)")
                                .string("dosageNote", "Timing or precaution notes (e.g. 饭后服用)")
                                .stringRequired("frequencyHours", "Comma-separated reminder hours of day (e.g. '8,12,20')")
                                .stringRequired("courseStartDate", "Course start date (YYYY-MM-DD)")
                                .stringRequired("courseEndDate", "Course end date (YYYY-MM-DD)")
                                .bool("enabled", "Whether reminder is enabled (default true)")
                                .build(),
                        (ctx, args) -> {
                            CreateMedicationReminderRequest req = new CreateMedicationReminderRequest();
                            req.setGoodId(McpArgs.longRequired(args, "goodId"));
                            req.setDosageMethod(McpArgs.str(args, "dosageMethod"));
                            req.setDosageQuantity(McpArgs.str(args, "dosageQuantity"));
                            req.setDosageUnit(McpArgs.str(args, "dosageUnit"));
                            req.setDosageNote(McpArgs.str(args, "dosageNote"));
                            req.setFrequencyHours(McpArgs.strRequired(args, "frequencyHours"));
                            req.setCourseStartDate(McpArgs.date(args, "courseStartDate"));
                            req.setCourseEndDate(McpArgs.date(args, "courseEndDate"));
                            req.setEnabled(McpArgs.boolVal(args, "enabled"));
                            MedicationReminderResponse created = medicationService.create(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_medication",
                        "Updates an existing medication reminder by ID (sensitive scope: medical:write). Only provided fields are updated.",
                        "medical",
                        "UPDATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Medication reminder ID")
                                .integer("goodId", "Good/medicine ID")
                                .string("dosageMethod", "Administration method")
                                .string("dosageQuantity", "Dosage quantity")
                                .string("dosageUnit", "Dosage unit")
                                .string("dosageNote", "Timing or precaution notes")
                                .string("frequencyHours", "Comma-separated reminder hours of day (e.g. '8,12,20')")
                                .string("courseStartDate", "Course start date (YYYY-MM-DD)")
                                .string("courseEndDate", "Course end date (YYYY-MM-DD)")
                                .bool("enabled", "Whether reminder is enabled")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            MedicationReminderResponse before = medicationService.getById(id);
                            UpdateMedicationReminderRequest req = new UpdateMedicationReminderRequest();
                            req.setGoodId(McpArgs.longVal(args, "goodId"));
                            req.setDosageMethod(McpArgs.str(args, "dosageMethod"));
                            req.setDosageQuantity(McpArgs.str(args, "dosageQuantity"));
                            req.setDosageUnit(McpArgs.str(args, "dosageUnit"));
                            req.setDosageNote(McpArgs.str(args, "dosageNote"));
                            req.setFrequencyHours(McpArgs.str(args, "frequencyHours"));
                            req.setCourseStartDate(McpArgs.date(args, "courseStartDate"));
                            req.setCourseEndDate(McpArgs.date(args, "courseEndDate"));
                            req.setEnabled(McpArgs.boolVal(args, "enabled"));
                            MedicationReminderResponse after = medicationService.update(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                )
        );
    }

    @Override
    public String module() {
        return "medication";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.MEDICAL_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        MedicationReminderResponse reminder = medicationService.getById(id);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("id", reminder.getId());
        details.put("productName", reminder.getProductName());
        details.put("courseStartDate", reminder.getCourseStartDate());
        details.put("courseEndDate", reminder.getCourseEndDate());
        details.put("enabled", reminder.isEnabled());
        String title = (reminder.getProductName() != null ? reminder.getProductName() : "Medication") + " #" + id;
        return McpDeletePreview.allowed(title, details, List.of());
    }

    @Override
    public Object captureSnapshot(Long id) {
        return medicationService.getById(id);
    }

    @Override
    public void executeDelete(Long id) {
        medicationService.delete(id);
    }
}
