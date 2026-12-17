package com.hotelbooking.booking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Generated;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "bookings",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_booking_room_date",
                        columnNames = {"room_id", "booking_date"}
                )
        }
)
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "booking_id")
    private Long bookingId;

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "user_id", nullable = false, length = 255)
    private String userId;

    @Column(name = "booking_date", nullable = false)
    private LocalDate bookingDate;

    @Column(
            name = "base_price",
            nullable = false,
            precision = 10,
            scale = 2
    )
    private BigDecimal basePrice;

    @Column(name = "forecast_temperature", nullable = false)
    private Integer forecastTemperature;

    @Column(
            name = "final_price",
            nullable = false,
            precision = 10,
            scale = 2
    )
    private BigDecimal finalPrice;

    @Generated
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(
            name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private Instant createdAt;

    // Required by JPA
    protected Booking() {
    }

    // Constructor for new bookings
    public Booking(
            Long roomId,
            String userId,
            LocalDate bookingDate,
            BigDecimal basePrice,
            Integer forecastTemperature,
            BigDecimal finalPrice) {

        this.roomId = roomId;
        this.userId = userId;
        this.bookingDate = bookingDate;
        this.basePrice = basePrice;
        this.forecastTemperature = forecastTemperature;
        this.finalPrice = finalPrice;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public String getUserId() {
        return userId;
    }

    public LocalDate getBookingDate() {
        return bookingDate;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public Integer getForecastTemperature() {
        return forecastTemperature;
    }

    public BigDecimal getFinalPrice() {
        return finalPrice;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}