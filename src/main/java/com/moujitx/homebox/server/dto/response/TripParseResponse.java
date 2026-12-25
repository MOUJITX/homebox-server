package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.enums.TripType;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class TripParseResponse {

    private TripType tripType;
    private Long suggestedTemplateId;
    private String departurePlace;
    private String departureCode;
    private String arrivalPlace;
    private String arrivalCode;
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
    private Long sourceInvoiceId;
    private Long pictureFileId;
    private String pictureUrl;
    private String pictureOriginalFilename;
    private String parseError;
}
