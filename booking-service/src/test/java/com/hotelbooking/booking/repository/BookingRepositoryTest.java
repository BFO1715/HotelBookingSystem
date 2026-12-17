package com.hotelbooking.booking.repository;

import com.hotelbooking.booking.client.RoomSearchClient;
import com.hotelbooking.booking.client.WeatherClient;
import com.hotelbooking.booking.dto.RoomResponse;
import com.hotelbooking.booking.dto.WeatherResponse;
import com.hotelbooking.booking.model.Booking;
import com.hotelbooking.booking.service.BookingService;
import com.hotelbooking.booking.service.PricingService;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest(
        showSql = false,
        properties = {
            "spring.datasource.url=jdbc:tc:postgresql:17:///booking_test?TC_INITSCRIPT=booking-test.sql",
            "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
            "spring.datasource.username=test",
            "spring.datasource.password=test",
            "spring.jpa.hibernate.ddl-auto=validate"
        }
)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class BookingRepositoryTest {

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private DataSource dataSource;

    private static final BigDecimal BASE_PRICE =
            new BigDecimal("175.00");

    private static final BigDecimal FINAL_PRICE =
            new BigDecimal("262.50");

    private static final LocalDate BOOKING_DATE =
            LocalDate.of(2027, 1, 15);

    private Booking createBooking(
            Long roomId,
            String userId,
            LocalDate date) {

        return new Booking(
                roomId,
                userId,
                date,
                BASE_PRICE,
                -5,
                FINAL_PRICE
        );
    }

    // Test 1 - Save and retrieve a complete booking
    @Test
    void shouldSaveAndRetrieveBooking() {

        Booking booking = createBooking(
                4L,
                "customer-a",
                BOOKING_DATE
        );

        Booking saved =
                bookingRepository.saveAndFlush(booking);

        assertNotNull(saved.getBookingId());

        entityManager.clear();

        Booking retrieved =
                bookingRepository.findByBookingIdAndUserId(
                        saved.getBookingId(),
                        "customer-a"
                ).orElseThrow();

        assertEquals(4L, retrieved.getRoomId());
        assertEquals("customer-a", retrieved.getUserId());
        assertEquals(BOOKING_DATE, retrieved.getBookingDate());
        assertEquals(BASE_PRICE, retrieved.getBasePrice());
        assertEquals(-5, retrieved.getForecastTemperature());
        assertEquals(FINAL_PRICE, retrieved.getFinalPrice());
        assertNotNull(retrieved.getCreatedAt());
    }

    // Test 2 - Verify room availability queries
    @Test
    void shouldDetectExistingReservation() {

        assertFalse(
                bookingRepository.existsByRoomIdAndBookingDate(
                        4L, BOOKING_DATE
                )
        );

        bookingRepository.saveAndFlush(
                createBooking(4L, "customer-a", BOOKING_DATE)
        );

        assertTrue(
                bookingRepository.existsByRoomIdAndBookingDate(
                        4L, BOOKING_DATE
                )
        );

        assertFalse(
                bookingRepository.existsByRoomIdAndBookingDate(
                        4L, BOOKING_DATE.plusDays(1)
                )
        );
    }

    // Test 3 - Verify database duplicate protection
    @Test
    void shouldPreventDuplicateBookings() {

        bookingRepository.saveAndFlush(
                createBooking(4L, "customer-a", BOOKING_DATE)
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> bookingRepository.saveAndFlush(
                        createBooking(
                                4L,
                                "customer-b",
                                BOOKING_DATE
                        )
                )
        );
    }

    // Test 4 - Permit alternative rooms and dates
    @Test
    void shouldAllowDifferentRoomsAndDates() {

        bookingRepository.saveAndFlush(
                createBooking(4L, "customer-a", BOOKING_DATE)
        );

        bookingRepository.saveAndFlush(
                createBooking(6L, "customer-b", BOOKING_DATE)
        );

        bookingRepository.saveAndFlush(
                createBooking(
                        4L,
                        "customer-a",
                        BOOKING_DATE.plusDays(1)
                )
        );

        List<Booking> bookings =
                bookingRepository
                        .findByUserIdOrderByBookingDateAsc(
                                "customer-a"
                        );

        assertEquals(2, bookings.size());

        assertEquals(
                BOOKING_DATE,
                bookings.get(0).getBookingDate()
        );

        assertEquals(
                BOOKING_DATE.plusDays(1),
                bookings.get(1).getBookingDate()
        );
    }

    // Test 5 - Verify customer booking isolation
    @Test
    void shouldRestrictBookingToCorrectCustomer() {

        Booking saved = bookingRepository.saveAndFlush(
                createBooking(4L, "customer-a", BOOKING_DATE)
        );

        Optional<Booking> authorised =
                bookingRepository.findByBookingIdAndUserId(
                        saved.getBookingId(),
                        "customer-a"
                );

        Optional<Booking> unauthorised =
                bookingRepository.findByBookingIdAndUserId(
                        saved.getBookingId(),
                        "customer-b"
                );

        assertTrue(authorised.isPresent());
        assertTrue(unauthorised.isEmpty());
    }

    // Test 6 - Genuine concurrent booking attempts
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldPreventConcurrentDoubleBooking()
            throws Exception {

        LocalDate date = LocalDate.now(
                ZoneId.of("Europe/London")
        ).plusDays(7);

        RoomSearchClient roomClient =
                mock(RoomSearchClient.class);

        WeatherClient weatherClient =
                mock(WeatherClient.class);

        PricingService pricingService =
                new PricingService(20);

        BookingService bookingService =
                new BookingService(
                        bookingRepository,
                        roomClient,
                        weatherClient,
                        pricingService,
                        90
                );

        RoomResponse room = new RoomResponse(
                6L,
                new RoomResponse.LocationResponse(
                        6L,
                        "Perth"
                ),
                25,
                BASE_PRICE
        );

        when(roomClient.getRoom(6L))
                .thenReturn(room);

        // Both customers must pass the availability check
        // before either can proceed to the database insert
        CyclicBarrier barrier = new CyclicBarrier(2);

        when(weatherClient.getForecast(6L, date))
                .thenAnswer(invocation -> {

                    barrier.await(15, TimeUnit.SECONDS);

                    return new WeatherResponse(
                            "success",
                            "Perth",
                            date,
                            -5
                    );
                });

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {

            Future<String> customerA = executor.submit(
                    () -> attemptBooking(
                            bookingService,
                            "concurrent-customer-a",
                            date
                    )
            );

            Future<String> customerB = executor.submit(
                    () -> attemptBooking(
                            bookingService,
                            "concurrent-customer-b",
                            date
                    )
            );

            String resultA =
                    customerA.get(30, TimeUnit.SECONDS);

            String resultB =
                    customerB.get(30, TimeUnit.SECONDS);

            List<String> results =
                    List.of(resultA, resultB);

            long successfulBookings = results.stream()
                    .filter("ACCEPTED"::equals)
                    .count();

            long rejectedBookings = results.stream()
                    .filter("REJECTED"::equals)
                    .count();

            JdbcTemplate jdbcTemplate =
                    new JdbcTemplate(dataSource);

            Integer databaseCount =
                    jdbcTemplate.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM bookings
                            WHERE room_id = ?
                            AND booking_date = ?
                            """,
                            Integer.class,
                            6L,
                            date
                    );

            System.out.println();
            System.out.println("============================================");
            System.out.println("CONCURRENT BOOKING INTEGRATION TEST");
            System.out.println("============================================");
            System.out.println("Location          : Perth");
            System.out.println("Booking date      : " + date);
            System.out.println("Customer A        : " + resultA);
            System.out.println("Customer B        : " + resultB);
            System.out.println("Accepted bookings : " + successfulBookings);
            System.out.println("Rejected bookings : " + rejectedBookings);
            System.out.println("Database records  : " + databaseCount);

            assertEquals(1, successfulBookings);
            assertEquals(1, rejectedBookings);
            assertEquals(1, databaseCount);

            System.out.println("DOUBLE BOOKING PREVENTION PASSED");
            System.out.println("============================================");

        } finally {

            executor.shutdownNow();

        }
    }

    private String attemptBooking(
            BookingService bookingService,
            String userId,
            LocalDate date) {

        try {

            bookingService.createBooking(
                    6L,
                    date,
                    userId,
                    FINAL_PRICE
            );

            return "ACCEPTED";

        } catch (ResponseStatusException exception) {

            if (exception.getStatusCode()
                    .equals(HttpStatus.CONFLICT)
                    && "Room has already been booked for this date"
                    .equals(exception.getReason())) {

                return "REJECTED";
            }

            throw exception;
        }
    }
}