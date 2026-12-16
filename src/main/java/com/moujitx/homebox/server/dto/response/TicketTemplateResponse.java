package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.entity.TicketTemplate;
import com.moujitx.homebox.server.enums.TripType;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class TicketTemplateResponse {

    private Long id;
    private String templateKey;
    private String name;
    private TripType tripType;
    private boolean builtIn;
    private boolean isDefault;
    private Double aspectRatio;
    private String backgroundColor;
    private Long backgroundFileId;
    private String backgroundUrl;
    private String layoutConfig;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static TicketTemplateResponse from(TicketTemplate entity) {
        TicketTemplateResponse response = new TicketTemplateResponse();
        response.id = entity.getId();
        response.templateKey = entity.getTemplateKey();
        response.name = entity.getName();
        response.tripType = entity.getTripType();
        response.builtIn = entity.isBuiltIn();
        response.isDefault = entity.isDefault();
        response.aspectRatio = entity.getAspectRatio();
        response.backgroundColor = entity.getBackgroundColor();
        if (entity.getBackgroundFile() != null) {
            response.backgroundFileId = entity.getBackgroundFile().getId();
            response.backgroundUrl = "/api/ticket-templates/" + entity.getId() + "/background";
        }
        response.layoutConfig = entity.getLayoutConfig();
        response.description = entity.getDescription();
        response.createdAt = entity.getCreatedAt();
        response.updatedAt = entity.getUpdatedAt();
        return response;
    }
}
