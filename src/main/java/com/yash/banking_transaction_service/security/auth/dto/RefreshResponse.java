package com.yash.banking_transaction_service.security.auth.dto;

public record RefreshResponse(
        String accessToken,
        String refreshToken,
        String tokenType
) {
}
