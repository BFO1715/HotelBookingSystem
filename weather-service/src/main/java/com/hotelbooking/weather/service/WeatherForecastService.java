package com.hotelbooking.weather.service;

import com.hotelbooking.weather.model.WeatherForecast;
import com.hotelbooking.weather.repository.WeatherForecastRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class WeatherForecastService {

    private final WeatherForecastRepository repository;
    private final RoomSearchClient roomSearchClient;

    public WeatherForecastService(
            WeatherForecastRepository repository,
            RoomSearchClient roomSearchClient) {

        this.repository = repository;
        this.roomSearchClient = roomSearchClient;
    }

    public WeatherForecast getForecast(
            Long locationId,
            LocalDate forecastDate) {

        // Validate location identifier
        if (locationId == null || locationId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Location ID must be a positive number"
            );
        }

        // Validate forecast date
        if (forecastDate == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Forecast date is required"
            );
        }

        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/London")
        );

        if (forecastDate.isBefore(today)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Forecast date cannot be in the past"
            );
        }

        // Validate location through Room Search API
        if (!roomSearchClient.locationExists(locationId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Location not found"
            );
        }

        // Retrieve stored weather forecast
        return repository.findByLocationIdAndDate(
                locationId, forecastDate
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Weather forecast unavailable for the selected date"
        ));
    }
}