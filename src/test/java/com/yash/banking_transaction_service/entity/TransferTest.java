package com.yash.banking_transaction_service.entity;

import com.yash.banking_transaction_service.enums.TransferStatus;
import com.yash.banking_transaction_service.exceptions.transfer.InvalidTransferStatusException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Instant;

public class TransferTest {
    private User sourceAccountUser;
    private User destinationAccountUser;
    private Account sourceAccount;
    private Account destinatinAccount;
    private Transfer transfer;

    @BeforeEach
    void setup() {
        sourceAccountUser = new User(
                "John Wick",
                "john@gmail.com",
                "hashed-password"
        );
        destinationAccountUser = new User(
                "John Kick",
                "johnk@gmail.com",
                "hashed-password"
        );
        sourceAccount = new Account(sourceAccountUser, "ACC-101");
        sourceAccount.deposit(new BigDecimal("1000"));
        destinatinAccount = new Account(destinationAccountUser, "ACC-102");
        transfer = new Transfer(
                "TR-101",
                sourceAccount,
                destinatinAccount,
                new BigDecimal("200")
        );
    }

    // Constructor
    @Test
    @DisplayName("Should create transfer with given values")
    void shouldCreateTransferWithGivenValues() {

        assertEquals(sourceAccount, transfer.getSourceAccount());
        assertEquals(destinatinAccount, transfer.getDestinationAccount());
        assertEquals("TR-101", transfer.getReference());
        assertEquals(TransferStatus.PENDING, transfer.getStatus());
        assertEquals(new BigDecimal("200"), transfer.getAmount());
        assertNotNull(transfer.getCreatedAt());
        assertNotNull(transfer.getUpdatedAt());
        assertEquals(transfer.getCreatedAt(),
                transfer.getUpdatedAt(),
                "Created at and updated at should initially match"
        );

    }

    // Complete
    @Test
    @DisplayName("Only pending transfer can be completed")
    void onlyPendingTransferCanBeCompleted(){
        Instant prevUpdatedAt = transfer.getUpdatedAt();

        transfer.complete();

        assertEquals(TransferStatus.COMPLETED,transfer.getStatus());
        assertTrue(transfer.getUpdatedAt().isAfter(prevUpdatedAt));    }

    @Test
    @DisplayName("Should throw error on changing status of transfer failed to completed")
    void shouldThrowErrorOnChangingStatusOfTransferFailedToCompleted(){
        transfer.fail();
        assertThrows(
                InvalidTransferStatusException.class,
                () -> transfer.complete()
        );
        assertEquals(TransferStatus.FAILED,transfer.getStatus());
    }

    @Test
    @DisplayName("Should throw error on changing status of transfer completed to completed")
    void shouldThrowErrorOnChangingStatusOfTransferCompletedToCompleted(){
        transfer.complete();
        assertThrows(
                InvalidTransferStatusException.class,
                () -> transfer.complete()
        );
        assertEquals(TransferStatus.COMPLETED,transfer.getStatus());
    }

    // Fail
    @Test
    @DisplayName("Only pending transfer can be failed")
    void onlyPendingTransferCanBeFailed(){
        Instant prevUpdatedAt = transfer.getUpdatedAt();

        transfer.fail();

        assertEquals(TransferStatus.FAILED,transfer.getStatus());
        assertTrue(transfer.getUpdatedAt().isAfter(prevUpdatedAt));
    }

    @Test
    @DisplayName("Should throw error on changing status of transfer completed to failed")
    void shouldThrowErrorOnChangingStatusOfTransferCompletedToFailed(){
        transfer.complete();
        assertThrows(
                InvalidTransferStatusException.class,
                () -> transfer.fail()
        );
        assertEquals(TransferStatus.COMPLETED,transfer.getStatus());
    }

    @Test
    @DisplayName("Should throw error on changing status of transfer failed to failed")
    void shouldThrowErrorOnChangingStatusOfTransferFailedToFailed(){
        transfer.fail();
        assertThrows(
                InvalidTransferStatusException.class,
                () -> transfer.fail()
        );
        assertEquals(TransferStatus.FAILED,transfer.getStatus());
    }
}
