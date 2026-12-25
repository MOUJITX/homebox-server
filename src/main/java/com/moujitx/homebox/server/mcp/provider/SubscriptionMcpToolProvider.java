package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.SubscriptionRecordRequest;
import com.moujitx.homebox.server.dto.request.SubscriptionRequest;
import com.moujitx.homebox.server.dto.response.SubscriptionDetailResponse;
import com.moujitx.homebox.server.dto.response.SubscriptionRecordResponse;
import com.moujitx.homebox.server.entity.PaymentMethod;
import com.moujitx.homebox.server.entity.Platform;
import com.moujitx.homebox.server.enums.BillingMode;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.enums.SubscriptionStatus;
import com.moujitx.homebox.server.enums.SubscriptionType;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.PaymentMethodRepository;
import com.moujitx.homebox.server.repository.PlatformRepository;
import com.moujitx.homebox.server.service.SubscriptionRecordService;
import com.moujitx.homebox.server.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.*;

@Component
@RequiredArgsConstructor
public class SubscriptionMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private static final List<String> SUB_TYPES = Arrays.stream(SubscriptionType.values()).map(Enum::name).toList();
    private static final List<String> BILLING_MODES = Arrays.stream(BillingMode.values()).map(Enum::name).toList();
    private static final List<String> SUB_STATUSES = Arrays.stream(SubscriptionStatus.values()).map(Enum::name).toList();

    private final SubscriptionService subscriptionService;
    private final SubscriptionRecordService recordService;
    private final PlatformRepository platformRepository;
    private final PaymentMethodRepository paymentMethodRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_subscriptions",
                        "Lists subscriptions with optional search, subscriptionType, status, and platform filters.",
                        "subscriptions",
                        "READ",
                        Set.of(McpScope.SUBSCRIPTIONS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .string("search", "Search keyword (name, description, note)")
                                .stringEnum("subscriptionType", "Filter by subscription type", SUB_TYPES, false)
                                .stringEnum("status", "Filter by status", SUB_STATUSES, false)
                                .integer("platformId", "Platform ID")
                                .string("platformName", "Platform name (auto-resolved if platformId omitted)")
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 20, max 50)")
                                .build(),
                        (ctx, args) -> {
                            String search = McpArgs.str(args, "search");
                            SubscriptionType type = parseEnum(SubscriptionType.class, McpArgs.str(args, "subscriptionType"), "subscriptionType");
                            SubscriptionStatus status = parseEnum(SubscriptionStatus.class, McpArgs.str(args, "status"), "status");
                            Long platformId = resolvePlatformId(args, false);
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            return McpToolResult.of(subscriptionService.getSubscriptions(
                                    search, type, status, platformId,
                                    PageRequest.of(page, size, Sort.by("createdAt").descending())
                            ));
                        }
                ),
                new McpToolDefinition(
                        "get_subscription_detail",
                        "Gets full details of a subscription including its renewal/payment history records.",
                        "subscriptions",
                        "READ",
                        Set.of(McpScope.SUBSCRIPTIONS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Subscription ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            SubscriptionDetailResponse detail = subscriptionService.getSubscriptionById(id);
                            List<SubscriptionRecordResponse> records = recordService.getRecords(id);
                            Map<String, Object> combined = new LinkedHashMap<>();
                            combined.put("subscription", detail);
                            combined.put("records", records);
                            return McpToolResult.of(combined, String.valueOf(id), null, null);
                        }
                ),
                new McpToolDefinition(
                        "create_subscription",
                        "Creates a new subscription. Supports platformName auto-matching.",
                        "subscriptions",
                        "CREATE",
                        Set.of(McpScope.SUBSCRIPTIONS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("name", "Subscription name")
                                .stringEnum("subscriptionType", "Subscription type", SUB_TYPES, true)
                                .stringEnum("billingMode", "Billing mode", BILLING_MODES, false)
                                .integer("platformId", "Platform ID (or provide platformName)")
                                .string("platformName", "Platform name (auto-matched)")
                                .stringEnum("status", "Subscription status (default ACTIVE)", SUB_STATUSES, false)
                                .integer("renewNoticeDays", "Days before expiration to notify")
                                .string("description", "Description")
                                .string("note", "Notes")
                                .build(),
                        (ctx, args) -> {
                            SubscriptionRequest req = new SubscriptionRequest();
                            req.setName(McpArgs.strRequired(args, "name"));
                            req.setSubscriptionType(parseEnum(SubscriptionType.class, McpArgs.strRequired(args, "subscriptionType"), "subscriptionType"));
                            req.setBillingMode(parseEnum(BillingMode.class, McpArgs.str(args, "billingMode"), "billingMode"));
                            req.setPlatformId(resolvePlatformId(args, true));
                            req.setStatus(parseEnum(SubscriptionStatus.class, McpArgs.str(args, "status"), "status"));
                            req.setRenewNoticeDays(McpArgs.intVal(args, "renewNoticeDays", null));
                            req.setDescription(McpArgs.str(args, "description"));
                            req.setNote(McpArgs.str(args, "note"));

                            SubscriptionDetailResponse created = subscriptionService.createSubscription(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_subscription",
                        "Updates an existing subscription by ID. Preserves existing required fields when omitted.",
                        "subscriptions",
                        "UPDATE",
                        Set.of(McpScope.SUBSCRIPTIONS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Subscription ID")
                                .string("name", "Subscription name")
                                .stringEnum("subscriptionType", "Subscription type", SUB_TYPES, false)
                                .stringEnum("billingMode", "Billing mode", BILLING_MODES, false)
                                .integer("platformId", "Platform ID")
                                .string("platformName", "Platform name")
                                .stringEnum("status", "Subscription status", SUB_STATUSES, false)
                                .integer("renewNoticeDays", "Renewal notice days")
                                .string("description", "Description")
                                .string("note", "Notes")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            SubscriptionDetailResponse before = subscriptionService.getSubscriptionById(id);

                            SubscriptionRequest req = new SubscriptionRequest();
                            req.setName(McpArgs.str(args, "name") != null ? McpArgs.str(args, "name") : before.getName());
                            req.setSubscriptionType(McpArgs.str(args, "subscriptionType") != null
                                    ? parseEnum(SubscriptionType.class, McpArgs.str(args, "subscriptionType"), "subscriptionType")
                                    : before.getSubscriptionType());
                            req.setBillingMode(McpArgs.str(args, "billingMode") != null
                                    ? parseEnum(BillingMode.class, McpArgs.str(args, "billingMode"), "billingMode")
                                    : before.getBillingMode());
                            Long platformId = resolvePlatformId(args, false);
                            req.setPlatformId(platformId != null ? platformId : before.getPlatformId());
                            req.setStatus(McpArgs.str(args, "status") != null
                                    ? parseEnum(SubscriptionStatus.class, McpArgs.str(args, "status"), "status")
                                    : before.getStatus());
                            req.setRenewNoticeDays(args.has("renewNoticeDays")
                                    ? McpArgs.intVal(args, "renewNoticeDays", null)
                                    : before.getRenewNoticeDays());
                            req.setDescription(args.has("description") ? McpArgs.str(args, "description") : before.getDescription());
                            req.setNote(args.has("note") ? McpArgs.str(args, "note") : before.getNote());

                            SubscriptionDetailResponse after = subscriptionService.updateSubscription(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                ),
                new McpToolDefinition(
                        "add_subscription_record",
                        "Adds a renewal or payment record under an existing subscription. Supports paymentMethodName auto-matching.",
                        "subscriptions",
                        "CREATE",
                        Set.of(McpScope.SUBSCRIPTIONS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("subscriptionId", "Parent subscription ID")
                                .string("recordDate", "Payment/record date (YYYY-MM-DD)")
                                .number("amount", "Payment amount")
                                .string("currency", "Currency code (e.g. CNY, USD)")
                                .string("startDate", "Coverage start date (YYYY-MM-DD)")
                                .string("endDate", "Coverage end date (YYYY-MM-DD)")
                                .string("quantity", "Quantity / duration description")
                                .string("orderNo", "Order number")
                                .integer("paymentMethodId", "Payment method ID (or provide paymentMethodName)")
                                .string("paymentMethodName", "Payment method name (auto-matched)")
                                .string("note", "Notes")
                                .bool("expired", "Whether already expired")
                                .build(),
                        (ctx, args) -> {
                            Long subscriptionId = McpArgs.longRequired(args, "subscriptionId");
                            SubscriptionRecordRequest req = new SubscriptionRecordRequest();
                            req.setRecordDate(McpArgs.date(args, "recordDate"));
                            req.setAmount(McpArgs.decimal(args, "amount"));
                            req.setCurrency(McpArgs.str(args, "currency"));
                            req.setStartDate(McpArgs.date(args, "startDate"));
                            req.setEndDate(McpArgs.date(args, "endDate"));
                            req.setQuantity(McpArgs.str(args, "quantity"));
                            req.setOrderNo(McpArgs.str(args, "orderNo"));
                            req.setPaymentMethodId(resolvePaymentMethodId(args));
                            req.setNote(McpArgs.str(args, "note"));
                            req.setExpired(McpArgs.boolVal(args, "expired"));

                            SubscriptionRecordResponse created = recordService.addRecord(subscriptionId, req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_subscription_record",
                        "Updates an existing renewal/payment record under a subscription. Only provided fields will be updated.",
                        "subscriptions",
                        "UPDATE",
                        Set.of(McpScope.SUBSCRIPTIONS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("subscriptionId", "Parent subscription ID")
                                .integerRequired("recordId", "Subscription record ID")
                                .string("recordDate", "Payment/record date (YYYY-MM-DD)")
                                .number("amount", "Payment amount")
                                .string("currency", "Currency code (e.g. CNY, USD)")
                                .string("startDate", "Coverage start date (YYYY-MM-DD)")
                                .string("endDate", "Coverage end date (YYYY-MM-DD)")
                                .string("quantity", "Quantity / duration description")
                                .string("orderNo", "Order number")
                                .integer("paymentMethodId", "Payment method ID (or provide paymentMethodName)")
                                .string("paymentMethodName", "Payment method name (auto-matched)")
                                .string("note", "Notes")
                                .bool("expired", "Whether already expired")
                                .build(),
                        (ctx, args) -> {
                            Long subscriptionId = McpArgs.longRequired(args, "subscriptionId");
                            Long recordId = McpArgs.longRequired(args, "recordId");
                            SubscriptionRecordRequest req = new SubscriptionRecordRequest();
                            req.setRecordDate(McpArgs.date(args, "recordDate"));
                            req.setAmount(McpArgs.decimal(args, "amount"));
                            req.setCurrency(McpArgs.str(args, "currency"));
                            req.setStartDate(McpArgs.date(args, "startDate"));
                            req.setEndDate(McpArgs.date(args, "endDate"));
                            req.setQuantity(McpArgs.str(args, "quantity"));
                            req.setOrderNo(McpArgs.str(args, "orderNo"));
                            req.setPaymentMethodId(resolvePaymentMethodId(args));
                            req.setNote(McpArgs.str(args, "note"));
                            req.setExpired(McpArgs.boolVal(args, "expired"));

                            SubscriptionRecordResponse updated = recordService.updateRecord(subscriptionId, recordId, req);
                            return McpToolResult.of(updated, String.valueOf(recordId), null, updated);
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

    private Long resolvePlatformId(JsonNode args, boolean required) {
        Long id = McpArgs.longVal(args, "platformId");
        if (id != null) return id;
        String name = McpArgs.str(args, "platformName");
        if (name != null) {
            List<Platform> all = platformRepository.findAll();
            return all.stream()
                    .filter(p -> p.getName() != null && p.getName().equalsIgnoreCase(name))
                    .map(Platform::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Platform not found: '" + name + "'. Available: "
                                    + all.stream().map(Platform::getName).toList()));
        }
        if (required) {
            throw new IllegalArgumentException("Either platformId or platformName is required");
        }
        return null;
    }

    private Long resolvePaymentMethodId(JsonNode args) {
        Long id = McpArgs.longVal(args, "paymentMethodId");
        if (id != null) return id;
        String name = McpArgs.str(args, "paymentMethodName");
        if (name != null) {
            List<PaymentMethod> all = paymentMethodRepository.findAll();
            return all.stream()
                    .filter(p -> p.getName() != null && p.getName().equalsIgnoreCase(name))
                    .map(PaymentMethod::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Payment method not found: '" + name + "'. Available: "
                                    + all.stream().map(PaymentMethod::getName).toList()));
        }
        return null;
    }

    @Override
    public String module() {
        return "subscription";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.SUBSCRIPTIONS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        SubscriptionDetailResponse sub = subscriptionService.getSubscriptionById(id);
        List<SubscriptionRecordResponse> records = recordService.getRecords(id);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name", sub.getName());
        details.put("platform", sub.getPlatformName());
        details.put("status", sub.getStatus());
        details.put("recordCount", records.size());
        List<String> warnings = new ArrayList<>();
        if (!records.isEmpty()) {
            warnings.add("Will also permanently delete " + records.size() + " renewal/payment record(s) and their attachments.");
        }
        return McpDeletePreview.allowed(sub.getName(), details, warnings);
    }

    @Override
    public Object captureSnapshot(Long id) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("subscription", subscriptionService.getSubscriptionById(id));
        snap.put("records", recordService.getRecords(id));
        return snap;
    }

    @Override
    public void executeDelete(Long id) {
        subscriptionService.deleteSubscription(id);
    }
}
