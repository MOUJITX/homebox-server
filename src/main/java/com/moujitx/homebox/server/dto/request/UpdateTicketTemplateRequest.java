package com.moujitx.homebox.server.dto.request;

import com.moujitx.homebox.server.enums.TripType;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateTicketTemplateRequest {

    private String name;

    private TripType tripType;

    @Positive(message = "Aspect ratio must be positive")
    private Double aspectRatio;

    private String backgroundColor;

    private Long backgroundFileId;

    private Boolean clearBackgroundFile;

    private String layoutConfig;

    private String description;

    private Boolean isDefault;
}
