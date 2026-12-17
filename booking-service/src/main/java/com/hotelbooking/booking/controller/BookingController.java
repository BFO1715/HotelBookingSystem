package com.hotelbooking.booking.controller;

import com.hotelbooking.booking.dto.AvailabilityResponse;
import com.hotelbooking.booking.dto.BookingQuote;
import com.hotelbooking.booking.dto.BookingRequest;
import com.hotelbooking.booking.dto.BookingResponse;
import com.hotelbooking.booking.model.Booking;
import com.hotelbooking.booking.service.BookingService;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {

        this.bookingService = bookingService;
    }

    // Check room availability
    @GetMapping("/availability")
    public AvailabilityResponse checkAvailability(

            @RequestParam("roomId") Long roomId,

            @RequestParam("date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date) {

        boolean available =
                bookingService.isRoomAvailable(roomId, date);

        return new AvailabilityResponse(
                roomId,
                date,
                available
        );
    }

    // Retrieve weather-dependent booking quotation
    @GetMapping("/quote")
    public BookingQuote getQuote(

            @RequestParam("roomId") Long roomId,

            @RequestParam("date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date) {

        return bookingService.getBookingQuote(
                roomId,
                date
        );
    }

    // Confirm a booking for an authenticated customer
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse createBooking(

            @Valid @RequestBody BookingRequest request,
            Principal principal) {

        String userId = getAuthenticatedUserId(principal);

        Booking booking = bookingService.createBooking(
                request.roomId(),
                request.bookingDate(),
                userId,
                request.quotedPrice()
        );

        return BookingResponse.from(booking);
    }

    // Retrieve all bookings for the authenticated customer
    @GetMapping
    public List<BookingResponse> getBookings(
            Principal principal) {

        String userId = getAuthenticatedUserId(principal);

        return bookingService.getUserBookings(userId)
                .stream()
                .map(BookingResponse::from)
                .toList();
    }

    // Retrieve an individual customer booking
    @GetMapping("/{bookingId}")
    public BookingResponse getBooking(

            @PathVariable("bookingId") Long bookingId,
            Principal principal) {

        String userId = getAuthenticatedUserId(principal);

        Booking booking = bookingService.getUserBooking(
                bookingId,
                userId
        );

        return BookingResponse.from(booking);
    }

    // Extract authenticated user identity
    private String getAuthenticatedUserId(
            Principal principal) {

        if (principal == null
                || principal.getName() == null
                || principal.getName().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required"
            );
        }

        return principal.getName();
    }
}