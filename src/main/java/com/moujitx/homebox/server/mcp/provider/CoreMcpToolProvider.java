package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.mcp.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class CoreMcpToolProvider implements McpToolProvider {

    private final McpDeleteService deleteService;
    private final McpAttachmentService attachmentService;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "prepare_delete",
                        "Step 1 of two-phase hard deletion. Inspects the target record, checks deletion blockers, "
                                + "and returns a human-readable summary plus a 5-minute single-use confirmToken. "
                                + "Does NOT delete anything. Always present the summary to the user and obtain explicit confirmation before calling confirm_delete.",
                        "core",
                        "PREPARE_DELETE",
                        Set.of(),
                        McpSchemaBuilder.object()
                                .stringRequired("module", "Target module name (e.g., trip, ticket_template, invoice, asset, subscription, subscription_record, good, good_item, book, book_series, document, visit_record, visit_examination, visit_lab_test, visit_prescription, medication)")
                                .integerRequired("id", "Numeric ID of the record to delete")
                                .build(),
                        (ctx, args) -> deleteService.prepareDelete(
                                ctx,
                                McpArgs.strRequired(args, "module"),
                                McpArgs.longRequired(args, "id")
                        )
                ),
                new McpToolDefinition(
                        "confirm_delete",
                        "Step 2 of two-phase hard deletion. Permanently deletes the record and its associated files using a valid confirmToken from prepare_delete. "
                                + "ONLY call this after the user has explicitly confirmed deletion of the summarized item.",
                        "core",
                        "CONFIRM_DELETE",
                        Set.of(),
                        McpSchemaBuilder.object()
                                .stringRequired("confirmToken", "Single-use confirmation token returned by prepare_delete")
                                .build(),
                        (ctx, args) -> deleteService.confirmDelete(
                                ctx,
                                McpArgs.strRequired(args, "confirmToken")
                        )
                ),
                new McpToolDefinition(
                        "upload_attachment",
                        "Uploads an attachment, picture, or ticket template background to an existing HomeBox record via external URL or Base64 payload. "
                                + "Workflow best practice: first extract structured fields and create the record via create_*, "
                                + "then call upload_attachment only when retaining the original file/image is useful.",
                        "files",
                        "UPLOAD",
                        Set.of(McpScope.FILES_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringEnum("module", "Target record module", List.of("trip", "ticket_template", "invoice", "asset", "subscription_record", "good", "book", "document", "visit", "visit_examination", "visit_lab_test", "visit_prescription"), true)
                                .integerRequired("targetId", "Numeric ID of the existing target record")
                                .stringEnum("sourceType", "Upload source type: 'url' (HTTP/HTTPS download) or 'base64'", List.of("url", "base64"), true)
                                .string("url", "Public HTTP/HTTPS URL to download the file from (required when sourceType='url')")
                                .string("base64Data", "Base64-encoded file bytes or data URI (required when sourceType='base64', max 15MB)")
                                .stringRequired("filename", "Filename with extension (e.g., ticket.jpg, receipt.pdf)")
                                .stringEnum("purpose", "Upload purpose: 'attachment' (default) or 'picture' (supported by trip, asset, good, book, ticket_template)", List.of("attachment", "picture"), false)
                                .build(),
                        (ctx, args) -> attachmentService.uploadAttachment(
                                ctx,
                                McpArgs.strRequired(args, "module"),
                                McpArgs.longRequired(args, "targetId"),
                                McpArgs.strRequired(args, "sourceType"),
                                McpArgs.str(args, "url"),
                                McpArgs.str(args, "base64Data"),
                                McpArgs.strRequired(args, "filename"),
                                McpArgs.str(args, "purpose")
                        )
                )
        );
    }
}
