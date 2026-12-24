package com.yash.banking_transaction_service.entity;

import com.yash.banking_transaction_service.enums.LedgerEntryType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class LedgerTest {

    @Test
    void shouldCreateLedgerEntry() {
        Transfer transfer = new Transfer(
                "TR-101",
                null,
                null,
                new BigDecimal("500.00")
        );

        Account account = new Account();

        Ledger ledger = new Ledger(
                transfer,
                account,
                LedgerEntryType.DEBIT,
                new BigDecimal("500.00")
        );

        assertSame(transfer, ledger.getTransfer());
        assertSame(account, ledger.getAccount());
        assertEquals(LedgerEntryType.DEBIT, ledger.getType());
        assertEquals(
                new BigDecimal("500.00"),
                ledger.getAmount()
        );
        assertNotNull(ledger.getCreatedAt());
    }
}