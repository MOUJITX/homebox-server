package com.moujitx.homebox.server.dto.request;

import com.moujitx.homebox.server.enums.TripType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class CreateTripRequest {

    @NotNull(message = "Trip type is required")
    private TripType tripType;

    private Long templateId;

    @NotBlank(message = "Departure place is required")
    private String departurePlace;

    private String departureCode;

    @NotBlank(message = "Arrival place is required")
    private String arrivalPlace;

    private String arrivalCode;

    @NotNull(message = "Departure time is required")
    private LocalDateTime departureTime;

    private LocalDateTime arrivalTime;

    private String carrierNumber;

    private String carrierName;

    private String seatClass;

    private String seatNumber;

    private String passengerName;

    private String passengerIdNo;

    private BigDecimal price;

    private String ticketNumber;

    private String remark;

    private String extraData;

    private Long invoiceId;

    private java.util.List<Long> pictureFileIds;
}
