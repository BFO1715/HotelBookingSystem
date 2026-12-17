package com.hotelbooking.booking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class PricingService {

    private final int targetTemperature;

    public PricingService(
            @Value("${booking.target-temperature}") int targetTemperature) {

        this.targetTemperature = targetTemperature;
    }

    // Calculate the percentage surcharge
    public int calculateSurchargePercentage(
            int forecastTemperature) {

        long difference = Math.abs(
                (long) forecastTemperature - targetTemperature
        );

        if (difference <= 2) {
            return 0;
        }

        if (difference <= 5) {
            return 10;
        }

        if (difference <= 10) {
            return 20;
        }

        if (difference <= 20) {
            return 30;
        }

        return 50;
    }

    // Calculate the final booking price
    public BigDecimal calculateFinalPrice(
            BigDecimal basePrice,
            int forecastTemperature) {

        if (basePrice == null ||
                basePrice.compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Base price must be greater than zero"
            );
        }

        int surchargePercentage =
                calculateSurchargePercentage(forecastTemperature);

        BigDecimal multiplier = BigDecimal.valueOf(
                100L + surchargePercentage, 2
        );

        return basePrice
                .multiply(multiplier)
                .setScale(2, RoundingMode.HALF_UP);
    }
}