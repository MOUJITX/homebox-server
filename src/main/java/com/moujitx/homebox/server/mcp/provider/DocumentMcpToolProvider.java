package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateDocumentRequest;
import com.moujitx.homebox.server.dto.request.UpdateDocumentRequest;
import com.moujitx.homebox.server.dto.response.DocumentDetailResponse;
import com.moujitx.homebox.server.entity.DocumentCategory;
import com.moujitx.homebox.server.enums.DocumentStatus;
import com.moujitx.homebox.server.enums.Importance;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.DocumentCategoryRepository;
import com.moujitx.homebox.server.repository.DocumentRepository;
import com.moujitx.homebox.server.service.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.*;

@Component
@RequiredArgsConstructor
public class DocumentMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private static final List<String> DOC_STATUSES = Arrays.stream(DocumentStatus.values()).map(Enum::name).toList();
    private static final List<String> IMPORTANCES = Arrays.stream(Importance.values()).map(Enum::name).toList();

    private final DocumentService documentService;
    private final DocumentRepository documentRepository;
    private final DocumentCategoryRepository categoryRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_documents",
                        "Lists personal/family archives and documents (certificates, contracts, IDs) with optional search, category, status, and importance filters.",
                        "documents",
                        "READ",
                        Set.of(McpScope.DOCUMENTS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .string("search", "Search keyword (name, document number, holder, issuer, note)")
                                .integer("categoryId", "Document category ID")
                                .string("categoryName", "Document category name (auto-resolved)")
                                .stringEnum("status", "Filter by document status", DOC_STATUSES, false)
                                .stringEnum("importance", "Filter by importance", IMPORTANCES, false)
                                .bool("parentOnly", "If true, only return top-level documents")
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 20, max 50)")
                                .build(),
                        (ctx, args) -> {
                            String search = McpArgs.str(args, "search");
                            Long categoryId = resolveCategoryId(args, false);
                            String status = McpArgs.str(args, "status");
                            String importance = McpArgs.str(args, "importance");
                            Boolean parentOnly = McpArgs.boolVal(args, "parentOnly");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            return McpToolResult.of(documentService.getDocuments(
                                    search, categoryId, status, importance, parentOnly,
                                    PageRequest.of(page, size, Sort.by("createdAt").descending())
                            ));
                        }
                ),
                new McpToolDefinition(
                        "get_document_detail",
                        "Gets full details of a document including attachments, sub-documents, and linked invoices.",
                        "documents",
                        "READ",
                        Set.of(McpScope.DOCUMENTS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Document ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            return McpToolResult.of(documentService.getDocumentById(id), String.valueOf(id), null, null);
                        }
                ),
                new McpToolDefinition(
                        "create_document",
                        "Creates a new document/archive record. Supports categoryName auto-matching.",
                        "documents",
                        "CREATE",
                        Set.of(McpScope.DOCUMENTS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("name", "Document name")
                                .integer("categoryId", "Document category ID (or provide categoryName)")
                                .string("categoryName", "Document category name (auto-matched)")
                                .integer("parentId", "Optional parent document ID")
                                .string("holder", "Document holder name")
                                .string("documentNumber", "Document / certificate number")
                                .string("issuer", "Issuing authority / organization")
                                .string("issueDate", "Issue date (YYYY-MM-DD)")
                                .string("expiryDate", "Expiry date (YYYY-MM-DD)")
                                .stringEnum("status", "Document status (default ACTIVE)", DOC_STATUSES, false)
                                .stringEnum("importance", "Importance level", IMPORTANCES, false)
                                .integer("reminderDays", "Days before expiry to remind")
                                .string("note", "Notes")
                                .build(),
                        (ctx, args) -> {
                            CreateDocumentRequest req = new CreateDocumentRequest();
                            req.setName(McpArgs.strRequired(args, "name"));
                            req.setCategoryId(resolveCategoryId(args, true));
                            req.setParentId(McpArgs.longVal(args, "parentId"));
                            req.setHolder(McpArgs.str(args, "holder"));
                            req.setDocumentNumber(McpArgs.str(args, "documentNumber"));
                            req.setIssuer(McpArgs.str(args, "issuer"));
                            req.setIssueDate(McpArgs.date(args, "issueDate"));
                            req.setExpiryDate(McpArgs.date(args, "expiryDate"));
                            req.setStatus(parseEnum(DocumentStatus.class, McpArgs.str(args, "status"), "status"));
                            req.setImportance(parseEnum(Importance.class, McpArgs.str(args, "importance"), "importance"));
                            req.setReminderDays(McpArgs.intVal(args, "reminderDays", null));
                            req.setNote(McpArgs.str(args, "note"));

                            DocumentDetailResponse created = documentService.createDocument(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_document",
                        "Updates an existing document by ID.",
                        "documents",
                        "UPDATE",
                        Set.of(McpScope.DOCUMENTS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Document ID")
                                .string("name", "Document name")
                                .integer("categoryId", "Document category ID")
                                .string("categoryName", "Document category name")
                                .string("holder", "Document holder")
                                .string("documentNumber", "Document number")
                                .string("issuer", "Issuer")
                                .string("issueDate", "Issue date (YYYY-MM-DD)")
                                .string("expiryDate", "Expiry date (YYYY-MM-DD)")
                                .stringEnum("status", "Document status", DOC_STATUSES, false)
                                .stringEnum("importance", "Importance level", IMPORTANCES, false)
                                .integer("reminderDays", "Reminder days")
                                .string("note", "Notes")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            DocumentDetailResponse before = documentService.getDocumentById(id);

                            UpdateDocumentRequest req = new UpdateDocumentRequest();
                            req.setName(McpArgs.str(args, "name"));
                            req.setCategoryId(resolveCategoryId(args, false));
                            req.setHolder(McpArgs.str(args, "holder"));
                            req.setDocumentNumber(McpArgs.str(args, "documentNumber"));
                            req.setIssuer(McpArgs.str(args, "issuer"));
                            req.setIssueDate(McpArgs.date(args, "issueDate"));
                            req.setExpiryDate(McpArgs.date(args, "expiryDate"));
                            req.setStatus(parseEnum(DocumentStatus.class, McpArgs.str(args, "status"), "status"));
                            req.setImportance(parseEnum(Importance.class, McpArgs.str(args, "importance"), "importance"));
                            req.setReminderDays(McpArgs.intVal(args, "reminderDays", null));
                            req.setNote(McpArgs.str(args, "note"));

                            DocumentDetailResponse after = documentService.updateDocument(id, req);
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

    private Long resolveCategoryId(JsonNode args, boolean required) {
        Long id = McpArgs.longVal(args, "categoryId");
        if (id != null) return id;
        String name = McpArgs.str(args, "categoryName");
        if (name != null) {
            List<DocumentCategory> all = categoryRepository.findAll();
            return all.stream()
                    .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(name))
                    .map(DocumentCategory::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Document category not found: '" + name + "'. Available: "
                                    + all.stream().map(DocumentCategory::getName).toList()));
        }
        if (required) throw new IllegalArgumentException("Either categoryId or categoryName is required");
        return null;
    }

    @Override
    public String module() {
        return "document";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.DOCUMENTS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        DocumentDetailResponse doc = documentService.getDocumentById(id);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name", doc.getName());
        details.put("category", doc.getCategoryName());
        details.put("holder", doc.getHolder());
        details.put("documentNumber", doc.getDocumentNumber());
        details.put("expiryDate", doc.getExpiryDate());

        if (documentRepository.existsByParentId(id)) {
            return McpDeletePreview.blocked(
                    doc.getName(),
                    details,
                    "Cannot delete document that still has sub-documents. Delete all sub-documents first."
            );
        }

        List<String> warnings = new ArrayList<>();
        if (doc.getAttachments() != null && !doc.getAttachments().isEmpty()) {
            warnings.add("Will also permanently delete " + doc.getAttachments().size() + " attachment(s).");
        }
        return McpDeletePreview.allowed(doc.getName(), details, warnings);
    }

    @Override
    public Object captureSnapshot(Long id) {
        return documentService.getDocumentById(id);
    }

    @Override
    public void executeDelete(Long id) {
        documentService.deleteDocument(id);
    }
}
