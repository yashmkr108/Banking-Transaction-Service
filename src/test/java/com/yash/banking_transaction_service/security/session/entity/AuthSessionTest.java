package com.yash.banking_transaction_service.security.session.entity;

import com.yash.banking_transaction_service.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;

public class AuthSessionTest {

    @Test
    @DisplayName("Should create auth session")
    void shouldCreateAuthSession() {
        // Arrange
        User user = new User("John Wick",
                "john@gmail.com",
                "password-hash"
        );
        Duration duration = Duration.ofDays(7);
        Instant now = Instant.now();
        Instant expiredAt = now.plus(duration);

        // Act
        AuthSession session = new AuthSession(user, expiredAt);

        // Assert
        assertEquals(user, session.getUser());
        assertEquals(expiredAt, session.getExpiredAt());
        assertNull(session.getRevokedAt());

        // Because jpa is not involved
        // Timestamps are initialized during JPA persistence.
        assertNull(session.getCreatedAt());
        assertNull(session.getLastUsedAt());
    }

}
