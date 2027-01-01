package com.yash.banking_transaction_service.security.userDetails;

import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.enums.UserRole;
import com.yash.banking_transaction_service.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerUserDetailsTest {

    private User user;
    private CustomeUserDetails userDetails;

    @BeforeEach
    void setUp() {
        user = mock(User.class);
        userDetails = new CustomeUserDetails(user);
    }

    @Test
    @DisplayName("Should return user's role as Spring Security authority")
    void shouldReturnUserAuthorities() {
        when(user.getRole()).thenReturn(UserRole.USER);

        var authorities = userDetails.getAuthorities();

        assertEquals(1, authorities.size());
        assertTrue(authorities.contains(
                new SimpleGrantedAuthority("ROLE_USER")
        ));

        verify(user).getRole();
    }

    @Test
    @DisplayName("Should return user's password hash")
    void shouldReturnUserPassword() {
        when(user.getPasswordHash()).thenReturn("hashedPassword");

        assertEquals("hashedPassword", userDetails.getPassword());

        verify(user).getPasswordHash();
    }

    @Test
    @DisplayName("Should return user's email as username")
    void shouldReturnUserEmail() {
        when(user.getEmail()).thenReturn("john@example.com");

        assertEquals("john@example.com", userDetails.getUsername());

        verify(user).getEmail();
    }

    @Test
    @DisplayName("Should return true when user status is active")
    void shouldReturnTrueWhenUserIsActive() {
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);

        assertTrue(userDetails.isEnabled());

        verify(user).getStatus();
    }

    @Test
    @DisplayName("Should return false when user status is not active")
    void shouldReturnFalseWhenUserIsNotActive() {
        when(user.getStatus()).thenReturn(UserStatus.BLOCKED);

        assertFalse(userDetails.isEnabled());

        verify(user).getStatus();
    }
}