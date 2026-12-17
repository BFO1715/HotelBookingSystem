package com.hotelbooking.weather.repository;

import com.hotelbooking.weather.model.WeatherForecast;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;

import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WeatherForecastRepositoryTest {

    private DynamoDbClient dynamoDbClient;
    private WeatherForecastRepository repository;

    private static final String TABLE_NAME = "weather-forecasts";

    private static final LocalDate DATE =
            LocalDate.of(2027, 1, 15);

    @BeforeEach
    void setUp() {

        dynamoDbClient = mock(DynamoDbClient.class);

        repository = new WeatherForecastRepository(
                dynamoDbClient,
                TABLE_NAME
        );
    }

    // Test 1 - Retrieve and map a valid DynamoDB record
    @Test
    void shouldReturnValidWeatherForecast() {

        Map<String, AttributeValue> item = Map.of(

                "location_id",
                AttributeValue.builder()
                        .n("4")
                        .build(),

                "location",
                AttributeValue.builder()
                        .s("Dundee")
                        .build(),

                "forecast_date",
                AttributeValue.builder()
                        .s(DATE.toString())
                        .build(),

                "temperature",
                AttributeValue.builder()
                        .n("-3")
                        .build()
        );

        GetItemResponse response = GetItemResponse.builder()
                .item(item)
                .build();

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(response);

        Optional<WeatherForecast> result =
                repository.findByLocationIdAndDate(4L, DATE);

        assertTrue(result.isPresent());

        WeatherForecast forecast = result.orElseThrow();

        assertEquals(4L, forecast.locationId());
        assertEquals("Dundee", forecast.location());
        assertEquals(DATE, forecast.forecastDate());
        assertEquals(-3, forecast.temperature());

        verify(dynamoDbClient, times(1))
                .getItem(any(GetItemRequest.class));
    }

    // Test 2 - Handle a missing DynamoDB record
    @Test
    void shouldReturnEmptyWhenForecastDoesNotExist() {

        GetItemResponse response = GetItemResponse.builder()
                .build();

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(response);

        Optional<WeatherForecast> result =
                repository.findByLocationIdAndDate(999L, DATE);

        assertTrue(result.isEmpty());

        verify(dynamoDbClient, times(1))
                .getItem(any(GetItemRequest.class));
    }

    // Test 3 - Verify table name and composite primary key
    @Test
    void shouldConstructCorrectDynamoDbRequest() {

        GetItemResponse response = GetItemResponse.builder()
                .build();

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(response);

        repository.findByLocationIdAndDate(4L, DATE);

        ArgumentCaptor<GetItemRequest> captor =
                ArgumentCaptor.forClass(GetItemRequest.class);

        verify(dynamoDbClient).getItem(captor.capture());

        GetItemRequest request = captor.getValue();

        assertEquals(TABLE_NAME, request.tableName());

        assertEquals(2, request.key().size());

        assertEquals(
                "4",
                request.key().get("location_id").n()
        );

        assertEquals(
                DATE.toString(),
                request.key().get("forecast_date").s()
        );
    }

    // Test 4 - Handle DynamoDB connectivity failure
    @Test
    void shouldPropagateDatabaseException() {

        SdkClientException databaseException =
                SdkClientException.create(
                        "Simulated DynamoDB connection failure"
                );

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenThrow(databaseException);

        SdkClientException exception = assertThrows(
                SdkClientException.class,
                () -> repository.findByLocationIdAndDate(
                        4L, DATE
                )
        );

        assertSame(databaseException, exception);

        verify(dynamoDbClient, times(1))
                .getItem(any(GetItemRequest.class));
    }
}
