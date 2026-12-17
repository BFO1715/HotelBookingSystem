package com.hotelbooking.booking.dto;

import java.time.LocalDate;

public record AvailabilityResponse(

        Long roomId,
        LocalDate bookingDate,
        boolean available

) {
}