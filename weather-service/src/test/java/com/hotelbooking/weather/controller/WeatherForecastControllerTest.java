package com.hotelbooking.weather.controller;

import com.hotelbooking.weather.model.WeatherForecast;
import com.hotelbooking.weather.service.WeatherForecastService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import software.amazon.awssdk.core.exception.SdkClientException;

import java.time.LocalDate;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WeatherForecastController.class)
class WeatherForecastControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WeatherForecastService weatherForecastService;

    private static final LocalDate DATE =
            LocalDate.of(2027, 1, 15);

    // Test 1 - Successful weather forecast response
    @Test
    void shouldReturnWeatherForecast() throws Exception {

        WeatherForecast forecast = new WeatherForecast(
                4L, "Dundee", DATE, 18
        );

        when(weatherForecastService.getForecast(4L, DATE))
                .thenReturn(forecast);

        mockMvc.perform(get("/api/weather")
                        .param("locationId", "4")
                        .param("date", DATE.toString()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {
                            "status": "success",
                            "location": "Dundee",
                            "date": "2027-01-15",
                            "temp": 18
                        }
                        """, JsonCompareMode.STRICT));

        verify(weatherForecastService).getForecast(4L, DATE);
    }

    // Test 2 - Missing location identifier
    @Test
    void shouldRejectMissingLocationId() throws Exception {

        mockMvc.perform(get("/api/weather")
                        .param("date", DATE.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Missing required parameter: locationId"));

        verifyNoInteractions(weatherForecastService);
    }

    // Test 3 - Missing forecast date
    @Test
    void shouldRejectMissingDate() throws Exception {

        mockMvc.perform(get("/api/weather")
                        .param("locationId", "4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Missing required parameter: date"));

        verifyNoInteractions(weatherForecastService);
    }

    // Test 4 - Invalid date format
    @Test
    void shouldRejectInvalidDateFormat() throws Exception {

        mockMvc.perform(get("/api/weather")
                        .param("locationId", "4")
                        .param("date", "15-01-2027"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Invalid date. Expected format YYYY-MM-DD"));

        verifyNoInteractions(weatherForecastService);
    }

    // Test 5 - Non-numeric location identifier
    @Test
    void shouldRejectInvalidLocationId() throws Exception {

        mockMvc.perform(get("/api/weather")
                        .param("locationId", "ABC")
                        .param("date", DATE.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Invalid location ID"));

        verifyNoInteractions(weatherForecastService);
    }

    // Test 6 - Non-existent location
    @Test
    void shouldReturnLocationNotFound() throws Exception {

        when(weatherForecastService.getForecast(999L, DATE))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Location not found"
                ));

        mockMvc.perform(get("/api/weather")
                        .param("locationId", "999")
                        .param("date", DATE.toString()))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {
                            "status": "error",
                            "message": "Location not found"
                        }
                        """, JsonCompareMode.STRICT));
    }

    // Test 7 - Room Search Service unavailable
    @Test
    void shouldHandleRoomSearchFailure() throws Exception {

        when(weatherForecastService.getForecast(4L, DATE))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Room Search Service is currently unavailable"
                ));

        mockMvc.perform(get("/api/weather")
                        .param("locationId", "4")
                        .param("date", DATE.toString()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Room Search Service is currently unavailable"));
    }

    // Test 8 - DynamoDB connection failure
    @Test
    void shouldHandleDatabaseFailure() throws Exception {

        when(weatherForecastService.getForecast(4L, DATE))
                .thenThrow(SdkClientException.create(
                        "Simulated DynamoDB connection failure"
                ));

        mockMvc.perform(get("/api/weather")
                        .param("locationId", "4")
                        .param("date", DATE.toString()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Weather data is currently unavailable"));
    }
}