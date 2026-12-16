package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.entity.TripInvoice;
import com.moujitx.homebox.server.enums.TripType;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class BoundTripResponse {

    private Long id;
    private Long tripId;
    private TripType tripType;
    private String departurePlace;
    private String arrivalPlace;
    private String carrierNumber;
    private LocalDateTime departureTime;

    public static BoundTripResponse from(TripInvoice binding) {
        BoundTripResponse r = new BoundTripResponse();
        r.id = binding.getId();
        r.tripId = binding.getTrip().getId();
        r.tripType = binding.getTrip().getTripType();
        r.departurePlace = binding.getTrip().getDeparturePlace();
        r.arrivalPlace = binding.getTrip().getArrivalPlace();
        r.carrierNumber = binding.getTrip().getCarrierNumber();
        r.departureTime = binding.getTrip().getDepartureTime();
        return r;
    }
}
