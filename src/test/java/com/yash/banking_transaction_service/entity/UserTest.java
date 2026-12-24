package com.yash.banking_transaction_service.entity;

import com.yash.banking_transaction_service.enums.UserRole;
import com.yash.banking_transaction_service.enums.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class UserTest {

    @Test
    @DisplayName("Should create the user")
    void shouldCreateUser(){
        User user = new User(
                "John Wick",
                "john@gmail.com",
                "password-hash"
        );

        assertEquals("John Wick",user.getName());
        assertEquals("john@gmail.com",user.getEmail());
        assertEquals("password-hash",user.getPasswordHash());
        assertEquals(UserRole.USER,user.getRole());
        assertEquals(UserStatus.ACTIVE,user.getStatus());
        assertNotNull(user.getCreatedAt());
        assertNotNull(user.getUpdatedAt());
        assertEquals(user.getCreatedAt(),user.getUpdatedAt());
    }

    @Test
    @DisplayName("Should Update the updated at")
    void shouldUpdateUpdatedAt() {
        User user = new User(
                "John Wick",
                "john@gmail.com",
                "password-hash"
        );

        var originalUpdatedAt = user.getUpdatedAt();

        user.onUpdate();

        assertTrue(user.getUpdatedAt().compareTo(originalUpdatedAt) >= 0);
    }
}
