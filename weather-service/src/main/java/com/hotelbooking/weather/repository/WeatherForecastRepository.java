package com.hotelbooking.weather.repository;

import com.hotelbooking.weather.model.WeatherForecast;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

@Repository
public class WeatherForecastRepository {

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;

    public WeatherForecastRepository(
            DynamoDbClient dynamoDbClient,
            @Value("${aws.dynamodb.table-name}") String tableName) {

        this.dynamoDbClient = dynamoDbClient;
        this.tableName = tableName;
    }

    public Optional<WeatherForecast> findByLocationIdAndDate(
            Long locationId,
            LocalDate forecastDate) {

        // Construct DynamoDB composite primary key
        Map<String, AttributeValue> key = Map.of(
                "location_id",
                AttributeValue.builder()
                        .n(locationId.toString())
                        .build(),

                "forecast_date",
                AttributeValue.builder()
                        .s(forecastDate.toString())
                        .build()
        );

        // Retrieve the matching weather forecast
        GetItemRequest request = GetItemRequest.builder()
                .tableName(tableName)
                .key(key)
                .build();

        GetItemResponse response = dynamoDbClient.getItem(request);

        // Handle missing forecasts
        if (response.item().isEmpty()) {
            return Optional.empty();
        }

        Map<String, AttributeValue> item = response.item();

        // Convert DynamoDB attributes into a Java object
        WeatherForecast forecast = new WeatherForecast(
                Long.parseLong(item.get("location_id").n()),
                item.get("location").s(),
                LocalDate.parse(item.get("forecast_date").s()),
                Integer.parseInt(item.get("temperature").n())
        );

        return Optional.of(forecast);
    }
}