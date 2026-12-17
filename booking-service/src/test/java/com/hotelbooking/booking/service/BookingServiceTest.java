package com.hotelbooking.booking.service;

import com.hotelbooking.booking.client.RoomSearchClient;
import com.hotelbooking.booking.client.WeatherClient;
import com.hotelbooking.booking.dto.BookingQuote;
import com.hotelbooking.booking.dto.RoomResponse;
import com.hotelbooking.booking.dto.WeatherResponse;
import com.hotelbooking.booking.model.Booking;
import com.hotelbooking.booking.repository.BookingRepository;

import org.hibernate.exception.ConstraintViolationException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingServiceTest {

    private BookingRepository bookingRepository;
    private RoomSearchClient roomSearchClient;
    private WeatherClient weatherClient;
    private BookingService bookingService;

    private LocalDate today;
    private LocalDate bookingDate;

    private static final Long ROOM_ID = 4L;
    private static final String USER_ID = "test-customer-001";

    private static final BigDecimal BASE_PRICE =
            new BigDecimal("175.00");

    private static final BigDecimal FINAL_PRICE =
            new BigDecimal("262.50");

    @BeforeEach
    void setUp() {

        bookingRepository = mock(BookingRepository.class);
        roomSearchClient = mock(RoomSearchClient.class);
        weatherClient = mock(WeatherClient.class);

        PricingService pricingService = new PricingService(20);

        bookingService = new BookingService(
                bookingRepository,
                roomSearchClient,
                weatherClient,
                pricingService,
                90
        );

        today = LocalDate.now(ZoneId.of("Europe/London"));
        bookingDate = today.plusDays(7);
    }

    // Create simulated room information
    private RoomResponse createRoom() {

        return new RoomResponse(
                ROOM_ID,
                new RoomResponse.LocationResponse(
                        4L, "Dundee"
                ),
                25,
                BASE_PRICE
        );
    }

    // Configure successful external service responses
    private void configureAvailableBooking() {

        when(roomSearchClient.getRoom(ROOM_ID))
                .thenReturn(createRoom());

        when(bookingRepository.existsByRoomIdAndBookingDate(
                ROOM_ID, bookingDate))
                .thenReturn(false);

        when(weatherClient.getForecast(4L, bookingDate))
                .thenReturn(new WeatherResponse(
                        "success",
                        "Dundee",
                        bookingDate,
                        -5
                ));
    }

    // Tests 1-2: Accept valid booking window boundaries
    @ParameterizedTest
    @ValueSource(ints = {0, 89})
    void shouldAcceptValidBookingDates(int daysAhead) {

        LocalDate date = today.plusDays(daysAhead);

        when(roomSearchClient.getRoom(ROOM_ID))
                .thenReturn(createRoom());

        when(bookingRepository.existsByRoomIdAndBookingDate(
                ROOM_ID, date))
                .thenReturn(false);

        assertTrue(
                bookingService.isRoomAvailable(ROOM_ID, date)
        );
    }

    // Test 3: Identify an unavailable room
    @Test
    void shouldIdentifyUnavailableRoom() {

        when(roomSearchClient.getRoom(ROOM_ID))
                .thenReturn(createRoom());

        when(bookingRepository.existsByRoomIdAndBookingDate(
                ROOM_ID, bookingDate))
                .thenReturn(true);

        assertFalse(
                bookingService.isRoomAvailable(
                        ROOM_ID, bookingDate
                )
        );
    }

    // Tests 4-5: Reject past and out-of-range dates
    @ParameterizedTest
    @ValueSource(ints = {-1, 90})
    void shouldRejectInvalidBookingDates(int daysAhead) {

        LocalDate date = today.plusDays(daysAhead);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.isRoomAvailable(
                        ROOM_ID, date
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                bookingRepository,
                roomSearchClient,
                weatherClient
        );
    }

    // Test 6: Reject missing booking date
    @Test
    void shouldRejectMissingBookingDate() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.isRoomAvailable(
                        ROOM_ID, null
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    // Test 7: Generate an accurate booking quotation
    @Test
    void shouldGenerateCorrectBookingQuote() {

        configureAvailableBooking();

        BookingQuote quote = bookingService.getBookingQuote(
                ROOM_ID,
                bookingDate
        );

        assertEquals(ROOM_ID, quote.roomId());
        assertEquals("Dundee", quote.location());
        assertEquals(25, quote.capacity());
        assertEquals(bookingDate, quote.bookingDate());
        assertEquals(BASE_PRICE, quote.basePrice());
        assertEquals(-5, quote.forecastTemperature());
        assertEquals(50, quote.surchargePercentage());
        assertEquals(FINAL_PRICE, quote.finalPrice());

        verify(bookingRepository, never())
                .saveAndFlush(any(Booking.class));
    }

    // Test 8: Reject inconsistent weather location
    @Test
    void shouldRejectWeatherLocationMismatch() {

        configureAvailableBooking();

        when(weatherClient.getForecast(4L, bookingDate))
                .thenReturn(new WeatherResponse(
                        "success",
                        "Glasgow",
                        bookingDate,
                        -5
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.getBookingQuote(
                        ROOM_ID, bookingDate
                )
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );
    }

    // Test 9: Successfully create a booking
    @Test
    void shouldCreateValidBooking() {

        configureAvailableBooking();

        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Booking booking = bookingService.createBooking(
                ROOM_ID,
                bookingDate,
                USER_ID,
                FINAL_PRICE
        );

        assertNotNull(booking);
        assertEquals(ROOM_ID, booking.getRoomId());
        assertEquals(USER_ID, booking.getUserId());
        assertEquals(bookingDate, booking.getBookingDate());
        assertEquals(BASE_PRICE, booking.getBasePrice());
        assertEquals(-5, booking.getForecastTemperature());
        assertEquals(FINAL_PRICE, booking.getFinalPrice());

        verify(bookingRepository, times(1))
                .saveAndFlush(any(Booking.class));
    }

    // Test 10: Prevent duplicate booking
    @Test
    void shouldRejectExistingBooking() {

        when(roomSearchClient.getRoom(ROOM_ID))
                .thenReturn(createRoom());

        when(bookingRepository.existsByRoomIdAndBookingDate(
                ROOM_ID, bookingDate))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.createBooking(
                        ROOM_ID,
                        bookingDate,
                        USER_ID,
                        FINAL_PRICE
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verifyNoInteractions(weatherClient);

        verify(bookingRepository, never())
                .saveAndFlush(any(Booking.class));
    }

    // Tests 11-13: Reject modified or missing prices
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"1.00", "300.00"})
    void shouldRejectIncorrectQuotedPrice(String price) {

        configureAvailableBooking();

        BigDecimal quotedPrice =
                price == null ? null : new BigDecimal(price);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.createBooking(
                        ROOM_ID,
                        bookingDate,
                        USER_ID,
                        quotedPrice
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .saveAndFlush(any(Booking.class));
    }

    // Tests 14-16: Reject missing customer identity
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void shouldRejectUnauthenticatedBooking(String userId) {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.createBooking(
                        ROOM_ID,
                        bookingDate,
                        userId,
                        FINAL_PRICE
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                bookingRepository,
                roomSearchClient,
                weatherClient
        );
    }

    // Test 17: Simulate simultaneous reservation conflict
    @Test
    void shouldHandleConcurrentBookingConflict() {

        configureAvailableBooking();

        ConstraintViolationException violation =
                mock(ConstraintViolationException.class);

        when(violation.getConstraintName())
                .thenReturn("uq_booking_room_date");

        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate booking",
                        violation
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.createBooking(
                        ROOM_ID,
                        bookingDate,
                        USER_ID,
                        FINAL_PRICE
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals(
                "Room has already been booked for this date",
                exception.getReason()
        );
    }

    // Test 18: Preserve unrelated database failures
    @Test
    void shouldPropagateOtherDatabaseErrors() {

        configureAvailableBooking();

        DataIntegrityViolationException databaseError =
                new DataIntegrityViolationException(
                        "Unexpected database error"
                );

        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenThrow(databaseError);

        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> bookingService.createBooking(
                        ROOM_ID,
                        bookingDate,
                        USER_ID,
                        FINAL_PRICE
                )
        );

        assertSame(databaseError, exception);
    }

    // Test 19: Retrieve authenticated customer bookings
    @Test
    void shouldRetrieveCustomerBookings() {

        Booking booking = new Booking(
                ROOM_ID,
                USER_ID,
                bookingDate,
                BASE_PRICE,
                -5,
                FINAL_PRICE
        );

        when(bookingRepository
                .findByUserIdOrderByBookingDateAsc(USER_ID))
                .thenReturn(List.of(booking));

        List<Booking> bookings =
                bookingService.getUserBookings(USER_ID);

        assertEquals(1, bookings.size());
        assertEquals(USER_ID, bookings.get(0).getUserId());

        verify(bookingRepository)
                .findByUserIdOrderByBookingDateAsc(USER_ID);
    }

    // Test 20: Prevent access to another customer's booking
    @Test
    void shouldRejectAccessToAnotherCustomersBooking() {

        when(bookingRepository.findByBookingIdAndUserId(
                1L, "another-customer"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.getUserBooking(
                        1L, "another-customer"
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(bookingRepository)
                .findByBookingIdAndUserId(
                        1L, "another-customer"
                );
    }
}