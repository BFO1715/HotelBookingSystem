package com.hotelbooking.booking.dto;

import java.math.BigDecimal;

public record RoomResponse(
        Long roomId,
        LocationResponse location,
        Integer capacity,
        BigDecimal basePrice
) {

    public record LocationResponse(
            Long locationId,
            String name
    ) {
    }
}