package com.yash.banking_transaction_service.entity;

import com.yash.banking_transaction_service.enums.AccountStatus;
import com.yash.banking_transaction_service.exceptions.account.InsufficientAvailableBalanceException;
import com.yash.banking_transaction_service.exceptions.account.InvalidTransactionAmountException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

public class AccountTest {

    private Account account;
    private User user;

    @BeforeEach
    void setup() {
        // Arrange
        user = new User(
                "John Wick",
                "john@gmail.com",
                "hashedPassword"
        );

        account = new Account(user, "ACC123");
    }

    // Constructor
    @Test
    @DisplayName("Account should be created with default values")
    void shouldInitializeAccountWithDefaultValues() {
        assertSame(user, account.getUser());
        assertEquals("ACC123", account.getAccountNumber());

        assertEquals(BigDecimal.ZERO, account.getBalance());
        assertEquals(BigDecimal.ZERO, account.getReservedBalance());

        assertEquals(AccountStatus.ACTIVE, account.getStatus());

        assertNotNull(account.getCreatedAt());
        assertNotNull(account.getUpdatedAt());
        assertEquals(account.getCreatedAt(),
                account.getUpdatedAt(),
                "Creation and update timestamps should initially match"
        );
    }

    // Deposit
    @Test
    @DisplayName("Should increase balance when deposit is successful")
    void shouldIncreaseBalanceWhenDepositIsSuccessful() {
        // Arrange
        Instant previousUpdatedAt = account.getUpdatedAt();

        // Act
        account.deposit(new BigDecimal("1000"));

        // Assert
        assertEquals(new BigDecimal("1000"), account.getBalance());
        assertTrue(account.getUpdatedAt().isAfter(previousUpdatedAt));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-500", "0"})
    @NullSource // used to pass null
    @DisplayName("Should throw exception for invalid deposit amounts")
    void shouldThrowExceptionForInvalidDepositAmount(String amount) {

        BigDecimal depositAmount =
                amount == null ? null : new BigDecimal(amount);

        assertThrows(
                InvalidTransactionAmountException.class,
                () -> account.deposit(depositAmount)
        );

        assertEquals(BigDecimal.ZERO, account.getBalance());
    }

    // Withdraw
    @Test
    @DisplayName("Should decrease balance when withdraw is successful")
    void shouldDecreaseBalanceWhenWithdrawIsSuccessful() {
        // Arrange
        account.deposit(new BigDecimal("1000"));
        Instant prevUpdatedAt = account.getUpdatedAt();

        BigDecimal amount = new BigDecimal("200");

        // Act
        account.withdraw(amount);

        //Assert
        assertEquals(new BigDecimal("800"), account.getBalance());
        assertTrue(prevUpdatedAt.isBefore(account.getUpdatedAt()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-100", "0"})
    @NullSource
    void shouldThrowExceptionForInvalidWithdrawAmount(String amount) {
        // Arrange
        BigDecimal prevBalance = account.getBalance();
        BigDecimal withdrawAmount =
                amount == null ? null : new BigDecimal(amount);

        // Act & Assert
        assertThrows(
                InvalidTransactionAmountException.class,
                () -> account.withdraw(withdrawAmount)
        );

        assertEquals(
                prevBalance,
                account.getBalance(),
                "Balance should remain unchanged after failed withdrawal"
        );
    }

    @Test
    void shouldThrowExceptionWhenWithdrawalExceedsAvailableBalance() {
        account.deposit(new BigDecimal("1000"));
        account.reserve(new BigDecimal("500"));
        BigDecimal prevBalance = account.getBalance();

        assertThrows(
                InsufficientAvailableBalanceException.class,
                () -> account.withdraw(new BigDecimal("600"))
        );

        assertEquals(
                prevBalance,
                account.getBalance(),
                "Balance should remain unchanged after failed withdrawal"
        );
    }




}