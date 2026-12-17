package com.hotelbooking.weather.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import software.amazon.awssdk.core.exception.SdkException;

@RestControllerAdvice
public class WeatherExceptionHandler {

    // Handle business validation errors
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(
            ResponseStatusException exception) {

        return ResponseEntity
                .status(exception.getStatusCode())
                .body(new ErrorResponse(
                        "error",
                        exception.getReason()
                ));
    }

    // Handle missing request parameters
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException exception) {

        return ResponseEntity
                .badRequest()
                .body(new ErrorResponse(
                        "error",
                        "Missing required parameter: "
                                + exception.getParameterName()
                ));
    }

    // Handle invalid dates and location identifiers
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParameter(
            MethodArgumentTypeMismatchException exception) {

        String message;

        if ("date".equals(exception.getName())) {
            message = "Invalid date. Expected format YYYY-MM-DD";
        } else {
            message = "Invalid location ID";
        }

        return ResponseEntity
                .badRequest()
                .body(new ErrorResponse("error", message));
    }

    // Handle DynamoDB connectivity errors
    @ExceptionHandler(SdkException.class)
    public ResponseEntity<ErrorResponse> handleDatabaseException(
            SdkException exception) {

        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse(
                        "error",
                        "Weather data is currently unavailable"
                ));
    }

    public record ErrorResponse(
            String status,
            String message
    ) {
    }
}