package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.entity.TripRecord;
import com.moujitx.homebox.server.enums.TripType;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
public class TripDetailResponse {

    private Long id;
    private TripType tripType;
    private TicketTemplateResponse template;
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
    private List<TripPictureResponse> pictures;
    private List<TripAttachmentResponse> attachments;
    private List<TripInvoiceResponse> invoices;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static TripDetailResponse from(
            TripRecord trip,
            List<TripPictureResponse> pictures,
            List<TripAttachmentResponse> attachments,
            List<TripInvoiceResponse> invoices) {
        TripDetailResponse r = new TripDetailResponse();
        r.id = trip.getId();
        r.tripType = trip.getTripType();
        if (trip.getTemplate() != null) {
            r.template = TicketTemplateResponse.from(trip.getTemplate());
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
        r.pictures = pictures;
        r.attachments = attachments;
        r.invoices = invoices;
        r.createdAt = trip.getCreatedAt();
        r.updatedAt = trip.getUpdatedAt();
        return r;
    }
}
