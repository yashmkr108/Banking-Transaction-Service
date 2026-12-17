package com.yash.banking_transaction_service.security.dto;

public record LoginResponse(
        String accessToken,
        String tokenType
) {
}
