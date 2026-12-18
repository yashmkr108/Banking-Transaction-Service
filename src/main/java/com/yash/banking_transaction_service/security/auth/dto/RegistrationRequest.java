package com.yash.banking_transaction_service.security.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RegistrationRequest(
        @Email
        String email,

        @NotBlank
        @Pattern(regexp = "^[a-zA-Z ]{2,50}$",
                message = "Name must contain only letters and spaces")
        String name,

        @NotBlank
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@#$%^&+=!]).{8,72}$",
                message = "Password must contain uppercase, lowercase, digit and special character"
        )
        String password
) {
}
