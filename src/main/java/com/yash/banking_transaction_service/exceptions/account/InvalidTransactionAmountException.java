package com.yash.banking_transaction_service.exceptions.account;

public class InvalidTransactionAmountException extends RuntimeException {
    public InvalidTransactionAmountException() {
        super("Transaction amount must be greater than zero");
    }
}
