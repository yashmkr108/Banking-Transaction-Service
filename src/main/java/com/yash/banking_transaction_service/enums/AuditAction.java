package com.yash.banking_transaction_service.enums;

public enum AuditAction {

    ACCOUNT_CREATED,
    ACCOUNT_BLOCKED,
    ACCOUNT_CLOSED,
    ACCOUNT_ACTIVATED,

    TRANSFER_CREATED,
    TRANSFER_COMPLETED,
    TRANSFER_FAILED,

    DEPOSIT,
    WITHDRAWAL
}