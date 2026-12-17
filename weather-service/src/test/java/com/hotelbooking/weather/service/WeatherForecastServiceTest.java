package com.hotelbooking.weather.service;

import com.hotelbooking.weather.model.WeatherForecast;
import com.hotelbooking.weather.repository.WeatherForecastRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WeatherForecastServiceTest {

    private WeatherForecastRepository repository;
    private RoomSearchClient roomSearchClient;
    private WeatherForecastService weatherForecastService;

    private LocalDate today;
    private LocalDate futureDate;

    @BeforeEach
    void setUp() {

        repository = mock(WeatherForecastRepository.class);
        roomSearchClient = mock(RoomSearchClient.class);

        weatherForecastService = new WeatherForecastService(
                repository,
                roomSearchClient
        );

        today = LocalDate.now(ZoneId.of("Europe/London"));
        futureDate = today.plusDays(7);
    }

    // Test 1 - Retrieve a valid future forecast
    @Test
    void shouldReturnValidForecast() {

        WeatherForecast forecast = new WeatherForecast(
                4L, "Dundee", futureDate, 18
        );

        when(roomSearchClient.locationExists(4L))
                .thenReturn(true);

        when(repository.findByLocationIdAndDate(4L, futureDate))
                .thenReturn(Optional.of(forecast));

        WeatherForecast result =
                weatherForecastService.getForecast(4L, futureDate);

        assertEquals(4L, result.locationId());
        assertEquals("Dundee", result.location());
        assertEquals(futureDate, result.forecastDate());
        assertEquals(18, result.temperature());

        verify(repository).findByLocationIdAndDate(4L, futureDate);
    }

    // Test 2 - Accept today's date
    @Test
    void shouldAcceptCurrentDate() {

        WeatherForecast forecast = new WeatherForecast(
                1L, "Edinburgh", today, 12
        );

        when(roomSearchClient.locationExists(1L))
                .thenReturn(true);

        when(repository.findByLocationIdAndDate(1L, today))
                .thenReturn(Optional.of(forecast));

        WeatherForecast result =
                weatherForecastService.getForecast(1L, today);

        assertEquals(today, result.forecastDate());
        assertEquals(12, result.temperature());
    }

    // Test 3 - Reject historical dates
    @Test
    void shouldRejectPastDate() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> weatherForecastService.getForecast(
                        4L, today.minusDays(1)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        assertEquals("Forecast date cannot be in the past",
                exception.getReason());

        verifyNoInteractions(repository, roomSearchClient);
    }

    // Test 4 - Reject invalid location identifiers
    @Test
    void shouldRejectInvalidLocationId() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> weatherForecastService.getForecast(
                        -1L, futureDate
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        assertEquals("Location ID must be a positive number",
                exception.getReason());

        verifyNoInteractions(repository, roomSearchClient);
    }

    // Test 5 - Reject non-existent locations
    @Test
    void shouldRejectUnknownLocation() {

        when(roomSearchClient.locationExists(999L))
                .thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> weatherForecastService.getForecast(
                        999L, futureDate
                )
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        assertEquals("Location not found",
                exception.getReason());

        verifyNoInteractions(repository);
    }

    // Test 6 - Handle unavailable weather forecasts
    @Test
    void shouldHandleMissingForecast() {

        when(roomSearchClient.locationExists(4L))
                .thenReturn(true);

        when(repository.findByLocationIdAndDate(4L, futureDate))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> weatherForecastService.getForecast(
                        4L, futureDate
                )
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        assertEquals(
                "Weather forecast unavailable for the selected date",
                exception.getReason()
        );
    }

    // Test 7 - Reject missing forecast dates
    @Test
    void shouldRejectMissingDate() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> weatherForecastService.getForecast(4L, null)
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        assertEquals("Forecast date is required",
                exception.getReason());

        verifyNoInteractions(repository, roomSearchClient);
    }

    // Test 8 - Handle Room Search Service failure
    @Test
    void shouldHandleRoomSearchServiceFailure() {

        when(roomSearchClient.locationExists(4L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Room Search Service is currently unavailable"
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> weatherForecastService.getForecast(
                        4L, futureDate
                )
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode());

        verifyNoInteractions(repository);
    }
}