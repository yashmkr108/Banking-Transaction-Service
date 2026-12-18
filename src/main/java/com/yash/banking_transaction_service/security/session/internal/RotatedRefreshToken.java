package com.yash.banking_transaction_service.security.session.internal;

public record RotatedRefreshToken(
        String rawToken,
        String email
) {}