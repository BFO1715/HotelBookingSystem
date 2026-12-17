package com.hotelbooking.booking.exception;

import com.hotelbooking.booking.controller.BookingController;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = BookingController.class)
public class BookingExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(BookingExceptionHandler.class);

    // Handle booking business logic exceptions
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleBookingException(
            ResponseStatusException exception) {

        String message = exception.getReason();

        if (message == null) {
            message = "Unable to process booking request";
        }

        return ResponseEntity
                .status(exception.getStatusCode())
                .body(new ErrorResponse("error", message));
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

    // Handle invalid parameter formats
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParameter(
            MethodArgumentTypeMismatchException exception) {

        String message = switch (exception.getName()) {

            case "date" ->
                    "Invalid date. Expected format YYYY-MM-DD";

            case "roomId" ->
                    "Invalid room ID";

            case "bookingId" ->
                    "Invalid booking ID";

            default ->
                    "Invalid request parameter";
        };

        return ResponseEntity
                .badRequest()
                .body(new ErrorResponse("error", message));
    }

    // Handle booking request validation failures
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationFailure(
            MethodArgumentNotValidException exception) {

        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getDefaultMessage())
                .filter(value -> value != null)
                .findFirst()
                .orElse("Invalid booking request");

        return ResponseEntity
                .badRequest()
                .body(new ErrorResponse("error", message));
    }

    // Handle malformed JSON requests
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequestBody(
            HttpMessageNotReadableException exception) {

        return ResponseEntity
                .badRequest()
                .body(new ErrorResponse(
                        "error",
                        "Invalid booking request format"
                ));
    }

    // Handle unexpected database failures
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDatabaseFailure(
            DataAccessException exception) {

        logger.error(
                "Booking database operation failed",
                exception
        );

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(
                        "error",
                        "Unable to complete database operation"
                ));
    }

    // Standard JSON error response
    public record ErrorResponse(
            String status,
            String message
    ) {
    }
}