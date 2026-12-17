package com.hotelbooking.booking.client;

import com.hotelbooking.booking.dto.RoomResponse;
import com.hotelbooking.booking.dto.WeatherResponse;
import com.hotelbooking.booking.service.PricingService;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class LiveBookingQuoteIT {

    @Test
    void shouldCalculateBookingPriceUsingLiveServices()
            throws Exception {

        // Load application configuration
        Properties properties = new Properties();

        try (InputStream input = getClass()
                .getResourceAsStream("/application.properties")) {

            assertNotNull(input);
            properties.load(input);
        }

        // Initialise live microservice clients
        RoomSearchClient roomSearchClient =
                new RoomSearchClient(
                        properties.getProperty("room-search.base-url")
                );

        WeatherClient weatherClient =
                new WeatherClient(
                        properties.getProperty("weather.base-url")
                );

        int targetTemperature = Integer.parseInt(
                properties.getProperty("booking.target-temperature")
        );

        PricingService pricingService =
                new PricingService(targetTemperature);

        // Define booking request
        Long roomId = 4L;
        LocalDate bookingDate = LocalDate.of(2027, 1, 15);

        System.out.println();
        System.out.println("================================================");
        System.out.println("LIVE AWS MICROSERVICE INTEGRATION TEST");
        System.out.println("================================================");

        // Step 1 - Retrieve room information
        RoomResponse room =
                roomSearchClient.getRoom(roomId);

        assertNotNull(room);
        assertEquals(4L, room.roomId());
        assertEquals("Dundee", room.location().name());
        assertEquals(25, room.capacity());

        assertEquals(
                0,
                new BigDecimal("175.00").compareTo(room.basePrice())
        );

        System.out.println("PASS - Room Search Service");
        System.out.println("Location          : " + room.location().name());
        System.out.println("Room ID           : " + room.roomId());
        System.out.println("Capacity          : " + room.capacity());
        System.out.println("Base price        : GBP " + room.basePrice());

        // Step 2 - Retrieve weather forecast
        WeatherResponse weather =
                weatherClient.getForecast(
                        room.location().locationId(),
                        bookingDate
                );

        assertNotNull(weather);
        assertEquals("success", weather.status());
        assertEquals(room.location().name(), weather.location());
        assertEquals(bookingDate, weather.date());
        assertEquals(-5, weather.temp());

        System.out.println("------------------------------------------------");
        System.out.println("PASS - Weather Service");
        System.out.println("Booking date      : " + weather.date());
        System.out.println("Forecast          : " + weather.temp() + " C");
        System.out.println("Target temperature: " + targetTemperature + " C");

        // Step 3 - Calculate dynamic booking price
        int difference = Math.abs(
                weather.temp() - targetTemperature
        );

        int surcharge =
                pricingService.calculateSurchargePercentage(
                        weather.temp()
                );

        BigDecimal finalPrice =
                pricingService.calculateFinalPrice(
                        room.basePrice(),
                        weather.temp()
                );

        assertEquals(25, difference);
        assertEquals(50, surcharge);
        assertEquals(new BigDecimal("262.50"), finalPrice);

        System.out.println("------------------------------------------------");
        System.out.println("PASS - Dynamic Pricing Service");
        System.out.println("Temperature diff  : " + difference + " C");
        System.out.println("Surcharge         : " + surcharge + "%");
        System.out.println("Additional cost   : GBP "
                + finalPrice.subtract(room.basePrice()));
        System.out.println("Final price       : GBP " + finalPrice);
        System.out.println("================================================");
        System.out.println("INTEGRATION TEST PASSED");
        System.out.println("================================================");
        System.out.println();
    }
}