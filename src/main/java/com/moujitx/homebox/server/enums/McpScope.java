package com.moujitx.homebox.server.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
@RequiredArgsConstructor
public enum McpScope {

    SEARCH_READ("search:read", "search", "read", false, true),
    DASHBOARD_READ("dashboard:read", "dashboard", "read", false, true),

    TRIPS_READ("trips:read", "trips", "read", false, true),
    TRIPS_WRITE("trips:write", "trips", "write", false, false),
    TRIPS_DELETE("trips:delete", "trips", "delete", false, false),

    INVOICES_READ("invoices:read", "invoices", "read", false, true),
    INVOICES_WRITE("invoices:write", "invoices", "write", false, false),
    INVOICES_DELETE("invoices:delete", "invoices", "delete", false, false),

    ASSETS_READ("assets:read", "assets", "read", false, true),
    ASSETS_WRITE("assets:write", "assets", "write", false, false),
    ASSETS_DELETE("assets:delete", "assets", "delete", false, false),

    SUBSCRIPTIONS_READ("subscriptions:read", "subscriptions", "read", false, true),
    SUBSCRIPTIONS_WRITE("subscriptions:write", "subscriptions", "write", false, false),
    SUBSCRIPTIONS_DELETE("subscriptions:delete", "subscriptions", "delete", false, false),

    GOODS_READ("goods:read", "goods", "read", false, true),
    GOODS_WRITE("goods:write", "goods", "write", false, false),
    GOODS_DELETE("goods:delete", "goods", "delete", false, false),

    BOOKS_READ("books:read", "books", "read", false, true),
    BOOKS_WRITE("books:write", "books", "write", false, false),
    BOOKS_DELETE("books:delete", "books", "delete", false, false),

    DOCUMENTS_READ("documents:read", "documents", "read", false, true),
    DOCUMENTS_WRITE("documents:write", "documents", "write", false, false),
    DOCUMENTS_DELETE("documents:delete", "documents", "delete", false, false),

    MEDICAL_READ("medical:read", "medical", "read", true, false),
    MEDICAL_WRITE("medical:write", "medical", "write", true, false),
    MEDICAL_DELETE("medical:delete", "medical", "delete", true, false),

    NOTIFICATIONS_READ("notifications:read", "notifications", "read", false, true),
    NOTIFICATIONS_WRITE("notifications:write", "notifications", "write", false, false),

    FILES_WRITE("files:write", "files", "write", false, false);

    private final String code;
    private final String module;
    private final String action;
    private final boolean sensitive;
    private final boolean defaultSelected;

    public static Optional<McpScope> fromCode(String code) {
        if (code == null) return Optional.empty();
        return Arrays.stream(values())
                .filter(s -> s.code.equalsIgnoreCase(code.trim()))
                .findFirst();
    }

    public static Set<String> allCodes() {
        return Arrays.stream(values())
                .map(McpScope::getCode)
                .collect(Collectors.toSet());
    }

    public static Set<String> defaultCodes() {
        return Arrays.stream(values())
                .filter(McpScope::isDefaultSelected)
                .map(McpScope::getCode)
                .collect(Collectors.toSet());
    }
}
