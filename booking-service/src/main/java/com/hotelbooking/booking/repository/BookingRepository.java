package com.hotelbooking.booking.repository;

import com.hotelbooking.booking.model.Booking;

import org.springframework.data.repository.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingRepository
        extends Repository<Booking, Long> {

    // Save a confirmed booking
    <S extends Booking> S saveAndFlush(S booking);

    // Check whether a room is already booked
    boolean existsByRoomIdAndBookingDate(
            Long roomId,
            LocalDate bookingDate
    );

    // Retrieve bookings belonging to an authenticated user
    List<Booking> findByUserIdOrderByBookingDateAsc(
            String userId
    );

    // Retrieve an individual booking belonging to a user
    Optional<Booking> findByBookingIdAndUserId(
            Long bookingId,
            String userId
    );
}