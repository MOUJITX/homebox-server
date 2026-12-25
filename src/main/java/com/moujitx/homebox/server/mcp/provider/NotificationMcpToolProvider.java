package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.response.NotificationResponse;
import com.moujitx.homebox.server.entity.Notification;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class NotificationMcpToolProvider implements McpToolProvider {

    private final NotificationService notificationService;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_notifications",
                        "Lists reminder notifications (item expiry, asset warranty, subscription renewal, document expiry, medication reminders) with optional read status filter and unread count.",
                        "notifications",
                        "READ",
                        Set.of(McpScope.NOTIFICATIONS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .bool("isRead", "Optional filter: false for unread only, true for read only, omit for all")
                                .integer("page", "Page number (0-indexed, default 0)")
                                .integer("size", "Page size (1-100, default 20)")
                                .build(),
                        (ctx, args) -> {
                            Boolean isRead = McpArgs.boolVal(args, "isRead");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(100, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            Page<Notification> result = notificationService.list(
                                    PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")),
                                    isRead
                            );
                            Map<String, Object> payload = new LinkedHashMap<>();
                            payload.put("unreadCount", notificationService.getUnreadCount());
                            payload.put("page", result.getNumber());
                            payload.put("size", result.getSize());
                            payload.put("totalElements", result.getTotalElements());
                            payload.put("totalPages", result.getTotalPages());
                            payload.put("items", result.getContent().stream().map(NotificationResponse::from).toList());
                            return McpToolResult.of(payload);
                        }
                ),
                new McpToolDefinition(
                        "mark_notification_read",
                        "Marks a specific notification as read by ID.",
                        "notifications",
                        "UPDATE",
                        Set.of(McpScope.NOTIFICATIONS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Notification ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            boolean marked = notificationService.markRead(id);
                            Map<String, Object> payload = Map.of(
                                    "id", id,
                                    "marked", marked,
                                    "unreadCount", notificationService.getUnreadCount()
                            );
                            return McpToolResult.of(payload, String.valueOf(id), null, payload);
                        }
                ),
                new McpToolDefinition(
                        "mark_all_notifications_read",
                        "Marks all currently unread notifications as read.",
                        "notifications",
                        "UPDATE",
                        Set.of(McpScope.NOTIFICATIONS_WRITE.getCode()),
                        McpSchemaBuilder.object().build(),
                        (ctx, args) -> {
                            int count = notificationService.markAllRead();
                            Map<String, Object> payload = Map.of(
                                    "markedCount", count,
                                    "unreadCount", 0L
                            );
                            return McpToolResult.of(payload, "all", null, payload);
                        }
                )
        );
    }
}
