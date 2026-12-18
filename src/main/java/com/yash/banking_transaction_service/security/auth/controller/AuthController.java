package com.yash.banking_transaction_service.security.auth.controller;

import com.yash.banking_transaction_service.dto.UserResponse;
import com.yash.banking_transaction_service.security.auth.dto.*;
import com.yash.banking_transaction_service.security.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public UserResponse register(@Valid @RequestBody RegistrationRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public RefreshResponse refreshResponse(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    public void logout(@Valid @RequestBody RefreshRequest request, Authentication authentication) {
        authService.logout(request,authentication);
    }

    @PostMapping("/logout-all")
    public void logoutAll(Authentication authentication) {
        authService.logoutAll(authentication);
    }

}
