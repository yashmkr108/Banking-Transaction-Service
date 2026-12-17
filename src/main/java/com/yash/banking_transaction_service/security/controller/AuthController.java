package com.yash.banking_transaction_service.security.controller;

import com.yash.banking_transaction_service.dto.UserResponse;
import com.yash.banking_transaction_service.security.dto.LoginRequest;
import com.yash.banking_transaction_service.security.dto.LoginResponse;
import com.yash.banking_transaction_service.security.dto.RegistrationRequest;
import com.yash.banking_transaction_service.security.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService){
        this.authService = authService;
    }

    @PostMapping("/register")
    public UserResponse register(@Valid @RequestBody RegistrationRequest request){
        return authService.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request){
        return authService.login(request);
    }
}
