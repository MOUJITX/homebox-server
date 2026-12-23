package com.moujitx.homebox.server.mcp;

import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public final class McpArgs {

    private McpArgs() {
    }

    public static String str(JsonNode args, String field) {
        if (args == null || !args.has(field) || args.get(field).isNull()) return null;
        String val = args.get(field).asString();
        return val != null && !val.isBlank() ? val.trim() : null;
    }

    public static String strRequired(JsonNode args, String field) {
        String val = str(args, field);
        if (val == null) {
            throw new IllegalArgumentException("Missing required parameter: " + field);
        }
        return val;
    }

    public static Long longVal(JsonNode args, String field) {
        if (args == null || !args.has(field) || args.get(field).isNull()) return null;
        JsonNode node = args.get(field);
        if (node.isNumber()) return node.longValue();
        String text = node.asString();
        if (text == null || text.isBlank()) return null;
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for parameter '" + field + "': " + text);
        }
    }

    public static Long longRequired(JsonNode args, String field) {
        Long val = longVal(args, field);
        if (val == null) {
            throw new IllegalArgumentException("Missing required integer parameter: " + field);
        }
        return val;
    }

    public static Integer intVal(JsonNode args, String field, Integer defaultVal) {
        Long val = longVal(args, field);
        return val != null ? Integer.valueOf(val.intValue()) : defaultVal;
    }

    public static Boolean boolVal(JsonNode args, String field) {
        if (args == null || !args.has(field) || args.get(field).isNull()) return null;
        JsonNode node = args.get(field);
        if (node.isBoolean()) return node.booleanValue();
        String text = node.asString();
        if (text == null || text.isBlank()) return null;
        return Boolean.parseBoolean(text.trim());
    }

    public static BigDecimal decimal(JsonNode args, String field) {
        if (args == null || !args.has(field) || args.get(field).isNull()) return null;
        JsonNode node = args.get(field);
        if (node.isNumber()) return node.decimalValue();
        String text = node.asString();
        if (text == null || text.isBlank()) return null;
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number for parameter '" + field + "': " + text);
        }
    }

    public static LocalDate date(JsonNode args, String field) {
        String text = str(args, field);
        if (text == null) return null;
        try {
            return LocalDate.parse(text.length() > 10 ? text.substring(0, 10) : text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date for '" + field + "' (expected YYYY-MM-DD): " + text);
        }
    }

    public static LocalDateTime dateTime(JsonNode args, String field) {
        String text = str(args, field);
        if (text == null) return null;
        String normalized = text.replace(" ", "T");
        if (normalized.length() == 10) {
            normalized = normalized + "T00:00:00";
        } else if (normalized.length() == 16) {
            normalized = normalized + ":00";
        }
        try {
            return LocalDateTime.parse(normalized);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid datetime for '" + field + "' (expected ISO-8601 e.g. 2026-01-01T12:00:00): " + text);
        }
    }

    public static List<String> stringList(JsonNode args, String field) {
        if (args == null || !args.has(field) || args.get(field).isNull()) return null;
        JsonNode node = args.get(field);
        if (!node.isArray()) {
            throw new IllegalArgumentException("Parameter '" + field + "' must be an array of strings");
        }
        List<String> list = new ArrayList<>();
        for (JsonNode item : node) {
            if (!item.isNull()) {
                String s = item.asString();
                if (s != null && !s.isBlank()) list.add(s.trim());
            }
        }
        return list;
    }

    public static List<Long> longList(JsonNode args, String field) {
        if (args == null || !args.has(field) || args.get(field).isNull()) return null;
        JsonNode node = args.get(field);
        if (!node.isArray()) {
            throw new IllegalArgumentException("Parameter '" + field + "' must be an array of integers");
        }
        List<Long> list = new ArrayList<>();
        for (JsonNode item : node) {
            if (!item.isNull()) {
                list.add(item.isNumber() ? item.longValue() : Long.parseLong(item.asString().trim()));
            }
        }
        return list;
    }
}
