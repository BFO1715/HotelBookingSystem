package com.hotelbooking.booking.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BookingRequest(

        @NotNull(message = "Room ID is required")
        @Positive(message = "Room ID must be positive")
        Long roomId,

        @NotNull(message = "Booking date is required")
        LocalDate bookingDate,

        @NotNull(message = "Quoted price is required")
        @Positive(message = "Quoted price must be positive")
        BigDecimal quotedPrice

) {
}