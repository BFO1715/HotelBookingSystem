package com.hotelbooking.booking.dto;

import java.time.LocalDate;

public record WeatherResponse(
        String status,
        String location,
        LocalDate date,
        Integer temp
) {
}