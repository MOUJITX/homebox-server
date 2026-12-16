package com.moujitx.homebox.server.dto.response;

import java.math.BigDecimal;

public record TripSummaryResponse(
        long totalCount,
        long trainCount,
        long flightCount,
        long otherCount,
        BigDecimal totalPrice
) {
}
