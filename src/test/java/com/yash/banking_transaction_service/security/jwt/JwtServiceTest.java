package com.yash.banking_transaction_service.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

public class JwtServiceTest {
    private static final String SECRET = Base64.getEncoder()
            .encodeToString(
                    "01234567890123456789012345678901"
                            .getBytes(StandardCharsets.UTF_8)
            );

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET);
    }

    @Test
    @DisplayName("Should generate a valid JWT with correct claims")
    void shouldGenerateValidToken() {
        String email = "john@example.com";

        String token = jwtService.generateToken(email);

        assertNotNull(token);

        Claims claims = jwtService.extractClaims(token);

        assertEquals(email, claims.getSubject());
        assertNotNull(claims.getIssuedAt());
        assertNotNull(claims.getExpiration());

        long duration = claims.getExpiration().getTime()
                - claims.getIssuedAt().getTime();

        assertEquals(15 * 60 * 1000L, duration);
    }

    @Test
    @DisplayName("Should extract claims from a valid JWT")
    void shouldExtractClaimsSuccessfully() {
        String token = jwtService.generateToken("john@example.com");

        Claims claims = jwtService.extractClaims(token);

        assertNotNull(claims);
        assertEquals("john@example.com", claims.getSubject());
    }

    @Test
    @DisplayName("Should reject an invalid JWT")
    void shouldRejectInvalidToken() {
        assertThrows(
                JwtException.class,
                () -> jwtService.extractClaims("invalid.jwt.token")
        );
    }

    @Test
    @DisplayName("Should extract email from a valid JWT")
    void shouldExtractEmailSuccessfully() {
        String token = jwtService.generateToken("john@example.com");

        String email = jwtService.extractEmail(token);

        assertEquals("john@example.com", email);
    }
}
