package com.hotelbooking.booking.client;

import com.hotelbooking.booking.dto.WeatherResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@Component
public class WeatherClient {

    private final RestClient restClient;

    public WeatherClient(
            @Value("${weather.base-url}") String baseUrl) {

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public WeatherResponse getForecast(
            Long locationId,
            LocalDate bookingDate) {

        if (locationId == null || locationId <= 0
                || bookingDate == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valid location and booking date are required"
            );
        }

        try {

            WeatherResponse forecast = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/weather")
                            .queryParam("locationId", locationId)
                            .queryParam("date", bookingDate)
                            .build())
                    .retrieve()
                    .body(WeatherResponse.class);

            // Validate the returned forecast
            if (forecast == null
                    || !"success".equals(forecast.status())
                    || forecast.location() == null
                    || forecast.location().isBlank()
                    || !bookingDate.equals(forecast.date())
                    || forecast.temp() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Invalid response from Weather Service"
                );
            }

            return forecast;

        } catch (HttpClientErrorException.NotFound exception) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Weather forecast unavailable for selected date",
                    exception
            );

        } catch (HttpClientErrorException.BadRequest exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid weather forecast request",
                    exception
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Weather Service is currently unavailable",
                    exception
            );
        }
    }
}