package com.yash.banking_transaction_service.security.auth.controller;

import com.yash.banking_transaction_service.dto.UserResponse;
import com.yash.banking_transaction_service.exceptions.user.UserAlreadyExists;
import com.yash.banking_transaction_service.exceptions.user.UserNotFoundException;
import com.yash.banking_transaction_service.security.auth.dto.*;
import com.yash.banking_transaction_service.security.auth.service.AuthService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    // ==========================================
    // REGISTRATION TESTS
    // ==========================================

    @Nested
    @DisplayName("Registration Tests")
    class RegistrationTests {

        @Test
        @DisplayName("Should register successfully")
        void shouldRegisterSuccessfully() throws Exception {

            RegistrationRequest request = new RegistrationRequest(
                    "user@example.com",
                    "John Smith",
                    "Password@123"
            );

            UserResponse expectedResponse = new UserResponse(
                    1L,
                    "John Smith",
                    "user@example.com",
                    Instant.parse("2026-01-01T10:00:00Z")
            );

            when(authService.register(any(RegistrationRequest.class)))
                    .thenReturn(expectedResponse);

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "name": "John Smith",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.name").value("John Smith"))
                    .andExpect(jsonPath("$.email").value("user@example.com"))
                    .andExpect(jsonPath("$.createdAt")
                            .value("2026-01-01T10:00:00Z"));

            verify(authService).register(any(RegistrationRequest.class));
        }

        @Test
        @DisplayName("Should reject invalid email")
        void shouldRejectInvalidEmail() throws Exception {

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "invalid-email",
                                        "name": "John Smith",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should reject blank name")
        void shouldRejectBlankName() throws Exception {

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "name": "",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should reject name containing invalid characters")
        void shouldRejectInvalidName() throws Exception {

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "name": "John123",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should reject blank password")
        void shouldRejectBlankPassword() throws Exception {

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "name": "John Smith",
                                        "password": ""
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should reject weak password")
        void shouldRejectWeakPassword() throws Exception {

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "name": "John Smith",
                                        "password": "weakpassword"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should return conflict when user already exists")
        void shouldReturnConflictWhenUserAlreadyExists() throws Exception {

            when(authService.register(any(RegistrationRequest.class)))
                    .thenThrow(new UserAlreadyExists());

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "name": "John Smith",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isConflict());

            verify(authService).register(any(RegistrationRequest.class));
        }
    }

    // ==========================================
    // LOGIN TESTS
    // ==========================================

    @Nested
    @DisplayName("Login Tests")
    class LoginTests {

        @Test
        @DisplayName("Should login successfully")
        void shouldLoginSuccessfully() throws Exception {

            LoginResponse expectedResponse = new LoginResponse(
                    "access-token",
                    "refresh-token",
                    "Bearer"
            );

            when(authService.login(any(LoginRequest.class)))
                    .thenReturn(expectedResponse);

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").value("access-token"))
                    .andExpect(jsonPath("$.refreshToken").value("refresh-token"))
                    .andExpect(jsonPath("$.tokenType").value("Bearer"));

            verify(authService).login(any(LoginRequest.class));
        }

        @Test
        @DisplayName("Should reject invalid email")
        void shouldRejectInvalidEmail() throws Exception {

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "invalid-email",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should reject blank email")
        void shouldRejectBlankEmail() throws Exception {

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should reject blank password")
        void shouldRejectBlankPassword() throws Exception {

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "password": ""
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should return conflict when user does not exist")
        void shouldReturnConflictWhenUserDoesNotExist() throws Exception {

            when(authService.login(any(LoginRequest.class)))
                    .thenThrow(new UserNotFoundException());

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "user@example.com",
                                        "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isConflict());

            verify(authService).login(any(LoginRequest.class));
        }
    }

    // ==========================================
    // REFRESH TOKEN TESTS
    // ==========================================

    @Nested
    @DisplayName("Refresh Token Tests")
    class RefreshTests {

        @Test
        @DisplayName("Should refresh token successfully")
        void shouldRefreshTokenSuccessfully() throws Exception {

            RefreshResponse expectedResponse = new RefreshResponse(
                    "new-access-token",
                    "new-refresh-token",
                    "Bearer"
            );

            when(authService.refresh(any(RefreshRequest.class)))
                    .thenReturn(expectedResponse);

            mockMvc.perform(post("/api/auth/refresh")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "refreshToken": "old-refresh-token"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").value("new-access-token"))
                    .andExpect(jsonPath("$.refreshToken").value("new-refresh-token"))
                    .andExpect(jsonPath("$.tokenType").value("Bearer"));

            verify(authService).refresh(any(RefreshRequest.class));
        }

        @Test
        @DisplayName("Should reject blank refresh token")
        void shouldRejectBlankRefreshToken() throws Exception {

            mockMvc.perform(post("/api/auth/refresh")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "refreshToken": ""
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should reject missing refresh token")
        void shouldRejectMissingRefreshToken() throws Exception {

            mockMvc.perform(post("/api/auth/refresh")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {}
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }
    }

    // ==========================================
    // LOGOUT TESTS
    // ==========================================

    @Nested
    @DisplayName("Logout Tests")
    class LogoutTests {

        @Test
        @DisplayName("Should logout successfully")
        void shouldLogoutSuccessfully() throws Exception {

            Authentication authentication = mock(Authentication.class);

            mockMvc.perform(post("/api/auth/logout")
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "refreshToken": "refresh-token"
                                    }
                                    """))
                    .andExpect(status().isOk());

            verify(authService).logout(
                    any(RefreshRequest.class),
                    eq(authentication)
            );
        }

        @Test
        @DisplayName("Should reject blank refresh token")
        void shouldRejectBlankRefreshToken() throws Exception {

            Authentication authentication = mock(Authentication.class);

            mockMvc.perform(post("/api/auth/logout")
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "refreshToken": ""
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should reject missing refresh token")
        void shouldRejectMissingRefreshToken() throws Exception {

            Authentication authentication = mock(Authentication.class);

            mockMvc.perform(post("/api/auth/logout")
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {}
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        }

        @Test
        @DisplayName("Should return conflict when user does not exist")
        void shouldReturnConflictWhenUserDoesNotExist() throws Exception {

            Authentication authentication = mock(Authentication.class);

            doThrow(new UserNotFoundException())
                    .when(authService)
                    .logout(any(RefreshRequest.class), eq(authentication));

            mockMvc.perform(post("/api/auth/logout")
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "refreshToken": "refresh-token"
                                    }
                                    """))
                    .andExpect(status().isConflict());

            verify(authService).logout(
                    any(RefreshRequest.class),
                    eq(authentication)
            );
        }
    }

    // ==========================================
    // LOGOUT ALL TESTS
    // ==========================================

    @Nested
    @DisplayName("Logout All Tests")
    class LogoutAllTests {

        @Test
        @DisplayName("Should logout all sessions successfully")
        void shouldLogoutAllSuccessfully() throws Exception {

            Authentication authentication = mock(Authentication.class);

            mockMvc.perform(post("/api/auth/logout-all")
                            .principal(authentication))
                    .andExpect(status().isOk());

            verify(authService).logoutAll(authentication);
        }
    }
}