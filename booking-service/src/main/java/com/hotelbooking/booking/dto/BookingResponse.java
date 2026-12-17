package com.hotelbooking.booking.dto;

import com.hotelbooking.booking.model.Booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record BookingResponse(

        Long bookingId,
        Long roomId,
        LocalDate bookingDate,
        BigDecimal basePrice,
        Integer forecastTemperature,
        BigDecimal finalPrice,
        Instant createdAt

) {

    public static BookingResponse from(Booking booking) {

        return new BookingResponse(
                booking.getBookingId(),
                booking.getRoomId(),
                booking.getBookingDate(),
                booking.getBasePrice(),
                booking.getForecastTemperature(),
                booking.getFinalPrice(),
                booking.getCreatedAt()
        );
    }
}