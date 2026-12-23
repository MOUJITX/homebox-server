package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.entity.SubscriptionRecord;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.mcp.McpDeleteHandler;
import com.moujitx.homebox.server.mcp.McpDeletePreview;
import com.moujitx.homebox.server.repository.SubscriptionRecordRepository;
import com.moujitx.homebox.server.service.SubscriptionRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class SubscriptionRecordMcpDeleteHandler implements McpDeleteHandler {

    private final SubscriptionRecordRepository recordRepository;
    private final SubscriptionRecordService recordService;

    @Override
    public String module() {
        return "subscription_record";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.SUBSCRIPTIONS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        SubscriptionRecord rec = recordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription record not found with id: " + id));
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("subscriptionId", rec.getSubscription() != null ? rec.getSubscription().getId() : null);
        details.put("subscriptionName", rec.getSubscription() != null ? rec.getSubscription().getName() : null);
        details.put("recordDate", rec.getRecordDate());
        details.put("amount", rec.getAmount());
        details.put("startDate", rec.getStartDate());
        details.put("endDate", rec.getEndDate());
        String title = (rec.getSubscription() != null ? rec.getSubscription().getName() : "Subscription")
                + " record #" + id;
        return McpDeletePreview.allowed(title, details, List.of());
    }

    @Override
    public Object captureSnapshot(Long id) {
        SubscriptionRecord rec = recordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription record not found with id: " + id));
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("id", rec.getId());
        snap.put("subscriptionId", rec.getSubscription() != null ? rec.getSubscription().getId() : null);
        snap.put("recordDate", rec.getRecordDate());
        snap.put("amount", rec.getAmount());
        snap.put("currency", rec.getCurrency());
        snap.put("startDate", rec.getStartDate());
        snap.put("endDate", rec.getEndDate());
        snap.put("orderNo", rec.getOrderNo());
        snap.put("note", rec.getNote());
        return snap;
    }

    @Override
    public void executeDelete(Long id) {
        SubscriptionRecord rec = recordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription record not found with id: " + id));
        recordService.deleteRecord(rec.getSubscription().getId(), id);
    }
}
