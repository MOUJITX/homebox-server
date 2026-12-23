package com.moujitx.homebox.server.mcp;

import java.util.*;

public final class McpSchemaBuilder {

    private final Map<String, Object> properties = new LinkedHashMap<>();
    private final List<String> required = new ArrayList<>();

    private McpSchemaBuilder() {
    }

    public static McpSchemaBuilder object() {
        return new McpSchemaBuilder();
    }

    public McpSchemaBuilder string(String name, String description) {
        return prop(name, "string", description, false);
    }

    public McpSchemaBuilder stringRequired(String name, String description) {
        return prop(name, "string", description, true);
    }

    public McpSchemaBuilder stringEnum(String name, String description, List<String> values, boolean isRequired) {
        Map<String, Object> field = new LinkedHashMap<>();
        field.put("type", "string");
        field.put("description", description);
        field.put("enum", values);
        properties.put(name, field);
        if (isRequired) required.add(name);
        return this;
    }

    public McpSchemaBuilder integer(String name, String description) {
        return prop(name, "integer", description, false);
    }

    public McpSchemaBuilder integerRequired(String name, String description) {
        return prop(name, "integer", description, true);
    }

    public McpSchemaBuilder number(String name, String description) {
        return prop(name, "number", description, false);
    }

    public McpSchemaBuilder bool(String name, String description) {
        return prop(name, "boolean", description, false);
    }

    public McpSchemaBuilder stringArray(String name, String description) {
        Map<String, Object> field = new LinkedHashMap<>();
        field.put("type", "array");
        field.put("description", description);
        field.put("items", Map.of("type", "string"));
        properties.put(name, field);
        return this;
    }

    public McpSchemaBuilder integerArray(String name, String description) {
        Map<String, Object> field = new LinkedHashMap<>();
        field.put("type", "array");
        field.put("description", description);
        field.put("items", Map.of("type", "integer"));
        properties.put(name, field);
        return this;
    }

    public McpSchemaBuilder objectProp(String name, String description) {
        return prop(name, "object", description, false);
    }

    private McpSchemaBuilder prop(String name, String type, String description, boolean isRequired) {
        Map<String, Object> field = new LinkedHashMap<>();
        field.put("type", type);
        field.put("description", description);
        properties.put(name, field);
        if (isRequired) required.add(name);
        return this;
    }

    public Map<String, Object> build() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        if (!required.isEmpty()) {
            schema.put("required", required);
        }
        return schema;
    }
}
