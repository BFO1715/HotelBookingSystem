package com.hotelbooking.booking.controller;

import com.hotelbooking.booking.config.SecurityConfig;
import com.hotelbooking.booking.dto.BookingQuote;
import com.hotelbooking.booking.model.Booking;
import com.hotelbooking.booking.service.BookingService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingController.class)
@Import(SecurityConfig.class)
class BookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    private static final Long ROOM_ID = 4L;

    private static final String USER_ID = "customer-001";

    private static final LocalDate DATE =
            LocalDate.now(ZoneId.of("Europe/London")).plusDays(7);

    private static final BigDecimal BASE_PRICE =
            new BigDecimal("175.00");

    private static final BigDecimal FINAL_PRICE =
            new BigDecimal("262.50");

    private static final String VALID_REQUEST = """
            {
                "roomId": 4,
                "bookingDate": "%s",
                "quotedPrice": 262.50
            }
            """.formatted(DATE);

    // Simulate an authenticated customer using a mock JWT
    private static RequestPostProcessor customerJwt() {

        return jwt().jwt(token -> token
                .subject(USER_ID)
                .claim("token_use", "access"));
    }

    // Create a simulated confirmed booking
    private Booking createBooking() {

        Booking booking = mock(Booking.class);

        when(booking.getBookingId()).thenReturn(1L);
        when(booking.getRoomId()).thenReturn(ROOM_ID);
        when(booking.getUserId()).thenReturn(USER_ID);
        when(booking.getBookingDate()).thenReturn(DATE);
        when(booking.getBasePrice()).thenReturn(BASE_PRICE);
        when(booking.getForecastTemperature()).thenReturn(-5);
        when(booking.getFinalPrice()).thenReturn(FINAL_PRICE);

        when(booking.getCreatedAt()).thenReturn(
                Instant.parse("2026-12-17T12:00:00Z")
        );

        return booking;
    }

    // Tests 1-2: Available and unavailable rooms
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldReturnRoomAvailability(
            boolean available) throws Exception {

        when(bookingService.isRoomAvailable(ROOM_ID, DATE))
                .thenReturn(available);

        mockMvc.perform(get("/api/bookings/availability")
                        .param("roomId", "4")
                        .param("date", DATE.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomId").value(4))
                .andExpect(jsonPath("$.bookingDate")
                        .value(DATE.toString()))
                .andExpect(jsonPath("$.available")
                        .value(available));
    }

    // Test 3: Retrieve a complete booking quote
    @Test
    void shouldReturnBookingQuote() throws Exception {

        BookingQuote quote = new BookingQuote(
                ROOM_ID,
                "Dundee",
                25,
                DATE,
                BASE_PRICE,
                -5,
                50,
                FINAL_PRICE
        );

        when(bookingService.getBookingQuote(ROOM_ID, DATE))
                .thenReturn(quote);

        mockMvc.perform(get("/api/bookings/quote")
                        .param("roomId", "4")
                        .param("date", DATE.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomId").value(4))
                .andExpect(jsonPath("$.location").value("Dundee"))
                .andExpect(jsonPath("$.capacity").value(25))
                .andExpect(jsonPath("$.bookingDate")
                        .value(DATE.toString()))
                .andExpect(jsonPath("$.basePrice").value(175.00))
                .andExpect(jsonPath("$.forecastTemperature")
                        .value(-5))
                .andExpect(jsonPath("$.surchargePercentage")
                        .value(50))
                .andExpect(jsonPath("$.finalPrice").value(262.50));
    }

    // Test 4: Create an authenticated booking
    @Test
    void shouldCreateAuthenticatedBooking() throws Exception {

        Booking booking = createBooking();

        when(bookingService.createBooking(
                eq(ROOM_ID),
                eq(DATE),
                eq(USER_ID),
                argThat(price -> price != null
                        && price.compareTo(FINAL_PRICE) == 0)
        )).thenReturn(booking);

        mockMvc.perform(post("/api/bookings")
                        .with(customerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").value(1))
                .andExpect(jsonPath("$.roomId").value(4))
                .andExpect(jsonPath("$.finalPrice").value(262.50))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.userId").doesNotExist());
    }

    // Test 5: Retrieve customer bookings
    @Test
    void shouldReturnCustomerBookings() throws Exception {

        Booking booking = createBooking();

        when(bookingService.getUserBookings(USER_ID))
                .thenReturn(List.of(booking));

        mockMvc.perform(get("/api/bookings")
                        .with(customerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bookingId").value(1))
                .andExpect(jsonPath("$[0].roomId").value(4))
                .andExpect(jsonPath("$[0].finalPrice")
                        .value(262.50));

        verify(bookingService).getUserBookings(USER_ID);
    }

    // Test 6: Retrieve an individual booking
    @Test
    void shouldReturnIndividualBooking() throws Exception {

        Booking booking = createBooking();

        when(bookingService.getUserBooking(1L, USER_ID))
                .thenReturn(booking);

        mockMvc.perform(get("/api/bookings/1")
                        .with(customerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(1))
                .andExpect(jsonPath("$.roomId").value(4))
                .andExpect(jsonPath("$.finalPrice").value(262.50));

        verify(bookingService).getUserBooking(1L, USER_ID);
    }

    // Test 7: Reject inaccessible booking references
    @Test
    void shouldReturnBookingNotFound() throws Exception {

        when(bookingService.getUserBooking(999L, USER_ID))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Booking not found"
                ));

        mockMvc.perform(get("/api/bookings/999")
                        .with(customerJwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Booking not found"));
    }

    // Tests 8-9: Reject unauthenticated booking retrieval
    @ParameterizedTest
    @ValueSource(strings = {
            "/api/bookings",
            "/api/bookings/1"
    })
    void shouldRejectUnauthenticatedRetrieval(
            String endpoint) throws Exception {

        mockMvc.perform(get(endpoint))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        "WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Authentication is required"));

        verifyNoInteractions(bookingService);
    }

    // Test 10: Reject unauthenticated reservation
    @Test
    void shouldRejectUnauthenticatedBooking() throws Exception {

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        "WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Authentication is required"));

        verifyNoInteractions(bookingService);
    }

    // Test 11: Reject missing booking date
    @Test
    void shouldRejectMissingDate() throws Exception {

        mockMvc.perform(get("/api/bookings/quote")
                        .param("roomId", "4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Missing required parameter: date"));

        verifyNoInteractions(bookingService);
    }

    // Test 12: Reject invalid date format
    @Test
    void shouldRejectInvalidDateFormat() throws Exception {

        mockMvc.perform(get("/api/bookings/quote")
                        .param("roomId", "4")
                        .param("date", "15-01-2027"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Invalid date. Expected format YYYY-MM-DD"));

        verifyNoInteractions(bookingService);
    }

    // Test 13: Reject negative booking price
    @Test
    void shouldRejectNegativePrice() throws Exception {

        String request = """
                {
                    "roomId": 4,
                    "bookingDate": "%s",
                    "quotedPrice": -10.00
                }
                """.formatted(DATE);

        mockMvc.perform(post("/api/bookings")
                        .with(customerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Quoted price must be positive"));

        verifyNoInteractions(bookingService);
    }

    // Test 14: Reject malformed JSON
    @Test
    void shouldRejectMalformedJson() throws Exception {

        mockMvc.perform(post("/api/bookings")
                        .with(customerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Invalid booking request format"));

        verifyNoInteractions(bookingService);
    }

    // Test 15: Return conflict for duplicate reservation
    @Test
    void shouldReturnBookingConflict() throws Exception {

        when(bookingService.createBooking(
                eq(ROOM_ID),
                eq(DATE),
                eq(USER_ID),
                any(BigDecimal.class)
        )).thenThrow(new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Room is already booked for the selected date"
        ));

        mockMvc.perform(post("/api/bookings")
                        .with(customerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Room is already booked for the selected date"));
    }

    // Test 16: Handle Weather Service outage
    @Test
    void shouldHandleWeatherServiceFailure() throws Exception {

        when(bookingService.getBookingQuote(ROOM_ID, DATE))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Weather Service is currently unavailable"
                ));

        mockMvc.perform(get("/api/bookings/quote")
                        .param("roomId", "4")
                        .param("date", DATE.toString()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Weather Service is currently unavailable"));
    }
}