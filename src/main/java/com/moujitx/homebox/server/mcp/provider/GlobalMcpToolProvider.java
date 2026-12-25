package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.*;
import com.moujitx.homebox.server.service.DashboardService;
import com.moujitx.homebox.server.service.SearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@RequiredArgsConstructor
public class GlobalMcpToolProvider implements McpToolProvider {

    private final SearchService searchService;
    private final DashboardService dashboardService;
    private final AssetCategoryRepository assetCategoryRepository;
    private final AssetPlaceRepository assetPlaceRepository;
    private final AssetStoreRepository assetStoreRepository;
    private final PlatformRepository platformRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final TicketTemplateRepository ticketTemplateRepository;
    private final GoodCategoryRepository goodCategoryRepository;
    private final GoodBrandRepository goodBrandRepository;
    private final BookCategoryRepository bookCategoryRepository;
    private final BookLocationRepository bookLocationRepository;
    private final BookSeriesRepository bookSeriesRepository;
    private final DocumentCategoryRepository documentCategoryRepository;
    private final MedicalInstitutionRepository medicalInstitutionRepository;
    private final MedicationReminderRepository medicationReminderRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "search_homebox",
                        "Full-text search across HomeBox indexed files and attachments via Elasticsearch. "
                                + "Useful as the first entry point for open-ended questions across documents, invoices, and attachments.",
                        "search",
                        "READ",
                        Set.of(McpScope.SEARCH_READ.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("query", "Search keywords")
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 15, max 50)")
                                .build(),
                        (ctx, args) -> {
                            String query = McpArgs.strRequired(args, "query");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 15)));
                            return McpToolResult.of(searchService.search(query, page, size));
                        }
                ),
                new McpToolDefinition(
                        "get_dashboard_summary",
                        "Returns the HomeBox overview dashboard summary including asset totals, expiring goods, subscriptions, and recent statistics.",
                        "dashboard",
                        "READ",
                        Set.of(McpScope.DASHBOARD_READ.getCode()),
                        McpSchemaBuilder.object().build(),
                        (ctx, args) -> McpToolResult.of(dashboardService.getDashboard())
                ),
                new McpToolDefinition(
                        "list_dictionaries",
                        "Lists lookup dictionaries (categories, locations, stores, brands, platforms, payment methods, ticket templates, medical institutions, medications) "
                                + "so you can resolve names or IDs before creating/updating records.",
                        "search",
                        "READ",
                        Set.of(),
                        McpSchemaBuilder.object()
                                .stringEnum(
                                        "type",
                                        "Dictionary type to list",
                                        List.of(
                                                "asset_category", "asset_place", "asset_store",
                                                "platform", "payment_method", "ticket_template",
                                                "good_category", "good_brand",
                                                "book_category", "book_location", "book_series",
                                                "document_category",
                                                "medical_institution", "medication"
                                        ),
                                        true
                                )
                                .build(),
                        (ctx, args) -> {
                            String type = McpArgs.strRequired(args, "type").toLowerCase(Locale.ROOT);
                            List<Map<String, Object>> items = switch (type) {
                                case "asset_category" -> {
                                    ctx.requireScope(McpScope.ASSETS_READ.getCode());
                                    yield assetCategoryRepository.findAll().stream()
                                            .map(c -> mapItem(c.getId(), c.getName(), null)).toList();
                                }
                                case "asset_place" -> {
                                    ctx.requireScope(McpScope.ASSETS_READ.getCode());
                                    yield assetPlaceRepository.findAll().stream()
                                            .map(p -> mapItem(p.getId(), p.getName(), null)).toList();
                                }
                                case "asset_store" -> {
                                    ctx.requireScope(McpScope.ASSETS_READ.getCode());
                                    yield assetStoreRepository.findAll().stream()
                                            .map(s -> mapItem(s.getId(), s.getName(), null)).toList();
                                }
                                case "platform" -> {
                                    ctx.requireScope(McpScope.SUBSCRIPTIONS_READ.getCode());
                                    yield platformRepository.findAll().stream()
                                            .map(p -> mapItem(p.getId(), p.getName(), null)).toList();
                                }
                                case "payment_method" -> {
                                    ctx.requireScope(McpScope.SUBSCRIPTIONS_READ.getCode());
                                    yield paymentMethodRepository.findAll().stream()
                                            .map(p -> mapItem(p.getId(), p.getName(), null)).toList();
                                }
                                case "ticket_template" -> {
                                    ctx.requireScope(McpScope.TRIPS_READ.getCode());
                                    yield ticketTemplateRepository.findAll().stream()
                                            .map(t -> mapItem(t.getId(), t.getName(),
                                                    t.getTripType() != null ? t.getTripType().name() : null))
                                            .toList();
                                }
                                case "good_category" -> {
                                    ctx.requireScope(McpScope.GOODS_READ.getCode());
                                    yield goodCategoryRepository.findAll().stream()
                                            .map(c -> mapItem(c.getId(), c.getName(), null)).toList();
                                }
                                case "good_brand" -> {
                                    ctx.requireScope(McpScope.GOODS_READ.getCode());
                                    yield goodBrandRepository.findAll().stream()
                                            .map(b -> mapItem(b.getId(), b.getBrandName(), b.getCompanyName())).toList();
                                }
                                case "book_category" -> {
                                    ctx.requireScope(McpScope.BOOKS_READ.getCode());
                                    yield bookCategoryRepository.findAll().stream()
                                            .map(c -> mapItem(c.getId(), c.getName(), null)).toList();
                                }
                                case "book_location" -> {
                                    ctx.requireScope(McpScope.BOOKS_READ.getCode());
                                    yield bookLocationRepository.findAll().stream()
                                            .map(l -> mapItem(l.getId(), l.getName(), null)).toList();
                                }
                                case "book_series" -> {
                                    ctx.requireScope(McpScope.BOOKS_READ.getCode());
                                    yield bookSeriesRepository.findAll().stream()
                                            .map(s -> mapItem(s.getId(), s.getName(), null)).toList();
                                }
                                case "document_category" -> {
                                    ctx.requireScope(McpScope.DOCUMENTS_READ.getCode());
                                    yield documentCategoryRepository.findAll().stream()
                                            .map(c -> mapItem(c.getId(), c.getName(), null)).toList();
                                }
                                case "medical_institution" -> {
                                    ctx.requireScope(McpScope.MEDICAL_READ.getCode());
                                    yield medicalInstitutionRepository.findAll().stream()
                                            .map(m -> mapItem(m.getId(), m.getName(), null)).toList();
                                }
                                case "medication" -> {
                                    ctx.requireScope(McpScope.MEDICAL_READ.getCode());
                                    yield medicationReminderRepository.findAll().stream()
                                            .map(m -> mapItem(
                                                    m.getId(),
                                                    m.getGood() != null ? m.getGood().getProductName() : "Medication #" + m.getId(),
                                                    m.getDosageQuantity() != null ? m.getDosageQuantity() + " " + Objects.toString(m.getDosageUnit(), "") : null
                                            )).toList();
                                }
                                default -> throw new IllegalArgumentException("Unknown dictionary type: " + type);
                            };
                            return McpToolResult.of(Map.of("type", type, "items", items));
                        }
                ),
                new McpToolDefinition(
                        "create_dictionary_item",
                        "Creates a new dictionary/reference entry (category, brand, place, store, platform, payment method, or medical institution) when not yet present in list_dictionaries. Requires the target module's write scope.",
                        "search",
                        "CREATE",
                        Set.of(),
                        McpSchemaBuilder.object()
                                .stringEnum("type", "Dictionary type to create", List.of(
                                        "asset_category", "asset_place", "asset_store",
                                        "platform", "payment_method",
                                        "good_category", "good_brand",
                                        "book_category", "book_location",
                                        "document_category", "medical_institution"
                                ), true)
                                .stringRequired("name", "Entry name (or brandName for good_brand)")
                                .string("extra", "Optional secondary field: description, channel (asset_store), website (platform), companyName (good_brand), or note (medical_institution)")
                                .string("key", "Optional unique key for book_category (auto-generated if omitted)")
                                .bool("serialized", "Optional flag for book_category indicating whether books in this category are serialized periodicals (default false)")
                                .build(),
                        (ctx, args) -> {
                            String type = McpArgs.strRequired(args, "type").toLowerCase(Locale.ROOT);
                            String name = McpArgs.strRequired(args, "name");
                            String extra = McpArgs.str(args, "extra");
                            Map<String, Object> created = switch (type) {
                                case "asset_category" -> {
                                    ctx.requireScope(McpScope.ASSETS_WRITE.getCode());
                                    var saved = assetCategoryRepository.save(new com.moujitx.homebox.server.entity.AssetCategory(name, extra));
                                    yield mapItem(saved.getId(), saved.getName(), saved.getDescription());
                                }
                                case "asset_place" -> {
                                    ctx.requireScope(McpScope.ASSETS_WRITE.getCode());
                                    var saved = assetPlaceRepository.save(new com.moujitx.homebox.server.entity.AssetPlace(name, extra));
                                    yield mapItem(saved.getId(), saved.getName(), saved.getDescription());
                                }
                                case "asset_store" -> {
                                    ctx.requireScope(McpScope.ASSETS_WRITE.getCode());
                                    var saved = assetStoreRepository.save(new com.moujitx.homebox.server.entity.AssetStore(name, extra));
                                    yield mapItem(saved.getId(), saved.getName(), saved.getChannel());
                                }
                                case "platform" -> {
                                    ctx.requireScope(McpScope.SUBSCRIPTIONS_WRITE.getCode());
                                    var entity = new com.moujitx.homebox.server.entity.Platform();
                                    entity.setName(name);
                                    entity.setWebsite(extra);
                                    var saved = platformRepository.save(entity);
                                    yield mapItem(saved.getId(), saved.getName(), saved.getWebsite());
                                }
                                case "payment_method" -> {
                                    ctx.requireScope(McpScope.SUBSCRIPTIONS_WRITE.getCode());
                                    var entity = new com.moujitx.homebox.server.entity.PaymentMethod();
                                    entity.setName(name);
                                    var saved = paymentMethodRepository.save(entity);
                                    yield mapItem(saved.getId(), saved.getName(), null);
                                }
                                case "good_category" -> {
                                    ctx.requireScope(McpScope.GOODS_WRITE.getCode());
                                    var saved = goodCategoryRepository.save(new com.moujitx.homebox.server.entity.GoodCategory(name, extra));
                                    yield mapItem(saved.getId(), saved.getName(), saved.getDescription());
                                }
                                case "good_brand" -> {
                                    ctx.requireScope(McpScope.GOODS_WRITE.getCode());
                                    var saved = goodBrandRepository.save(new com.moujitx.homebox.server.entity.GoodBrand(name, extra));
                                    yield mapItem(saved.getId(), saved.getBrandName(), saved.getCompanyName());
                                }
                                case "book_category" -> {
                                    ctx.requireScope(McpScope.BOOKS_WRITE.getCode());
                                    String key = McpArgs.str(args, "key");
                                    if (key == null) {
                                        key = "cat-" + UUID.randomUUID().toString().substring(0, 8);
                                    }
                                    boolean serialized = Boolean.TRUE.equals(McpArgs.boolVal(args, "serialized"));
                                    var saved = bookCategoryRepository.save(new com.moujitx.homebox.server.entity.BookCategory(name, key, serialized, extra));
                                    yield mapItem(saved.getId(), saved.getName(), saved.getKey());
                                }
                                case "book_location" -> {
                                    ctx.requireScope(McpScope.BOOKS_WRITE.getCode());
                                    var saved = bookLocationRepository.save(new com.moujitx.homebox.server.entity.BookLocation(name, extra));
                                    yield mapItem(saved.getId(), saved.getName(), saved.getDescription());
                                }
                                case "document_category" -> {
                                    ctx.requireScope(McpScope.DOCUMENTS_WRITE.getCode());
                                    var saved = documentCategoryRepository.save(new com.moujitx.homebox.server.entity.DocumentCategory(name, extra));
                                    yield mapItem(saved.getId(), saved.getName(), saved.getDescription());
                                }
                                case "medical_institution" -> {
                                    ctx.requireScope(McpScope.MEDICAL_WRITE.getCode());
                                    var entity = new com.moujitx.homebox.server.entity.MedicalInstitution();
                                    entity.setName(name);
                                    entity.setNote(extra);
                                    var saved = medicalInstitutionRepository.save(entity);
                                    yield mapItem(saved.getId(), saved.getName(), saved.getNote());
                                }
                                default -> throw new IllegalArgumentException("Unsupported dictionary type for creation: " + type);
                            };
                            Map<String, Object> result = Map.of("type", type, "item", created);
                            return McpToolResult.of(result, String.valueOf(created.get("id")), null, result);
                        }
                )
        );
    }

    private Map<String, Object> mapItem(Long id, String name, String extra) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        if (extra != null) {
            m.put("extra", extra);
        }
        return m;
    }
}
