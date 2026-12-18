package com.yash.banking_transaction_service.security.session.Exception;

public class RefreshTokenReuseException extends RuntimeException {

    public RefreshTokenReuseException() {
        super("Refresh token reuse detected. Session revoked.");
    }
}
