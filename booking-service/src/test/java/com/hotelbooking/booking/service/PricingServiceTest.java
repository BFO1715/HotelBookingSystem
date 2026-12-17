package com.hotelbooking.booking.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PricingServiceTest {

    private PricingService pricingService;

    private static final BigDecimal BASE_PRICE =
            new BigDecimal("175.00");

    @BeforeEach
    void setUp() {
        pricingService = new PricingService(20);
    }

    // Test all pricing bands and their boundaries
    @ParameterizedTest(
            name = "Temperature {0}C - Surcharge {1}% - Price {2}"
    )
    @CsvSource({

            // No additional charge
            "20, 0, 175.00",
            "18, 0, 175.00",
            "22, 0, 175.00",

            // 10% additional charge
            "17, 10, 192.50",
            "23, 10, 192.50",
            "15, 10, 192.50",
            "25, 10, 192.50",

            // 20% additional charge
            "14, 20, 210.00",
            "26, 20, 210.00",
            "10, 20, 210.00",
            "30, 20, 210.00",

            // 30% additional charge
            "9, 30, 227.50",
            "31, 30, 227.50",
            "0, 30, 227.50",
            "40, 30, 227.50",

            // 50% additional charge
            "-1, 50, 262.50",
            "41, 50, 262.50",
            "-5, 50, 262.50"
    })
    void shouldCalculateCorrectBookingPrice(
            int temperature,
            int expectedSurcharge,
            String expectedPrice) {

        int surcharge =
                pricingService.calculateSurchargePercentage(
                        temperature
                );

        BigDecimal finalPrice =
                pricingService.calculateFinalPrice(
                        BASE_PRICE,
                        temperature
                );

        assertEquals(expectedSurcharge, surcharge);

        assertEquals(
                new BigDecimal(expectedPrice),
                finalPrice
        );
    }

    // Test 19 - Reject zero base price
    @Test
    void shouldRejectZeroBasePrice() {

        assertThrows(
                IllegalArgumentException.class,
                () -> pricingService.calculateFinalPrice(
                        BigDecimal.ZERO, 20
                )
        );
    }

    // Test 20 - Reject negative base price
    @Test
    void shouldRejectNegativeBasePrice() {

        assertThrows(
                IllegalArgumentException.class,
                () -> pricingService.calculateFinalPrice(
                        new BigDecimal("-175.00"), 20
                )
        );
    }

    // Test 21 - Reject missing base price
    @Test
    void shouldRejectNullBasePrice() {

        assertThrows(
                IllegalArgumentException.class,
                () -> pricingService.calculateFinalPrice(
                        null, 20
                )
        );
    }

    // Test 22 - Verify monetary rounding
    @Test
    void shouldRoundToTwoDecimalPlaces() {

        BigDecimal result =
                pricingService.calculateFinalPrice(
                        new BigDecimal("100.05"), 17
                );

        assertEquals(
                new BigDecimal("110.06"),
                result
        );
    }

    // Test 23 - Verify alternative room prices
    @Test
    void shouldSupportDifferentBasePrices() {

        BigDecimal result =
                pricingService.calculateFinalPrice(
                        new BigDecimal("200.00"), 10
                );

        assertEquals(
                new BigDecimal("240.00"),
                result
        );
    }

    // Test 24 - Verify configurable target temperature
    @Test
    void shouldSupportAlternativeTargetTemperature() {

        PricingService alternativePricingService =
                new PricingService(22);

        BigDecimal result =
                alternativePricingService.calculateFinalPrice(
                        BASE_PRICE, 24
                );

        assertEquals(
                new BigDecimal("175.00"),
                result
        );
    }
}
