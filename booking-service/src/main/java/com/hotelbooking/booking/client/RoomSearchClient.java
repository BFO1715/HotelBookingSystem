package com.hotelbooking.booking.client;

import com.hotelbooking.booking.dto.RoomResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class RoomSearchClient {

    private final RestClient restClient;

    public RoomSearchClient(
            @Value("${room-search.base-url}") String baseUrl) {

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public RoomResponse getRoom(Long roomId) {

        if (roomId == null || roomId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Room ID must be a positive number"
            );
        }

        try {

            RoomResponse room = restClient.get()
                    .uri("/api/rooms/{id}", roomId)
                    .retrieve()
                    .body(RoomResponse.class);

            // Validate the returned room information
            if (room == null
                    || !roomId.equals(room.roomId())
                    || room.location() == null
                    || room.location().locationId() == null
                    || room.location().name() == null
                    || room.location().name().isBlank()
                    || room.capacity() == null
                    || room.capacity() <= 0
                    || room.basePrice() == null
                    || room.basePrice().signum() <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Invalid response from Room Search Service"
                );
            }

            return room;

        } catch (HttpClientErrorException.NotFound exception) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Room not found",
                    exception
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Room Search Service is currently unavailable",
                    exception
            );
        }
    }
}