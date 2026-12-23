package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateAssetRequest;
import com.moujitx.homebox.server.dto.request.UpdateAssetRequest;
import com.moujitx.homebox.server.dto.response.AssetDetailResponse;
import com.moujitx.homebox.server.entity.AssetCategory;
import com.moujitx.homebox.server.entity.AssetPlace;
import com.moujitx.homebox.server.entity.AssetStore;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.enums.WarrantyStatus;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.AssetCategoryRepository;
import com.moujitx.homebox.server.repository.AssetPlaceRepository;
import com.moujitx.homebox.server.repository.AssetRepository;
import com.moujitx.homebox.server.repository.AssetStoreRepository;
import com.moujitx.homebox.server.service.AssetService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.*;

@Component
@RequiredArgsConstructor
public class AssetMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private static final List<String> WARRANTY_STATUSES = Arrays.stream(WarrantyStatus.values()).map(Enum::name).toList();

    private final AssetService assetService;
    private final AssetRepository assetRepository;
    private final AssetCategoryRepository categoryRepository;
    private final AssetPlaceRepository placeRepository;
    private final AssetStoreRepository storeRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_assets",
                        "Lists personal/family assets with optional search, category, location, in-use, and warranty status filters.",
                        "assets",
                        "READ",
                        Set.of(McpScope.ASSETS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .string("search", "Search keyword (name, barcode, serial number, note)")
                                .integer("categoryId", "Asset category ID")
                                .string("categoryName", "Asset category name (auto-resolved if categoryId omitted)")
                                .integer("placeId", "Asset location ID")
                                .string("placeName", "Asset location name (auto-resolved if placeId omitted)")
                                .bool("inUse", "Filter by in-use status")
                                .stringEnum("warrantyStatus", "Filter by warranty status", WARRANTY_STATUSES, false)
                                .bool("parentOnly", "If true, only return top-level parent assets")
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 20, max 50)")
                                .build(),
                        (ctx, args) -> {
                            String search = McpArgs.str(args, "search");
                            Long categoryId = resolveCategoryId(args, false);
                            Long placeId = resolvePlaceId(args, false);
                            Boolean inUse = McpArgs.boolVal(args, "inUse");
                            WarrantyStatus ws = parseWarranty(McpArgs.str(args, "warrantyStatus"));
                            Boolean parentOnly = McpArgs.boolVal(args, "parentOnly");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            return McpToolResult.of(assetService.getAssets(
                                    search, categoryId, placeId, inUse, ws, parentOnly,
                                    PageRequest.of(page, size, Sort.by("createdAt").descending())
                            ));
                        }
                ),
                new McpToolDefinition(
                        "get_asset_detail",
                        "Gets full details of an asset including warranty status, sub-assets, linked invoices, attachments, and pictures.",
                        "assets",
                        "READ",
                        Set.of(McpScope.ASSETS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Asset ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            return McpToolResult.of(assetService.getAssetById(id), String.valueOf(id), null, null);
                        }
                ),
                new McpToolDefinition(
                        "create_asset",
                        "Creates a new asset. Supports resolving categoryName, placeName, and storeName automatically to IDs.",
                        "assets",
                        "CREATE",
                        Set.of(McpScope.ASSETS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("name", "Asset name")
                                .integer("categoryId", "Asset category ID (or provide categoryName)")
                                .string("categoryName", "Asset category name (auto-matched)")
                                .integer("placeId", "Asset location ID (or provide placeName)")
                                .string("placeName", "Asset location name (auto-matched)")
                                .integer("storeId", "Purchase store ID (or provide storeName)")
                                .string("storeName", "Purchase store name (auto-matched)")
                                .string("barcode", "Barcode")
                                .string("serialNumber", "Serial number")
                                .bool("inUse", "Whether currently in use (default true)")
                                .string("retireDate", "Retire date (YYYY-MM-DD)")
                                .number("price", "Purchase price")
                                .string("shopDate", "Purchase date (YYYY-MM-DD)")
                                .bool("hasWarranty", "Whether asset has warranty")
                                .string("activeDate", "Warranty start date (YYYY-MM-DD)")
                                .integer("warrantyPeriod", "Warranty period in months")
                                .string("expirationDate", "Warranty expiration date (YYYY-MM-DD)")
                                .string("note", "Notes")
                                .integer("parentId", "Optional parent asset ID")
                                .build(),
                        (ctx, args) -> {
                            CreateAssetRequest req = new CreateAssetRequest();
                            req.setName(McpArgs.strRequired(args, "name"));
                            req.setCategoryId(resolveCategoryId(args, true));
                            req.setPlaceId(resolvePlaceId(args, true));
                            req.setStoreId(resolveStoreId(args));
                            req.setBarcode(McpArgs.str(args, "barcode"));
                            req.setSerialNumber(McpArgs.str(args, "serialNumber"));
                            req.setInUse(McpArgs.boolVal(args, "inUse"));
                            req.setRetireDate(McpArgs.date(args, "retireDate"));
                            req.setPrice(McpArgs.decimal(args, "price"));
                            req.setShopDate(McpArgs.date(args, "shopDate"));
                            req.setHasWarranty(McpArgs.boolVal(args, "hasWarranty"));
                            req.setActiveDate(McpArgs.date(args, "activeDate"));
                            req.setWarrantyPeriod(McpArgs.intVal(args, "warrantyPeriod", null));
                            req.setExpirationDate(McpArgs.date(args, "expirationDate"));
                            req.setNote(McpArgs.str(args, "note"));
                            req.setParentId(McpArgs.longVal(args, "parentId"));

                            AssetDetailResponse created = assetService.createAsset(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_asset",
                        "Updates an existing asset by ID. Only provided fields will be updated.",
                        "assets",
                        "UPDATE",
                        Set.of(McpScope.ASSETS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Asset ID")
                                .string("name", "Asset name")
                                .integer("categoryId", "Asset category ID")
                                .string("categoryName", "Asset category name")
                                .integer("placeId", "Asset location ID")
                                .string("placeName", "Asset location name")
                                .integer("storeId", "Purchase store ID")
                                .string("storeName", "Purchase store name")
                                .string("barcode", "Barcode")
                                .string("serialNumber", "Serial number")
                                .bool("inUse", "Whether currently in use")
                                .string("retireDate", "Retire date (YYYY-MM-DD)")
                                .number("price", "Purchase price")
                                .string("shopDate", "Purchase date (YYYY-MM-DD)")
                                .bool("hasWarranty", "Whether asset has warranty")
                                .string("activeDate", "Warranty start date (YYYY-MM-DD)")
                                .integer("warrantyPeriod", "Warranty period in months")
                                .string("expirationDate", "Warranty expiration date (YYYY-MM-DD)")
                                .string("note", "Notes")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            AssetDetailResponse before = assetService.getAssetById(id);

                            UpdateAssetRequest req = new UpdateAssetRequest();
                            req.setName(McpArgs.str(args, "name"));
                            req.setCategoryId(resolveCategoryId(args, false));
                            req.setPlaceId(resolvePlaceId(args, false));
                            req.setStoreId(resolveStoreId(args));
                            req.setBarcode(McpArgs.str(args, "barcode"));
                            req.setSerialNumber(McpArgs.str(args, "serialNumber"));
                            req.setInUse(McpArgs.boolVal(args, "inUse"));
                            req.setRetireDate(McpArgs.date(args, "retireDate"));
                            req.setPrice(McpArgs.decimal(args, "price"));
                            req.setShopDate(McpArgs.date(args, "shopDate"));
                            req.setHasWarranty(McpArgs.boolVal(args, "hasWarranty"));
                            req.setActiveDate(McpArgs.date(args, "activeDate"));
                            req.setWarrantyPeriod(McpArgs.intVal(args, "warrantyPeriod", null));
                            req.setExpirationDate(McpArgs.date(args, "expirationDate"));
                            req.setNote(McpArgs.str(args, "note"));

                            AssetDetailResponse after = assetService.updateAsset(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                )
        );
    }

    private WarrantyStatus parseWarranty(String val) {
        if (val == null) return null;
        try {
            return WarrantyStatus.valueOf(val.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid warrantyStatus: " + val);
        }
    }

    private Long resolveCategoryId(JsonNode args, boolean required) {
        Long id = McpArgs.longVal(args, "categoryId");
        if (id != null) return id;
        String name = McpArgs.str(args, "categoryName");
        if (name != null) {
            List<AssetCategory> all = categoryRepository.findAll();
            return all.stream()
                    .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(name))
                    .map(AssetCategory::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Asset category not found: '" + name + "'. Available: "
                                    + all.stream().map(AssetCategory::getName).toList()));
        }
        if (required) {
            throw new IllegalArgumentException("Either categoryId or categoryName is required");
        }
        return null;
    }

    private Long resolvePlaceId(JsonNode args, boolean required) {
        Long id = McpArgs.longVal(args, "placeId");
        if (id != null) return id;
        String name = McpArgs.str(args, "placeName");
        if (name != null) {
            List<AssetPlace> all = placeRepository.findAll();
            return all.stream()
                    .filter(p -> p.getName() != null && p.getName().equalsIgnoreCase(name))
                    .map(AssetPlace::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Asset place not found: '" + name + "'. Available: "
                                    + all.stream().map(AssetPlace::getName).toList()));
        }
        if (required) {
            throw new IllegalArgumentException("Either placeId or placeName is required");
        }
        return null;
    }

    private Long resolveStoreId(JsonNode args) {
        Long id = McpArgs.longVal(args, "storeId");
        if (id != null) return id;
        String name = McpArgs.str(args, "storeName");
        if (name != null) {
            List<AssetStore> all = storeRepository.findAll();
            return all.stream()
                    .filter(s -> s.getName() != null && s.getName().equalsIgnoreCase(name))
                    .map(AssetStore::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Asset store not found: '" + name + "'. Available: "
                                    + all.stream().map(AssetStore::getName).toList()));
        }
        return null;
    }

    @Override
    public String module() {
        return "asset";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.ASSETS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        AssetDetailResponse asset = assetService.getAssetById(id);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name", asset.getName());
        details.put("category", asset.getCategoryName());
        details.put("place", asset.getPlaceName());
        details.put("price", asset.getPrice());
        details.put("shopDate", asset.getShopDate());

        if (assetRepository.existsByParentId(id)) {
            return McpDeletePreview.blocked(
                    asset.getName(),
                    details,
                    "Cannot delete asset that still has sub-assets. Delete all sub-assets first."
            );
        }

        List<String> warnings = new ArrayList<>();
        if (asset.getAttachments() != null && !asset.getAttachments().isEmpty()) {
            warnings.add("Will also permanently delete " + asset.getAttachments().size() + " attachment(s).");
        }
        if (asset.getPictures() != null && !asset.getPictures().isEmpty()) {
            warnings.add("Will also permanently delete " + asset.getPictures().size() + " picture(s).");
        }
        return McpDeletePreview.allowed(asset.getName(), details, warnings);
    }

    @Override
    public Object captureSnapshot(Long id) {
        return assetService.getAssetById(id);
    }

    @Override
    public void executeDelete(Long id) {
        assetService.deleteAsset(id);
    }
}
