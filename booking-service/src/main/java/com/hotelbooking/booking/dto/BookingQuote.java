package com.hotelbooking.booking.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BookingQuote(
        Long roomId,
        String location,
        Integer capacity,
        LocalDate bookingDate,
        BigDecimal basePrice,
        Integer forecastTemperature,
        Integer surchargePercentage,
        BigDecimal finalPrice
) {
}