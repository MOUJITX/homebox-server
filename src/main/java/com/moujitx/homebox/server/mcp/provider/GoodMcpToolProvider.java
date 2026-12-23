package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateGoodItemRequest;
import com.moujitx.homebox.server.dto.request.CreateGoodRequest;
import com.moujitx.homebox.server.dto.request.UpdateGoodItemRequest;
import com.moujitx.homebox.server.dto.request.UpdateGoodRequest;
import com.moujitx.homebox.server.dto.response.GoodDetailResponse;
import com.moujitx.homebox.server.dto.response.GoodItemResponse;
import com.moujitx.homebox.server.entity.GoodBrand;
import com.moujitx.homebox.server.entity.GoodCategory;
import com.moujitx.homebox.server.enums.GoodStatus;
import com.moujitx.homebox.server.enums.ItemStatus;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.GoodBrandRepository;
import com.moujitx.homebox.server.repository.GoodCategoryRepository;
import com.moujitx.homebox.server.service.GoodItemService;
import com.moujitx.homebox.server.service.GoodService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.*;

@Component
@RequiredArgsConstructor
public class GoodMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private static final List<String> GOOD_STATUSES = Arrays.stream(GoodStatus.values()).map(Enum::name).toList();
    private static final List<String> ITEM_STATUSES = Arrays.stream(ItemStatus.values()).map(Enum::name).toList();

    private final GoodService goodService;
    private final GoodItemService goodItemService;
    private final GoodCategoryRepository categoryRepository;
    private final GoodBrandRepository brandRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_goods",
                        "Lists goods/consumables (expiration management) with optional search, category, brand, status, and itemStatus (EXPIRED, EXPIRING_SOON, IN_USE, EXHAUSTED) filters.",
                        "goods",
                        "READ",
                        Set.of(McpScope.GOODS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .string("search", "Search keyword (product name, barcode)")
                                .integer("categoryId", "Good category ID")
                                .string("categoryName", "Good category name (auto-resolved)")
                                .integer("brandId", "Brand ID")
                                .string("brandName", "Brand name (auto-resolved)")
                                .stringEnum("status", "Filter by good status", GOOD_STATUSES, false)
                                .stringEnum("itemStatus", "Filter by batch item expiration status", ITEM_STATUSES, false)
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 20, max 50)")
                                .build(),
                        (ctx, args) -> {
                            String search = McpArgs.str(args, "search");
                            Long categoryId = resolveCategoryId(args, false);
                            Long brandId = resolveBrandId(args, false);
                            GoodStatus status = parseEnum(GoodStatus.class, McpArgs.str(args, "status"), "status");
                            ItemStatus itemStatus = parseEnum(ItemStatus.class, McpArgs.str(args, "itemStatus"), "itemStatus");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            return McpToolResult.of(goodService.getGoods(
                                    search, categoryId, brandId, status, itemStatus,
                                    PageRequest.of(page, size, Sort.by("createdAt").descending())
                            ));
                        }
                ),
                new McpToolDefinition(
                        "get_good_detail",
                        "Gets full details of a good/consumable including all stock batch items (GoodItem) and their expiration dates.",
                        "goods",
                        "READ",
                        Set.of(McpScope.GOODS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Good ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            GoodDetailResponse detail = goodService.getGoodById(id);
                            List<GoodItemResponse> items = goodItemService.getItemsByGoodId(id, null);
                            Map<String, Object> combined = new LinkedHashMap<>();
                            combined.put("good", detail);
                            combined.put("items", items);
                            return McpToolResult.of(combined, String.valueOf(id), null, null);
                        }
                ),
                new McpToolDefinition(
                        "create_good",
                        "Creates a new good/consumable entry. Supports categoryName and brandName auto-matching.",
                        "goods",
                        "CREATE",
                        Set.of(McpScope.GOODS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("productName", "Product name")
                                .string("barcode", "Unique product barcode (auto-generated placeholder if omitted)")
                                .integer("categoryId", "Good category ID (or provide categoryName)")
                                .string("categoryName", "Good category name (auto-matched)")
                                .integer("brandId", "Brand ID (or provide brandName)")
                                .string("brandName", "Brand name (auto-matched)")
                                .integer("expiringSoonDays", "Days before expiry to flag as expiring soon")
                                .build(),
                        (ctx, args) -> {
                            CreateGoodRequest req = new CreateGoodRequest();
                            req.setProductName(McpArgs.strRequired(args, "productName"));
                            String barcode = McpArgs.str(args, "barcode");
                            req.setBarcode(barcode != null ? barcode : "MCP-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(Locale.ROOT));
                            req.setCategoryId(resolveCategoryId(args, true));
                            req.setBrandId(resolveBrandId(args, true));
                            req.setExpiringSoonDays(McpArgs.intVal(args, "expiringSoonDays", null));

                            GoodDetailResponse created = goodService.createGood(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_good",
                        "Updates an existing good/consumable by ID.",
                        "goods",
                        "UPDATE",
                        Set.of(McpScope.GOODS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Good ID")
                                .string("productName", "Product name")
                                .string("barcode", "Barcode")
                                .integer("categoryId", "Good category ID")
                                .string("categoryName", "Good category name")
                                .integer("brandId", "Brand ID")
                                .string("brandName", "Brand name")
                                .integer("expiringSoonDays", "Days before expiry to flag as expiring soon")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            GoodDetailResponse before = goodService.getGoodById(id);

                            UpdateGoodRequest req = new UpdateGoodRequest();
                            req.setProductName(McpArgs.str(args, "productName"));
                            req.setBarcode(McpArgs.str(args, "barcode"));
                            req.setCategoryId(resolveCategoryId(args, false));
                            req.setBrandId(resolveBrandId(args, false));
                            req.setExpiringSoonDays(McpArgs.intVal(args, "expiringSoonDays", null));

                            GoodDetailResponse after = goodService.updateGood(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                ),
                new McpToolDefinition(
                        "add_good_item",
                        "Adds one or more stock batch items with production/expiration dates under an existing good.",
                        "goods",
                        "CREATE",
                        Set.of(McpScope.GOODS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("goodId", "Parent good ID")
                                .string("productDate", "Production date (YYYY-MM-DD)")
                                .string("expirationDate", "Expiration date (YYYY-MM-DD)")
                                .integer("lifeDays", "Shelf life in days (optional if expirationDate provided)")
                                .bool("inUse", "Whether currently in use / opened")
                                .integer("quantity", "Number of items to add (default 1)")
                                .build(),
                        (ctx, args) -> {
                            Long goodId = McpArgs.longRequired(args, "goodId");
                            CreateGoodItemRequest req = new CreateGoodItemRequest();
                            req.setProductDate(McpArgs.date(args, "productDate"));
                            req.setExpirationDate(McpArgs.date(args, "expirationDate"));
                            req.setLifeDays(McpArgs.intVal(args, "lifeDays", null));
                            req.setInUse(McpArgs.boolVal(args, "inUse"));
                            req.setQuantity(McpArgs.intVal(args, "quantity", 1));

                            List<GoodItemResponse> created = goodItemService.createItem(goodId, req);
                            return McpToolResult.of(created, String.valueOf(goodId), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_good_item",
                        "Updates a specific stock batch item (e.g., mark inUse=false when exhausted or update expirationDate).",
                        "goods",
                        "UPDATE",
                        Set.of(McpScope.GOODS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("goodId", "Parent good ID")
                                .integerRequired("itemId", "Good item ID")
                                .string("productDate", "Production date (YYYY-MM-DD)")
                                .string("expirationDate", "Expiration date (YYYY-MM-DD)")
                                .integer("lifeDays", "Shelf life in days")
                                .bool("inUse", "Whether still in use (false = exhausted)")
                                .build(),
                        (ctx, args) -> {
                            Long goodId = McpArgs.longRequired(args, "goodId");
                            Long itemId = McpArgs.longRequired(args, "itemId");
                            UpdateGoodItemRequest req = new UpdateGoodItemRequest();
                            req.setProductDate(McpArgs.date(args, "productDate"));
                            req.setExpirationDate(McpArgs.date(args, "expirationDate"));
                            req.setLifeDays(McpArgs.intVal(args, "lifeDays", null));
                            req.setInUse(McpArgs.boolVal(args, "inUse"));

                            GoodItemResponse updated = goodItemService.updateItem(goodId, itemId, req);
                            return McpToolResult.of(updated, String.valueOf(itemId), null, updated);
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
            List<GoodCategory> all = categoryRepository.findAll();
            return all.stream()
                    .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(name))
                    .map(GoodCategory::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Good category not found: '" + name + "'. Available: "
                                    + all.stream().map(GoodCategory::getName).toList()));
        }
        if (required) throw new IllegalArgumentException("Either categoryId or categoryName is required");
        return null;
    }

    private Long resolveBrandId(JsonNode args, boolean required) {
        Long id = McpArgs.longVal(args, "brandId");
        if (id != null) return id;
        String name = McpArgs.str(args, "brandName");
        if (name != null) {
            List<GoodBrand> all = brandRepository.findAll();
            return all.stream()
                    .filter(b -> b.getBrandName() != null && b.getBrandName().equalsIgnoreCase(name))
                    .map(GoodBrand::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Good brand not found: '" + name + "'. Available: "
                                    + all.stream().map(GoodBrand::getBrandName).toList()));
        }
        if (required) throw new IllegalArgumentException("Either brandId or brandName is required");
        return null;
    }

    @Override
    public String module() {
        return "good";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.GOODS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        GoodDetailResponse good = goodService.getGoodById(id);
        List<GoodItemResponse> items = goodItemService.getItemsByGoodId(id, null);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("productName", good.getProductName());
        details.put("category", good.getCategoryName());
        details.put("brand", good.getBrandName());
        details.put("itemCount", items.size());
        List<String> warnings = new ArrayList<>();
        if (!items.isEmpty()) {
            warnings.add("Will also permanently delete " + items.size() + " stock batch item(s).");
        }
        return McpDeletePreview.allowed(good.getProductName(), details, warnings);
    }

    @Override
    public Object captureSnapshot(Long id) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("good", goodService.getGoodById(id));
        snap.put("items", goodItemService.getItemsByGoodId(id, null));
        return snap;
    }

    @Override
    public void executeDelete(Long id) {
        goodService.deleteGood(id);
    }
}
