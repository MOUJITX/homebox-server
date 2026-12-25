package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateTicketTemplateRequest;
import com.moujitx.homebox.server.dto.request.UpdateTicketTemplateRequest;
import com.moujitx.homebox.server.dto.response.TicketTemplateResponse;
import com.moujitx.homebox.server.entity.TicketTemplate;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.enums.TripType;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.TicketTemplateRepository;
import com.moujitx.homebox.server.repository.TripRecordRepository;
import com.moujitx.homebox.server.service.TicketTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class TicketTemplateMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private final TicketTemplateService ticketTemplateService;
    private final TicketTemplateRepository ticketTemplateRepository;
    private final TripRecordRepository tripRecordRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_ticket_templates",
                        "Lists all trip ticket templates (built-in and custom), optionally filtered by tripType (TRAIN, FLIGHT, OTHER). Includes aspectRatio, backgroundColor, backgroundUrl, and layoutConfig JSON.",
                        "trips",
                        "READ",
                        Set.of(McpScope.TRIPS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .stringEnum("tripType", "Optional trip type filter", List.of("TRAIN", "FLIGHT", "OTHER"), false)
                                .build(),
                        (ctx, args) -> {
                            TripType type = parseTripType(McpArgs.str(args, "tripType"));
                            List<TicketTemplateResponse> list = ticketTemplateService.list(type);
                            return McpToolResult.of(Map.of("count", list.size(), "items", list));
                        }
                ),
                new McpToolDefinition(
                        "get_ticket_template",
                        "Gets full details of a trip ticket template by ID, including its layoutConfig JSON and customFields.",
                        "trips",
                        "READ",
                        Set.of(McpScope.TRIPS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Ticket template ID")
                                .build(),
                        (ctx, args) -> McpToolResult.of(
                                ticketTemplateService.getById(McpArgs.longRequired(args, "id"))
                        )
                ),
                new McpToolDefinition(
                        "create_ticket_template",
                        "Creates a new custom trip ticket template. After creation, you can call upload_attachment with module='ticket_template' to attach a background image.",
                        "trips",
                        "CREATE",
                        Set.of(McpScope.TRIPS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("name", "Template name")
                                .stringEnum("tripType", "Trip type", List.of("TRAIN", "FLIGHT", "OTHER"), true)
                                .number("aspectRatio", "Canvas width/height ratio (0.3-4.0, default 1.5)")
                                .string("backgroundColor", "Background hex color (e.g. #ffffff)")
                                .integer("backgroundFileId", "Optional existing FileRecord ID for background image")
                                .stringRequired("layoutConfig", "Serialized JSON layoutConfig containing version, baseWidth, background, customFields (each {key, label, placeholder?, inputType?:'input'|'preset', options?:string[]}), and elements (supports text, qrcode, barcode, badges, divider, rect, arrow, and image with imageUrl/imageFileId/objectFit/opacity/borderRadius)")
                                .string("description", "Optional template description")
                                .bool("isDefault", "Whether to set as default template for this tripType")
                                .build(),
                        (ctx, args) -> {
                            CreateTicketTemplateRequest req = new CreateTicketTemplateRequest();
                            req.setName(McpArgs.strRequired(args, "name"));
                            req.setTripType(parseTripType(McpArgs.strRequired(args, "tripType")));
                            var ratio = McpArgs.decimal(args, "aspectRatio");
                            if (ratio != null) req.setAspectRatio(ratio.doubleValue());
                            req.setBackgroundColor(McpArgs.str(args, "backgroundColor"));
                            req.setBackgroundFileId(McpArgs.longVal(args, "backgroundFileId"));
                            req.setLayoutConfig(McpArgs.strRequired(args, "layoutConfig"));
                            req.setDescription(McpArgs.str(args, "description"));
                            req.setIsDefault(McpArgs.boolVal(args, "isDefault"));
                            TicketTemplateResponse created = ticketTemplateService.create(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_ticket_template",
                        "Updates an existing trip ticket template (including built-in templates' layout/background). Only provided fields are updated.",
                        "trips",
                        "UPDATE",
                        Set.of(McpScope.TRIPS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Ticket template ID")
                                .string("name", "Template name")
                                .stringEnum("tripType", "Trip type (ignored for built-in templates)", List.of("TRAIN", "FLIGHT", "OTHER"), false)
                                .number("aspectRatio", "Canvas width/height ratio")
                                .string("backgroundColor", "Background hex color")
                                .integer("backgroundFileId", "Existing FileRecord ID for background image")
                                .bool("clearBackgroundFile", "Set true to remove the custom background image")
                                .string("layoutConfig", "Serialized JSON layoutConfig (customFields support inputType:'input'|'preset' and options; elements support text, qrcode, barcode, badges, divider, rect, arrow, and image with imageUrl/imageFileId/objectFit/opacity/borderRadius)")
                                .string("description", "Template description")
                                .bool("isDefault", "Whether to set as default template for this tripType")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            TicketTemplateResponse before = ticketTemplateService.getById(id);
                            UpdateTicketTemplateRequest req = new UpdateTicketTemplateRequest();
                            req.setName(McpArgs.str(args, "name"));
                            req.setTripType(parseTripType(McpArgs.str(args, "tripType")));
                            var ratio = McpArgs.decimal(args, "aspectRatio");
                            if (ratio != null) req.setAspectRatio(ratio.doubleValue());
                            req.setBackgroundColor(McpArgs.str(args, "backgroundColor"));
                            req.setBackgroundFileId(McpArgs.longVal(args, "backgroundFileId"));
                            req.setClearBackgroundFile(McpArgs.boolVal(args, "clearBackgroundFile"));
                            req.setLayoutConfig(McpArgs.str(args, "layoutConfig"));
                            req.setDescription(McpArgs.str(args, "description"));
                            req.setIsDefault(McpArgs.boolVal(args, "isDefault"));
                            TicketTemplateResponse after = ticketTemplateService.update(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                ),
                new McpToolDefinition(
                        "duplicate_ticket_template",
                        "Duplicates an existing ticket template (built-in or custom) into a new editable custom template.",
                        "trips",
                        "CREATE",
                        Set.of(McpScope.TRIPS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Source ticket template ID")
                                .string("name", "Optional custom name for the duplicated template")
                                .build(),
                        (ctx, args) -> {
                            TicketTemplateResponse created = ticketTemplateService.duplicate(
                                    McpArgs.longRequired(args, "id"),
                                    McpArgs.str(args, "name")
                            );
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "set_default_ticket_template",
                        "Sets a ticket template as the default template for its tripType.",
                        "trips",
                        "UPDATE",
                        Set.of(McpScope.TRIPS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Ticket template ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            TicketTemplateResponse before = ticketTemplateService.getById(id);
                            TicketTemplateResponse after = ticketTemplateService.setDefault(id);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                ),
                new McpToolDefinition(
                        "reset_ticket_template",
                        "Resets a built-in ticket template back to its factory default layout, aspect ratio, and background.",
                        "trips",
                        "UPDATE",
                        Set.of(McpScope.TRIPS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Built-in ticket template ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            TicketTemplateResponse before = ticketTemplateService.getById(id);
                            TicketTemplateResponse after = ticketTemplateService.resetBuiltIn(id);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                )
        );
    }

    @Override
    public String module() {
        return "ticket_template";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.TRIPS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        TicketTemplate template = ticketTemplateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket template not found: " + id));
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("id", template.getId());
        details.put("name", template.getName());
        details.put("tripType", template.getTripType() != null ? template.getTripType().name() : null);
        details.put("builtIn", template.isBuiltIn());
        details.put("isDefault", template.isDefault());
        if (template.isBuiltIn()) {
            return McpDeletePreview.blocked(template.getName(), details, "Built-in ticket templates cannot be deleted");
        }
        if (tripRecordRepository.existsByTemplateId(id)) {
            return McpDeletePreview.blocked(template.getName(), details, "Ticket template is in use by existing trip records");
        }
        return McpDeletePreview.allowed(template.getName(), details, List.of());
    }

    @Override
    public Object captureSnapshot(Long id) {
        return ticketTemplateService.getById(id);
    }

    @Override
    public void executeDelete(Long id) {
        ticketTemplateService.delete(id);
    }

    private TripType parseTripType(String value) {
        if (value == null || value.isBlank()) return null;
        return TripType.valueOf(value.trim().toUpperCase());
    }
}
