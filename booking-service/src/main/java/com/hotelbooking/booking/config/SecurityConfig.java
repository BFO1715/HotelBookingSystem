package com.hotelbooking.booking.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.util.Objects;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final String issuerUri;
    private final String jwkSetUri;
    private final String clientId;

    public SecurityConfig(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
            String issuerUri,

            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
            String jwkSetUri,

            @Value("${cognito.client-id}")
            String clientId
    ) {
        this.issuerUri = issuerUri;
        this.jwkSetUri = jwkSetUri;
        this.clientId = clientId;
    }

    // Configure REST API authentication and authorisation
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http
                // Authentication uses bearer tokens in request headers
                .csrf(csrf -> csrf.disable())

                // Prevent server-side authentication sessions
                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                // Disable traditional browser authentication
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())

                // Define endpoint access permissions
                .authorizeHttpRequests(auth -> auth

                        // Allow internal error handling
                        .dispatcherTypeMatchers(
                                DispatcherType.ERROR
                        ).permitAll()

                        // Public application health checks
                        .requestMatchers(
                                HttpMethod.GET,
                                "/actuator/health",
                                "/actuator/health/liveness",
                                "/actuator/health/readiness"
                        ).permitAll()

                        // Public booking availability and quotations
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/bookings/availability",
                                "/api/bookings/quote"
                        ).permitAll()

                        // Only authenticated customers can book
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/bookings"
                        ).authenticated()

                        // Only authenticated customers can retrieve bookings
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/bookings",
                                "/api/bookings/{bookingId}"
                        ).authenticated()

                        // Deny access to all other endpoints
                        .anyRequest().denyAll()
                )

                // Configure Amazon Cognito JWT authentication
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(
                                authenticationEntryPoint()
                        )
                        .accessDeniedHandler(
                                accessDeniedHandler()
                        )
                )

                // Return consistent JSON security errors
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(
                                authenticationEntryPoint()
                        )
                        .accessDeniedHandler(
                                accessDeniedHandler()
                        )
                );

        return http.build();
    }

    // Validate Amazon Cognito access tokens
    @Bean
    public JwtDecoder jwtDecoder() {

        // Verify digital signatures using Cognito public keys
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withJwkSetUri(jwkSetUri)
                .build();

        // Validate the trusted issuer and token timestamps
        OAuth2TokenValidator<Jwt> issuerValidator =
                JwtValidators.createDefaultWithIssuer(issuerUri);

        // Require an expiry timestamp
        OAuth2TokenValidator<Jwt> expiryValidator =
                new JwtClaimValidator<Object>(
                        "exp",
                        Objects::nonNull
                );

        // Accept access tokens only
        OAuth2TokenValidator<Jwt> tokenUseValidator =
                new JwtClaimValidator<Object>(
                        "token_use",
                        "access"::equals
                );

        // Ensure the token belongs to our application client
        OAuth2TokenValidator<Jwt> clientValidator =
                new JwtClaimValidator<Object>(
                        "client_id",
                        clientId::equals
                );

        // Require a valid customer identifier
        OAuth2TokenValidator<Jwt> subjectValidator =
                new JwtClaimValidator<Object>(
                        "sub",
                        subject -> subject instanceof String value
                                && !value.isBlank()
                );

        // Apply all validation rules
        OAuth2TokenValidator<Jwt> combinedValidator =
                new DelegatingOAuth2TokenValidator<>(
                        issuerValidator,
                        expiryValidator,
                        tokenUseValidator,
                        clientValidator,
                        subjectValidator
                );

        decoder.setJwtValidator(combinedValidator);

        return decoder;
    }

    // HTTP 401 - Missing or invalid authentication
    private AuthenticationEntryPoint authenticationEntryPoint() {

        return (request, response, exception) -> {

            response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED
            );

            response.setHeader(
                    "WWW-Authenticate",
                    "Bearer"
            );

            response.setContentType(
                    MediaType.APPLICATION_JSON_VALUE
            );

            response.setCharacterEncoding("UTF-8");

            response.getWriter().write(
                    """
                    {
                        "status": "error",
                        "message": "Authentication is required"
                    }
                    """
            );
        };
    }

    // HTTP 403 - Authenticated but insufficient permissions
    private AccessDeniedHandler accessDeniedHandler() {

        return (request, response, exception) -> {

            response.setStatus(
                    HttpServletResponse.SC_FORBIDDEN
            );

            response.setContentType(
                    MediaType.APPLICATION_JSON_VALUE
            );

            response.setCharacterEncoding("UTF-8");

            response.getWriter().write(
                    """
                    {
                        "status": "error",
                        "message": "Access denied"
                    }
                    """
            );
        };
    }
}