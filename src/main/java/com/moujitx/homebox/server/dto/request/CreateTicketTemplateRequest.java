package com.moujitx.homebox.server.dto.request;

import com.moujitx.homebox.server.enums.TripType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateTicketTemplateRequest {

    @NotBlank(message = "Template name is required")
    private String name;

    @NotNull(message = "Trip type is required")
    private TripType tripType;

    @Positive(message = "Aspect ratio must be positive")
    private Double aspectRatio;

    private String backgroundColor;

    private Long backgroundFileId;

    @NotBlank(message = "Layout config is required")
    private String layoutConfig;

    private String description;

    private Boolean isDefault;
}
