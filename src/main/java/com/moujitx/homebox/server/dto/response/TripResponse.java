package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.entity.TripRecord;
import com.moujitx.homebox.server.enums.TripType;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
public class TripResponse {

    private Long id;
    private TripType tripType;
    private Long templateId;
    private String templateName;
    private String templateKey;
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
    private long pictureCount;
    private long attachmentCount;
    private long invoiceCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static TripResponse from(TripRecord trip, long pictureCount, long attachmentCount, long invoiceCount) {
        TripResponse r = new TripResponse();
        r.id = trip.getId();
        r.tripType = trip.getTripType();
        if (trip.getTemplate() != null) {
            r.templateId = trip.getTemplate().getId();
            r.templateName = trip.getTemplate().getName();
            r.templateKey = trip.getTemplate().getTemplateKey();
        }
        r.departurePlace = trip.getDeparturePlace();
        r.departureCode = trip.getDepartureCode();
        r.arrivalPlace = trip.getArrivalPlace();
        r.arrivalCode = trip.getArrivalCode();
        r.departureTime = trip.getDepartureTime();
        r.arrivalTime = trip.getArrivalTime();
        r.carrierNumber = trip.getCarrierNumber();
        r.carrierName = trip.getCarrierName();
        r.seatClass = trip.getSeatClass();
        r.seatNumber = trip.getSeatNumber();
        r.passengerName = trip.getPassengerName();
        r.passengerIdNo = trip.getPassengerIdNo();
        r.price = trip.getPrice();
        r.ticketNumber = trip.getTicketNumber();
        r.remark = trip.getRemark();
        r.extraData = trip.getExtraData();
        r.pictureCount = pictureCount;
        r.attachmentCount = attachmentCount;
        r.invoiceCount = invoiceCount;
        r.createdAt = trip.getCreatedAt();
        r.updatedAt = trip.getUpdatedAt();
        return r;
    }
}
