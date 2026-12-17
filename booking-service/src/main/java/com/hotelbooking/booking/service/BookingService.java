package com.hotelbooking.booking.service;

import com.hotelbooking.booking.client.RoomSearchClient;
import com.hotelbooking.booking.client.WeatherClient;
import com.hotelbooking.booking.dto.BookingQuote;
import com.hotelbooking.booking.dto.RoomResponse;
import com.hotelbooking.booking.dto.WeatherResponse;
import com.hotelbooking.booking.model.Booking;
import com.hotelbooking.booking.repository.BookingRepository;

import org.hibernate.exception.ConstraintViolationException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final RoomSearchClient roomSearchClient;
    private final WeatherClient weatherClient;
    private final PricingService pricingService;
    private final int advanceDays;

    public BookingService(
            BookingRepository bookingRepository,
            RoomSearchClient roomSearchClient,
            WeatherClient weatherClient,
            PricingService pricingService,
            @Value("${booking.advance-days}") int advanceDays) {

        this.bookingRepository = bookingRepository;
        this.roomSearchClient = roomSearchClient;
        this.weatherClient = weatherClient;
        this.pricingService = pricingService;
        this.advanceDays = advanceDays;
    }

    // Validate the booking date
    private void validateBookingDate(LocalDate bookingDate) {

        if (bookingDate == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Booking date is required"
            );
        }

        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/London")
        );

        if (bookingDate.isBefore(today)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Booking date cannot be in the past"
            );
        }

        if (!bookingDate.isBefore(today.plusDays(advanceDays))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Booking date exceeds the "
                            + advanceDays + "-day booking window"
            );
        }
    }

    // Validate authenticated customer
    private void validateUser(String userId) {

        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required"
            );
        }
    }

    // Check room availability
    public boolean isRoomAvailable(
            Long roomId,
            LocalDate bookingDate) {

        validateBookingDate(bookingDate);

        // Confirm that the room exists
        roomSearchClient.getRoom(roomId);

        return !bookingRepository
                .existsByRoomIdAndBookingDate(
                        roomId, bookingDate
                );
    }

    // Generate a booking quotation
    public BookingQuote getBookingQuote(
            Long roomId,
            LocalDate bookingDate) {

        validateBookingDate(bookingDate);

        // Retrieve room details
        RoomResponse room =
                roomSearchClient.getRoom(roomId);

        // Check existing reservations
        if (bookingRepository.existsByRoomIdAndBookingDate(
                roomId, bookingDate)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Room is already booked for the selected date"
            );
        }

        // Retrieve weather forecast
        WeatherResponse weather =
                weatherClient.getForecast(
                        room.location().locationId(),
                        bookingDate
                );

        // Confirm matching location
        if (!room.location().name().equalsIgnoreCase(
                weather.location())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Weather forecast location mismatch"
            );
        }

        // Calculate weather-dependent pricing
        int surcharge =
                pricingService.calculateSurchargePercentage(
                        weather.temp()
                );

        BigDecimal finalPrice =
                pricingService.calculateFinalPrice(
                        room.basePrice(),
                        weather.temp()
                );

        return new BookingQuote(
                room.roomId(),
                room.location().name(),
                room.capacity(),
                bookingDate,
                room.basePrice(),
                weather.temp(),
                surcharge,
                finalPrice
        );
    }

    // Confirm and persist a booking
    public Booking createBooking(
            Long roomId,
            LocalDate bookingDate,
            String userId,
            BigDecimal quotedPrice) {

        validateUser(userId);

        // Recalculate pricing and check availability
        BookingQuote quote =
                getBookingQuote(roomId, bookingDate);

        // Prevent confirmation at an unexpected price
        if (quotedPrice == null ||
                quotedPrice.compareTo(quote.finalPrice()) != 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Booking price has changed. Please request a new quote"
            );
        }

        Booking booking = new Booking(
                quote.roomId(),
                userId,
                quote.bookingDate(),
                quote.basePrice(),
                quote.forecastTemperature(),
                quote.finalPrice()
        );

        try {

            return bookingRepository.saveAndFlush(booking);

        } catch (DataIntegrityViolationException exception) {

            // Handle simultaneous booking requests
            Throwable cause = exception;

            while (cause != null) {

                if (cause instanceof ConstraintViolationException violation
                        && "uq_booking_room_date".equals(
                                violation.getConstraintName())) {

                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Room has already been booked for this date",
                            exception
                    );
                }

                cause = cause.getCause();
            }

            throw exception;
        }
    }

    // Retrieve all bookings for an authenticated customer
    public List<Booking> getUserBookings(String userId) {

        validateUser(userId);

        return bookingRepository
                .findByUserIdOrderByBookingDateAsc(userId);
    }

    // Retrieve an individual customer booking
    public Booking getUserBooking(
            Long bookingId,
            String userId) {

        validateUser(userId);

        return bookingRepository
                .findByBookingIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Booking not found"
                ));
    }
}