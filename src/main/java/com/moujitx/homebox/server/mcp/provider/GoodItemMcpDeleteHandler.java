package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.entity.GoodItem;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.mcp.McpDeleteHandler;
import com.moujitx.homebox.server.mcp.McpDeletePreview;
import com.moujitx.homebox.server.repository.GoodItemRepository;
import com.moujitx.homebox.server.service.GoodItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GoodItemMcpDeleteHandler implements McpDeleteHandler {

    private final GoodItemRepository goodItemRepository;
    private final GoodItemService goodItemService;

    @Override
    public String module() {
        return "good_item";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.GOODS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        GoodItem item = goodItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Good item not found with id: " + id));
        String productName = item.getGood() != null ? item.getGood().getProductName() : "Good";
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("goodId", item.getGood() != null ? item.getGood().getId() : null);
        details.put("productName", productName);
        details.put("productDate", item.getProductDate());
        details.put("expirationDate", item.getExpirationDate());
        details.put("inUse", item.isInUse());
        return McpDeletePreview.allowed(productName + " batch #" + id, details, List.of());
    }

    @Override
    public Object captureSnapshot(Long id) {
        GoodItem item = goodItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Good item not found with id: " + id));
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("id", item.getId());
        snap.put("goodId", item.getGood() != null ? item.getGood().getId() : null);
        snap.put("productDate", item.getProductDate());
        snap.put("expirationDate", item.getExpirationDate());
        snap.put("lifeDays", item.getLifeDays());
        snap.put("inUse", item.isInUse());
        return snap;
    }

    @Override
    public void executeDelete(Long id) {
        GoodItem item = goodItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Good item not found with id: " + id));
        goodItemService.deleteItem(item.getGood().getId(), id);
    }
}
