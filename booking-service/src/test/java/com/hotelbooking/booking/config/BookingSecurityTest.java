package com.hotelbooking.booking.config;

import com.hotelbooking.booking.controller.BookingController;
import com.hotelbooking.booking.service.BookingService;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingController.class)
@Import(SecurityConfig.class)
class BookingSecurityTest {

    private static final String ISSUER =
            "https://issuer.example.test/pool";

    private static final String CLIENT =
            "booking-test-client";

    private static final String USER =
            "customer-001";

    private static final String PATH =
            "/api/bookings";

    private static RSAKey signingKey;

    private static HttpServer server;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    // Configure isolated JWT authentication environment
    @DynamicPropertySource
    static void configureSecurity(
            DynamicPropertyRegistry properties
    ) throws Exception {

        // Generate a temporary RSA signing key
        signingKey = new RSAKeyGenerator(2048)
                .keyID("test-key")
                .generate();

        // Expose only the public signing key
        byte[] keys = new JWKSet(signingKey.toPublicJWK())
                .toString()
                .getBytes(StandardCharsets.UTF_8);

        // Create a temporary local JWKS endpoint
        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        server.createContext("/keys", exchange -> {

            try (exchange) {

                exchange.getResponseHeaders().set(
                        "Content-Type",
                        "application/json"
                );

                exchange.sendResponseHeaders(
                        200,
                        keys.length
                );

                exchange.getResponseBody().write(keys);
            }
        });

        server.start();

        String uri = "http://127.0.0.1:"
                + server.getAddress().getPort()
                + "/keys";

        // Override production Cognito properties during testing
        properties.add(
                "spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> ISSUER
        );

        properties.add(
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> uri
        );

        properties.add(
                "cognito.client-id",
                () -> CLIENT
        );
    }

    // Shut down the temporary signing key endpoint
    @AfterAll
    static void stopServer() {

        if (server != null) {
            server.stop(0);
        }
    }

    // Test 1 - Accept a correctly signed access token
    @Test
    void validAccessTokenUsesCustomerSubject() throws Exception {

        when(bookingService.getUserBookings(USER))
                .thenReturn(List.of());

        mockMvc.perform(get(PATH)
                        .header(
                                "Authorization",
                                bearer("valid")
                        ))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(bookingService).getUserBookings(USER);
    }

    // Tests 2-11 - Reject invalid authentication tokens
    @ParameterizedTest(name = "Reject {0}")
    @ValueSource(strings = {
            "wrong signature",
            "wrong issuer",
            "wrong client",
            "ID token",
            "expired",
            "not yet valid",
            "missing expiry",
            "missing subject",
            "blank subject",
            "malformed token"
    })
    void invalidTokenReturns401(
            String scenario
    ) throws Exception {

        mockMvc.perform(get(PATH)
                        .header(
                                "Authorization",
                                bearer(scenario)
                        ))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        "WWW-Authenticate",
                        "Bearer"
                ))
                .andExpect(jsonPath("$.status")
                        .value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Authentication is required"));

        // Invalid requests must never reach the business logic
        verifyNoInteractions(bookingService);
    }

    // Test 12 - Reject prohibited operations
    @Test
    void authenticatedCustomerCannotDeleteBookings()
            throws Exception {

        mockMvc.perform(delete(PATH + "/1")
                        .header(
                                "Authorization",
                                bearer("valid")
                        ))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status")
                        .value("error"))
                .andExpect(jsonPath("$.message")
                        .value("Access denied"));

        verifyNoInteractions(bookingService);
    }

    // Generate signed JWTs for each authentication scenario
    private String bearer(
            String scenario
    ) throws Exception {

        if (scenario.equals("malformed token")) {
            return "Bearer invalid.access.token";
        }

        Instant now = Instant.now();

        RSAKey key = signingKey;

        // Create standard Cognito-style token claims
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .issueTime(Date.from(now.minusSeconds(600)))
                .claim("client_id", CLIENT)
                .claim("token_use", "access");

        // Configure customer identity
        if (!scenario.equals("missing subject")) {

            claims.subject(
                    scenario.equals("blank subject")
                            ? "   "
                            : USER
            );
        }

        // Configure token expiry
        if (!scenario.equals("missing expiry")) {

            long seconds = scenario.equals("expired")
                    ? -300
                    : 900;

            claims.expirationTime(
                    Date.from(now.plusSeconds(seconds))
            );
        }

        // Modify individual security attributes for negative tests
        switch (scenario) {

            case "wrong signature" ->
                    key = new RSAKeyGenerator(2048)
                            .generate();

            case "wrong issuer" ->
                    claims.issuer(
                            "https://other.example.test/pool"
                    );

            case "wrong client" ->
                    claims.claim(
                            "client_id",
                            "other-client"
                    );

            case "ID token" ->
                    claims.claim(
                            "token_use",
                            "id"
                    );

            case "not yet valid" ->
                    claims.notBeforeTime(
                            Date.from(now.plusSeconds(300))
                    );
        }

        // Create an RSA SHA-256 signed JWT
        JWSHeader header = new JWSHeader.Builder(
                JWSAlgorithm.RS256
        )
                .keyID(signingKey.getKeyID())
                .build();

        SignedJWT token = new SignedJWT(
                header,
                claims.build()
        );

        token.sign(new RSASSASigner(key));

        return "Bearer " + token.serialize();
    }
}