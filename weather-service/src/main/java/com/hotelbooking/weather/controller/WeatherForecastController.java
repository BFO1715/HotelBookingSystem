package com.hotelbooking.weather.controller;

import com.hotelbooking.weather.model.WeatherForecast;
import com.hotelbooking.weather.service.WeatherForecastService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/weather")
public class WeatherForecastController {

    private final WeatherForecastService weatherForecastService;

    public WeatherForecastController(
            WeatherForecastService weatherForecastService) {

        this.weatherForecastService = weatherForecastService;
    }

    @GetMapping
    public WeatherResponse getWeatherForecast(

            @RequestParam("locationId") Long locationId,

            @RequestParam("date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date) {

        WeatherForecast forecast =
                weatherForecastService.getForecast(locationId, date);

        return new WeatherResponse(
                "success",
                forecast.location(),
                forecast.forecastDate(),
                forecast.temperature()
        );
    }

    public record WeatherResponse(
            String status,
            String location,
            LocalDate date,
            int temp
    ) {
    }
}