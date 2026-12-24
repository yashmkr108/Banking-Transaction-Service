package com.yash.banking_transaction_service.security.session.entity;

import com.yash.banking_transaction_service.entity.User;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

public class RefreshTokenTest {

    @Test
    void shouldCreateRefreshToken(){
        // Arrange
        User user = new User("John Wick",
                "john@gmail.com",
                "password-hash"
        );
        Duration duration = Duration.ofDays(7);
        Instant now = Instant.now();
        Instant expiredAt = now.plus(duration);
        AuthSession session = new AuthSession(user, expiredAt);
        String tokenHash = "WWFzaEAxMjM=";

        // Act
        RefreshToken token = new RefreshToken(
                session,
                tokenHash,
                expiredAt
        );

        // Assert
        assertEquals(session,token.getSession());
        assertEquals(tokenHash,token.getTokenHash());
        assertEquals(expiredAt,token.getExpiredAt());
        assertNull(token.getCreatedAt());
        assertNull(token.getConsumedAt());
        assertNull(token.getRevokedAt());
        assertNull(token.getReplacedBy());
    }
}
