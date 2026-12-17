package com.hotelbooking.weather.model;

import java.time.LocalDate;

public record WeatherForecast(
        Long locationId,
        String location,
        LocalDate forecastDate,
        int temperature
) {
}