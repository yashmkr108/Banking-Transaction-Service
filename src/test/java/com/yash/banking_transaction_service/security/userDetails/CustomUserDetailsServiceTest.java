package com.yash.banking_transaction_service.security.userDetails;

import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService customUserDetailsService;

    @Test
    @DisplayName("Should load user details successfully when user exists")
    void shouldLoadUserDetailsSuccessfully() {
        User user = new User(
                "John Wick",
                "john@example.com",
                "hashedPassword"
        );

        when(userRepository.findByEmail("john@example.com"))
                .thenReturn(Optional.of(user));

        UserDetails result =
                customUserDetailsService.loadUserByUsername("john@example.com");

        assertNotNull(result);
        assertInstanceOf(CustomeUserDetails.class, result);
        assertEquals("john@example.com", result.getUsername());
        assertEquals("hashedPassword", result.getPassword());

        verify(userRepository).findByEmail("john@example.com");
    }

    @Test
    @DisplayName("Should throw UsernameNotFoundException when user does not exist")
    void shouldThrowExceptionWhenUserNotFound() {
        when(userRepository.findByEmail("john@example.com"))
                .thenReturn(Optional.empty());

        UsernameNotFoundException exception = assertThrows(
                UsernameNotFoundException.class,
                () -> customUserDetailsService.loadUserByUsername("john@example.com")
        );

        assertEquals("User not found", exception.getMessage());

        verify(userRepository).findByEmail("john@example.com");
    }
}