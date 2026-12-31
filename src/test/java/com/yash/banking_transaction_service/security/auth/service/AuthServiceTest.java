package com.yash.banking_transaction_service.security.auth.service;

import com.yash.banking_transaction_service.dto.UserResponse;
import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.exceptions.user.UserAlreadyExists;
import com.yash.banking_transaction_service.exceptions.user.UserNotFoundException;
import com.yash.banking_transaction_service.mapper.UserMapper;
import com.yash.banking_transaction_service.repository.UserRepository;
import com.yash.banking_transaction_service.security.auth.dto.*;
import com.yash.banking_transaction_service.security.jwt.JwtService;
import com.yash.banking_transaction_service.security.session.internal.RotatedRefreshToken;
import com.yash.banking_transaction_service.security.session.service.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserMapper userMapper;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    @Nested
    class RegisterTests {

        @Test
        @DisplayName("Should register user successfully")
        void shouldRegisterUserSuccessfully() {
            RegistrationRequest request = new RegistrationRequest(
                    "John Wick",
                    "john@example.com",
                    "password123"
            );

            String hashedPassword = "hashedPassword";

            User savedUser = new User(
                    request.name(),
                    request.email(),
                    hashedPassword
            );

            UserResponse expectedResponse = mock(UserResponse.class);

            when(userRepository.existsByEmail(request.email())).thenReturn(false);
            when(passwordEncoder.encode(request.password())).thenReturn(hashedPassword);
            when(userRepository.save(any(User.class))).thenReturn(savedUser);
            when(userMapper.toResponse(savedUser)).thenReturn(expectedResponse);

            UserResponse result = authService.register(request);

            assertSame(expectedResponse, result);

            ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
            verify(userRepository).save(userCaptor.capture());

            User capturedUser = userCaptor.getValue();

            assertEquals(request.name(), capturedUser.getName());
            assertEquals(request.email(), capturedUser.getEmail());
            assertEquals(hashedPassword, capturedUser.getPasswordHash());

            verify(userRepository).existsByEmail(request.email());
            verify(passwordEncoder).encode(request.password());
            verify(userMapper).toResponse(savedUser);
        }

        @Test
        @DisplayName("Should throw exception when user already exists")
        void shouldThrowExceptionWhenUserAlreadyExists() {
            RegistrationRequest request = new RegistrationRequest(
                    "John Wick",
                    "john@example.com",
                    "password123"
            );

            when(userRepository.existsByEmail(request.email())).thenReturn(true);

            assertThrows(
                    UserAlreadyExists.class,
                    () -> authService.register(request)
            );

            verify(userRepository).existsByEmail(request.email());
            verifyNoInteractions(passwordEncoder, userMapper);
            verify(userRepository, never()).save(any(User.class));
        }

        @Test
        @DisplayName("Should propagate exception when saving user fails")
        void shouldPropagateExceptionWhenSavingUserFails() {
            RegistrationRequest request = new RegistrationRequest(
                    "John Wick",
                    "john@example.com",
                    "password123"
            );

            RuntimeException exception = new RuntimeException("Database error");

            when(userRepository.existsByEmail(request.email())).thenReturn(false);
            when(passwordEncoder.encode(request.password())).thenReturn("hashedPassword");
            when(userRepository.save(any(User.class))).thenThrow(exception);

            RuntimeException thrown = assertThrows(
                    RuntimeException.class,
                    () -> authService.register(request)
            );

            assertSame(exception, thrown);

            verify(userRepository).existsByEmail(request.email());
            verify(passwordEncoder).encode(request.password());
            verify(userRepository).save(any(User.class));
            verifyNoInteractions(userMapper);
        }
    }

    @Nested
    @DisplayName("Login Tests")
    class LoginTests {

        @Test
        @DisplayName("Should login successfully and return access and refresh tokens")
        void shouldLoginSuccessfully() {
            LoginRequest request = new LoginRequest(
                    "john@example.com",
                    "password123"
            );

            Authentication authentication = mock(Authentication.class);

            User user = mock(User.class);

            when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                    .thenReturn(authentication);

            when(authentication.getName()).thenReturn("john@example.com");

            when(userRepository.findByEmail("john@example.com"))
                    .thenReturn(Optional.of(user));

            when(refreshTokenService.createSession(user))
                    .thenReturn("refresh-token");

            when(jwtService.generateToken("john@example.com"))
                    .thenReturn("access-token");

            LoginResponse result = authService.login(request);

            assertEquals("access-token", result.accessToken());
            assertEquals("refresh-token", result.refreshToken());
            assertEquals("Bearer", result.tokenType());

            verify(authenticationManager).authenticate(
                    any(UsernamePasswordAuthenticationToken.class)
            );
            verify(userRepository).findByEmail("john@example.com");
            verify(refreshTokenService).createSession(user);
            verify(jwtService).generateToken("john@example.com");
        }

        @Test
        @DisplayName("Should throw exception when authenticated user is not found")
        void shouldThrowExceptionWhenUserNotFound() {
            LoginRequest request = new LoginRequest(
                    "john@example.com",
                    "password123"
            );

            Authentication authentication = mock(Authentication.class);

            when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                    .thenReturn(authentication);

            when(authentication.getName()).thenReturn("john@example.com");

            when(userRepository.findByEmail("john@example.com"))
                    .thenReturn(Optional.empty());

            assertThrows(
                    UserNotFoundException.class,
                    () -> authService.login(request)
            );

            verifyNoInteractions(refreshTokenService, jwtService);
        }

        @Test
        @DisplayName("Should propagate exception when authentication fails")
        void shouldPropagateExceptionWhenAuthenticationFails() {
            LoginRequest request = new LoginRequest(
                    "john@example.com",
                    "wrong-password"
            );

            RuntimeException exception = new RuntimeException("Authentication failed");

            when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                    .thenThrow(exception);

            RuntimeException thrown = assertThrows(
                    RuntimeException.class,
                    () -> authService.login(request)
            );

            assertSame(exception, thrown);

            verifyNoInteractions(userRepository, refreshTokenService, jwtService);
        }

        @Test
        @DisplayName("Should propagate exception when refresh session creation fails")
        void shouldPropagateExceptionWhenSessionCreationFails() {
            LoginRequest request = new LoginRequest(
                    "john@example.com",
                    "password123"
            );

            Authentication authentication = mock(Authentication.class);
            User user = mock(User.class);

            RuntimeException exception = new RuntimeException("Session creation failed");

            when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                    .thenReturn(authentication);

            when(authentication.getName()).thenReturn("john@example.com");

            when(userRepository.findByEmail("john@example.com"))
                    .thenReturn(Optional.of(user));

            when(refreshTokenService.createSession(user))
                    .thenThrow(exception);

            RuntimeException thrown = assertThrows(
                    RuntimeException.class,
                    () -> authService.login(request)
            );

            assertSame(exception, thrown);

            verifyNoInteractions(jwtService);
        }
    }

    @Nested
    @DisplayName("Refresh Tests")
    class RefreshTests {

        @Test
        @DisplayName("Should refresh tokens successfully")
        void shouldRefreshTokensSuccessfully() {
            RefreshRequest request = new RefreshRequest("old-refresh-token");

            RotatedRefreshToken rotatedToken =
                    new RotatedRefreshToken("new-refresh-token", "john@example.com");

            when(refreshTokenService.rotate("old-refresh-token"))
                    .thenReturn(rotatedToken);

            when(jwtService.generateToken("john@example.com"))
                    .thenReturn("new-access-token");

            RefreshResponse result = authService.refresh(request);

            assertEquals("new-access-token", result.accessToken());
            assertEquals("new-refresh-token", result.refreshToken());
            assertEquals("Bearer", result.tokenType());

            verify(refreshTokenService).rotate("old-refresh-token");
            verify(jwtService).generateToken("john@example.com");
        }

        @Test
        @DisplayName("Should propagate exception when refresh token rotation fails")
        void shouldPropagateExceptionWhenRotationFails() {
            RefreshRequest request = new RefreshRequest("invalid-refresh-token");

            RuntimeException exception =
                    new RuntimeException("Refresh token rotation failed");

            when(refreshTokenService.rotate("invalid-refresh-token"))
                    .thenThrow(exception);

            RuntimeException thrown = assertThrows(
                    RuntimeException.class,
                    () -> authService.refresh(request)
            );

            assertSame(exception, thrown);

            verifyNoInteractions(jwtService);
        }

        @Test
        @DisplayName("Should propagate exception when access token generation fails")
        void shouldPropagateExceptionWhenAccessTokenGenerationFails() {
            RefreshRequest request = new RefreshRequest("old-refresh-token");

            RotatedRefreshToken rotatedToken =
                    new RotatedRefreshToken("new-refresh-token", "john@example.com");

            RuntimeException exception =
                    new RuntimeException("JWT generation failed");

            when(refreshTokenService.rotate("old-refresh-token"))
                    .thenReturn(rotatedToken);

            when(jwtService.generateToken("john@example.com"))
                    .thenThrow(exception);

            RuntimeException thrown = assertThrows(
                    RuntimeException.class,
                    () -> authService.refresh(request)
            );

            assertSame(exception, thrown);

            verify(refreshTokenService).rotate("old-refresh-token");
            verify(jwtService).generateToken("john@example.com");
        }
    }

    @Nested
    @DisplayName("Logout Tests")
    class LogoutTests {

        private RefreshRequest request;

        @BeforeEach
        void setUp() {
            request = new RefreshRequest("refresh-token");
        }

        @Test
        @DisplayName("Should logout successfully")
        void shouldLogoutSuccessfully() {
            Authentication authentication = mock(Authentication.class);
            User user = mock(User.class);

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("john@example.com");

            when(userRepository.findByEmail("john@example.com"))
                    .thenReturn(Optional.of(user));

            when(user.getId()).thenReturn(1L);

            authService.logout(request, authentication);

            verify(userRepository).findByEmail("john@example.com");
            verify(refreshTokenService).revokeSession("refresh-token", 1L);
        }

        @Test
        @DisplayName("Should throw exception when authentication is null")
        void shouldThrowExceptionWhenAuthenticationIsNull() {
            assertThrows(
                    AccessDeniedException.class,
                    () -> authService.logout(request, null)
            );

            verifyNoInteractions(userRepository, refreshTokenService);
        }

        @Test
        @DisplayName("Should throw exception when authentication is not authenticated")
        void shouldThrowExceptionWhenAuthenticationIsNotAuthenticated() {
            Authentication authentication = mock(Authentication.class);

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> authService.logout(request, authentication)
            );

            verifyNoInteractions(userRepository, refreshTokenService);
        }

        @Test
        @DisplayName("Should throw exception when authentication is anonymous")
        void shouldThrowExceptionWhenAuthenticationIsAnonymous() {
            Authentication authentication = mock(AnonymousAuthenticationToken.class);

            when(authentication.isAuthenticated()).thenReturn(true);

            assertThrows(
                    AccessDeniedException.class,
                    () -> authService.logout(request, authentication)
            );

            verifyNoInteractions(userRepository, refreshTokenService);
        }

        @Test
        @DisplayName("Should throw exception when authenticated user is not found")
        void shouldThrowExceptionWhenUserNotFound() {
            Authentication authentication = mock(Authentication.class);

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("john@example.com");

            when(userRepository.findByEmail("john@example.com"))
                    .thenReturn(Optional.empty());

            assertThrows(
                    UserNotFoundException.class,
                    () -> authService.logout(request, authentication)
            );

            verifyNoInteractions(refreshTokenService);
        }
    }

    @Nested
    @DisplayName("Logout All Tests")
    class LogoutAllTests {

        @Test
        @DisplayName("Should logout from all sessions successfully")
        void shouldLogoutAllSuccessfully() {
            Authentication authentication = mock(Authentication.class);
            User user = mock(User.class);

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("john@example.com");

            when(userRepository.findByEmail("john@example.com"))
                    .thenReturn(Optional.of(user));

            when(user.getId()).thenReturn(1L);

            authService.logoutAll(authentication);

            verify(userRepository).findByEmail("john@example.com");
            verify(refreshTokenService).revokeAllSessions(1L);
        }

        @Test
        @DisplayName("Should throw exception when authentication is null")
        void shouldThrowExceptionWhenAuthenticationIsNull() {
            assertThrows(
                    AccessDeniedException.class,
                    () -> authService.logoutAll(null)
            );

            verifyNoInteractions(userRepository, refreshTokenService);
        }

        @Test
        @DisplayName("Should throw exception when authentication is not authenticated")
        void shouldThrowExceptionWhenAuthenticationIsNotAuthenticated() {
            Authentication authentication = mock(Authentication.class);

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> authService.logoutAll(authentication)
            );

            verifyNoInteractions(userRepository, refreshTokenService);
        }

        @Test
        @DisplayName("Should throw exception when authentication is anonymous")
        void shouldThrowExceptionWhenAuthenticationIsAnonymous() {
            Authentication authentication = mock(AnonymousAuthenticationToken.class);

            when(authentication.isAuthenticated()).thenReturn(true);

            assertThrows(
                    AccessDeniedException.class,
                    () -> authService.logoutAll(authentication)
            );

            verifyNoInteractions(userRepository, refreshTokenService);
        }

        @Test
        @DisplayName("Should throw exception when authenticated user is not found")
        void shouldThrowExceptionWhenUserNotFound() {
            Authentication authentication = mock(Authentication.class);

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("john@example.com");

            when(userRepository.findByEmail("john@example.com"))
                    .thenReturn(Optional.empty());

            IllegalStateException exception = assertThrows(
                    IllegalStateException.class,
                    () -> authService.logoutAll(authentication)
            );

            assertEquals("Authenticated user not found", exception.getMessage());

            verifyNoInteractions(refreshTokenService);
        }
    }
}