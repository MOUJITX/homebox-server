package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.response.VisitInvoiceResponse;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.enums.VisitSourceType;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class InvoiceBindingMcpToolProvider implements McpToolProvider {

    private static final List<String> SUPPORTED_MODULES = List.of(
            "trip", "asset", "book", "document", "subscription_record", "visit_record"
    );

    private final TripService tripService;
    private final AssetService assetService;
    private final BookService bookService;
    private final DocumentService documentService;
    private final SubscriptionRecordService subscriptionRecordService;
    private final VisitInvoiceService visitInvoiceService;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "bind_invoice",
                        "Links an existing invoice to a target record (trip, asset, book, document, subscription_record, or visit_record). Requires invoices:write plus the target module's write scope.",
                        "invoices",
                        "UPDATE",
                        Set.of(McpScope.INVOICES_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringEnum("module", "Target module to bind the invoice to", SUPPORTED_MODULES, true)
                                .integerRequired("targetId", "Target record ID (e.g., tripId, assetId, bookId, documentId, subscriptionRecordId, visitId)")
                                .integerRequired("invoiceId", "Invoice ID to bind")
                                .stringEnum("visitSourceType", "Optional for module='visit_record': RECORD (default), EXAMINATION, LAB_TEST, or PRESCRIPTION",
                                        List.of("RECORD", "EXAMINATION", "LAB_TEST", "PRESCRIPTION"), false)
                                .integer("visitSourceId", "Optional for module='visit_record': sub-record ID when visitSourceType is not RECORD")
                                .build(),
                        (ctx, args) -> {
                            String mod = McpArgs.strRequired(args, "module").toLowerCase(Locale.ROOT);
                            Long targetId = McpArgs.longRequired(args, "targetId");
                            Long invoiceId = McpArgs.longRequired(args, "invoiceId");
                            ctx.requireScope(resolveTargetWriteScope(mod));

                            switch (mod) {
                                case "trip" -> tripService.bindInvoice(targetId, invoiceId);
                                case "asset" -> assetService.bindInvoice(targetId, invoiceId);
                                case "book" -> bookService.bindInvoice(targetId, invoiceId);
                                case "document" -> documentService.bindInvoice(targetId, invoiceId);
                                case "subscription_record" -> subscriptionRecordService.bindInvoice(targetId, invoiceId);
                                case "visit_record" -> {
                                    String srcTypeStr = McpArgs.str(args, "visitSourceType");
                                    VisitSourceType sourceType = srcTypeStr != null
                                            ? VisitSourceType.valueOf(srcTypeStr.toUpperCase(Locale.ROOT))
                                            : VisitSourceType.RECORD;
                                    Long sourceId = McpArgs.longVal(args, "visitSourceId");
                                    visitInvoiceService.bind(targetId, invoiceId, sourceType, sourceId != null ? sourceId : targetId);
                                }
                                default -> throw new IllegalArgumentException("Unsupported module for bind_invoice: " + mod);
                            }

                            Map<String, Object> result = new LinkedHashMap<>();
                            result.put("bound", true);
                            result.put("module", mod);
                            result.put("targetId", targetId);
                            result.put("invoiceId", invoiceId);
                            return McpToolResult.of(result, mod + ":" + targetId + "->" + invoiceId, null, result);
                        }
                ),
                new McpToolDefinition(
                        "unbind_invoice",
                        "Unlinks an invoice from a target record (trip, asset, book, document, subscription_record, or visit_record). Does NOT delete the invoice itself. Requires invoices:write plus the target module's write scope.",
                        "invoices",
                        "UPDATE",
                        Set.of(McpScope.INVOICES_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringEnum("module", "Target module to unbind the invoice from", SUPPORTED_MODULES, true)
                                .integerRequired("targetId", "Target record ID")
                                .integerRequired("invoiceId", "Invoice ID to unbind")
                                .build(),
                        (ctx, args) -> {
                            String mod = McpArgs.strRequired(args, "module").toLowerCase(Locale.ROOT);
                            Long targetId = McpArgs.longRequired(args, "targetId");
                            Long invoiceId = McpArgs.longRequired(args, "invoiceId");
                            ctx.requireScope(resolveTargetWriteScope(mod));

                            switch (mod) {
                                case "trip" -> tripService.unbindInvoice(targetId, invoiceId);
                                case "asset" -> assetService.unbindInvoice(targetId, invoiceId);
                                case "book" -> bookService.unbindInvoice(targetId, invoiceId);
                                case "document" -> documentService.unbindInvoice(targetId, invoiceId);
                                case "subscription_record" -> subscriptionRecordService.unbindInvoice(targetId, invoiceId);
                                case "visit_record" -> {
                                    List<VisitInvoiceResponse> links = visitInvoiceService.list(targetId);
                                    VisitInvoiceResponse match = links.stream()
                                            .filter(l -> invoiceId.equals(l.invoiceId()))
                                            .findFirst()
                                            .orElseThrow(() -> new ResourceNotFoundException(
                                                    "Invoice " + invoiceId + " is not bound to visit record " + targetId));
                                    visitInvoiceService.unbind(match.id());
                                }
                                default -> throw new IllegalArgumentException("Unsupported module for unbind_invoice: " + mod);
                            }

                            Map<String, Object> result = new LinkedHashMap<>();
                            result.put("unbound", true);
                            result.put("module", mod);
                            result.put("targetId", targetId);
                            result.put("invoiceId", invoiceId);
                            return McpToolResult.of(result, mod + ":" + targetId + "-x-" + invoiceId, null, result);
                        }
                )
        );
    }

    private String resolveTargetWriteScope(String mod) {
        return switch (mod) {
            case "trip" -> McpScope.TRIPS_WRITE.getCode();
            case "asset" -> McpScope.ASSETS_WRITE.getCode();
            case "book" -> McpScope.BOOKS_WRITE.getCode();
            case "document" -> McpScope.DOCUMENTS_WRITE.getCode();
            case "subscription_record" -> McpScope.SUBSCRIPTIONS_WRITE.getCode();
            case "visit_record" -> McpScope.MEDICAL_WRITE.getCode();
            default -> throw new IllegalArgumentException("Unsupported module: " + mod);
        };
    }
}
