package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateInvoiceRequest;
import com.moujitx.homebox.server.dto.request.UpdateInvoiceRequest;
import com.moujitx.homebox.server.dto.response.InvoiceDetailResponse;
import com.moujitx.homebox.server.enums.InvoiceStatus;
import com.moujitx.homebox.server.enums.InvoiceType;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.service.InvoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

@Component
@RequiredArgsConstructor
public class InvoiceMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private static final List<String> INVOICE_TYPES = Arrays.stream(InvoiceType.values()).map(Enum::name).toList();
    private static final List<String> INVOICE_STATUSES = Arrays.stream(InvoiceStatus.values()).map(Enum::name).toList();

    private final InvoiceService invoiceService;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_invoices",
                        "Lists invoices with optional keyword search, invoiceType, invoiceStatus, buyerName, and sellerName filters.",
                        "invoices",
                        "READ",
                        Set.of(McpScope.INVOICES_READ.getCode()),
                        McpSchemaBuilder.object()
                                .string("search", "Search keyword (invoice number, seller, buyer, remark)")
                                .stringEnum("invoiceType", "Filter by invoice type", INVOICE_TYPES, false)
                                .stringEnum("invoiceStatus", "Filter by invoice status", INVOICE_STATUSES, false)
                                .string("buyerName", "Filter by buyer name")
                                .string("sellerName", "Filter by seller name")
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 20, max 50)")
                                .build(),
                        (ctx, args) -> {
                            String search = McpArgs.str(args, "search");
                            InvoiceType type = parseEnum(InvoiceType.class, McpArgs.str(args, "invoiceType"), "invoiceType");
                            InvoiceStatus status = parseEnum(InvoiceStatus.class, McpArgs.str(args, "invoiceStatus"), "invoiceStatus");
                            String buyer = McpArgs.str(args, "buyerName");
                            String seller = McpArgs.str(args, "sellerName");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            return McpToolResult.of(invoiceService.getInvoices(
                                    search, type, status, buyer, seller,
                                    PageRequest.of(page, size, Sort.by("invoiceDate").descending())
                            ));
                        }
                ),
                new McpToolDefinition(
                        "get_invoice_detail",
                        "Gets full details of an invoice including linked assets, goods, books, trips, visits, and attachments.",
                        "invoices",
                        "READ",
                        Set.of(McpScope.INVOICES_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Invoice ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            return McpToolResult.of(invoiceService.getInvoiceById(id), String.valueOf(id), null, null);
                        }
                ),
                new McpToolDefinition(
                        "create_invoice",
                        "Creates a new structured invoice record. After creation, optionally call upload_attachment(module='invoice', targetId=...) if retaining the original file is needed.",
                        "invoices",
                        "CREATE",
                        Set.of(McpScope.INVOICES_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringEnum("invoiceType", "Invoice type", INVOICE_TYPES, true)
                                .number("totalAmount", "Total invoice amount (required)")
                                .string("invoiceNumber", "Invoice number")
                                .string("invoiceDate", "Invoice date (YYYY-MM-DD)")
                                .stringEnum("invoiceStatus", "Invoice status (default NORMAL)", INVOICE_STATUSES, false)
                                .string("sellerName", "Seller name")
                                .string("sellerTaxId", "Seller tax ID")
                                .string("buyerName", "Buyer name")
                                .string("buyerTaxId", "Buyer tax ID")
                                .number("amount", "Amount excluding tax")
                                .number("taxAmount", "Tax amount")
                                .string("remark", "Remark")
                                .build(),
                        (ctx, args) -> {
                            BigDecimal totalAmount = McpArgs.decimal(args, "totalAmount");
                            if (totalAmount == null) {
                                throw new IllegalArgumentException("totalAmount is required");
                            }
                            CreateInvoiceRequest req = new CreateInvoiceRequest();
                            req.setInvoiceType(parseEnum(InvoiceType.class, McpArgs.strRequired(args, "invoiceType"), "invoiceType"));
                            req.setTotalAmount(totalAmount);
                            req.setInvoiceNumber(McpArgs.str(args, "invoiceNumber"));
                            req.setInvoiceDate(McpArgs.date(args, "invoiceDate"));
                            req.setInvoiceStatus(parseEnum(InvoiceStatus.class, McpArgs.str(args, "invoiceStatus"), "invoiceStatus"));
                            req.setSellerName(McpArgs.str(args, "sellerName"));
                            req.setSellerTaxId(McpArgs.str(args, "sellerTaxId"));
                            req.setBuyerName(McpArgs.str(args, "buyerName"));
                            req.setBuyerTaxId(McpArgs.str(args, "buyerTaxId"));
                            req.setAmount(McpArgs.decimal(args, "amount"));
                            req.setTaxAmount(McpArgs.decimal(args, "taxAmount"));
                            req.setRemark(McpArgs.str(args, "remark"));

                            InvoiceDetailResponse created = invoiceService.createInvoice(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_invoice",
                        "Updates an existing invoice record by ID. Only provided fields will be updated.",
                        "invoices",
                        "UPDATE",
                        Set.of(McpScope.INVOICES_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Invoice ID")
                                .stringEnum("invoiceType", "Invoice type", INVOICE_TYPES, false)
                                .stringEnum("invoiceStatus", "Invoice status", INVOICE_STATUSES, false)
                                .string("invoiceNumber", "Invoice number")
                                .string("invoiceDate", "Invoice date (YYYY-MM-DD)")
                                .string("sellerName", "Seller name")
                                .string("sellerTaxId", "Seller tax ID")
                                .string("buyerName", "Buyer name")
                                .string("buyerTaxId", "Buyer tax ID")
                                .number("amount", "Amount excluding tax")
                                .number("taxAmount", "Tax amount")
                                .number("totalAmount", "Total amount")
                                .string("remark", "Remark")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            InvoiceDetailResponse before = invoiceService.getInvoiceById(id);

                            UpdateInvoiceRequest req = new UpdateInvoiceRequest();
                            req.setInvoiceNumber(McpArgs.str(args, "invoiceNumber"));
                            req.setInvoiceDate(McpArgs.date(args, "invoiceDate"));
                            req.setInvoiceType(parseEnum(InvoiceType.class, McpArgs.str(args, "invoiceType"), "invoiceType"));
                            req.setInvoiceStatus(parseEnum(InvoiceStatus.class, McpArgs.str(args, "invoiceStatus"), "invoiceStatus"));
                            req.setSellerName(McpArgs.str(args, "sellerName"));
                            req.setSellerTaxId(McpArgs.str(args, "sellerTaxId"));
                            req.setBuyerName(McpArgs.str(args, "buyerName"));
                            req.setBuyerTaxId(McpArgs.str(args, "buyerTaxId"));
                            req.setAmount(McpArgs.decimal(args, "amount"));
                            req.setTaxAmount(McpArgs.decimal(args, "taxAmount"));
                            req.setTotalAmount(McpArgs.decimal(args, "totalAmount"));
                            req.setRemark(McpArgs.str(args, "remark"));

                            InvoiceDetailResponse after = invoiceService.updateInvoice(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                )
        );
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumClass, String value, String field) {
        if (value == null) return null;
        try {
            return Enum.valueOf(enumClass, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid " + field + ": " + value);
        }
    }

    @Override
    public String module() {
        return "invoice";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.INVOICES_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        InvoiceDetailResponse inv = invoiceService.getInvoiceById(id);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("invoiceNumber", inv.getInvoiceNumber());
        details.put("invoiceType", inv.getInvoiceType());
        details.put("invoiceDate", inv.getInvoiceDate());
        details.put("sellerName", inv.getSellerName());
        details.put("totalAmount", inv.getTotalAmount());
        List<String> warnings = new ArrayList<>();
        if (inv.getAttachments() != null && !inv.getAttachments().isEmpty()) {
            warnings.add("Will also permanently delete " + inv.getAttachments().size() + " attachment(s) if unused.");
        }
        String title = (inv.getSellerName() != null ? inv.getSellerName() : "Invoice")
                + " (" + (inv.getInvoiceNumber() != null ? inv.getInvoiceNumber() : "#" + id) + ")";
        return McpDeletePreview.allowed(title, details, warnings);
    }

    @Override
    public Object captureSnapshot(Long id) {
        return invoiceService.getInvoiceById(id);
    }

    @Override
    public void executeDelete(Long id) {
        invoiceService.deleteInvoice(id);
    }
}
