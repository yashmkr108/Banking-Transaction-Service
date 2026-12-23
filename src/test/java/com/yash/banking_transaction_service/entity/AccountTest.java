package com.yash.banking_transaction_service.entity;

import com.yash.banking_transaction_service.enums.AccountStatus;
import com.yash.banking_transaction_service.exceptions.account.InsufficientAvailableBalanceException;
import com.yash.banking_transaction_service.exceptions.account.InsufficientReservedBalanceException;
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
    @DisplayName("Should throw exception for invalid withdraw amount")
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
    @DisplayName("Should throw exception when withdraw exceeds available balance")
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

    // Reserve
    @Test
    @DisplayName("Should reserve balance when the balance is sufficient")
    void shouldReserveBalanceWhenTheBalanceIsSufficient(){
        // Assert
        account.deposit(new BigDecimal("1000"));
        Instant prevUpdatedAt = account.getUpdatedAt();

        // Action
        account.reserve(new BigDecimal("200"));

        // Assert
        assertEquals(new BigDecimal("200"),account.getReservedBalance());
        assertTrue(prevUpdatedAt.isBefore(account.getUpdatedAt()));
        assertEquals(new BigDecimal("1000"), account.getBalance());
    }

    @Test
    @DisplayName("Should throw error when the balance is insufficient while reserving")
    void shouldThrowErrorWhenBalanceIsInsufficientWhileReserving(){
        account.deposit(new BigDecimal("1000"));
        account.reserve(new BigDecimal("700"));
        BigDecimal prevReserve = account.getReservedBalance();

        assertThrows(
                InsufficientAvailableBalanceException.class,
                () -> account.reserve(new BigDecimal("4000"))
        );

        assertEquals(prevReserve,account.getReservedBalance());
        assertEquals(new BigDecimal("1000"), account.getBalance());
    }

    @ParameterizedTest
    @DisplayName("Should throw error when reservation amount is invalid")
    @ValueSource(strings = {"0","-100"})
    @NullSource
    void shouldThrowErrorWhenReserveAmountIsInvalid(String amount){
        BigDecimal prevReserve = account.getReservedBalance();
        BigDecimal reserveAmount = amount == null ? null : new BigDecimal(amount);
        assertThrows(
                InvalidTransactionAmountException.class,
                () -> account.reserve(reserveAmount)
        );
        assertEquals(prevReserve,account.getReservedBalance());
        assertEquals(BigDecimal.ZERO, account.getBalance());
    }

    // Settle debit
    @Test
    @DisplayName("Should settle the full reserved amount")
    void shouldSettleDebitAndReleaseEntireReservation(){
        account.deposit(new BigDecimal("1000"));
        account.reserve(new BigDecimal("700"));
        Instant prevUpdatedAt = account.getUpdatedAt();

        account.settleDebit(new BigDecimal("700"));

        assertEquals(new BigDecimal("300"),account.getBalance());
        assertEquals(BigDecimal.ZERO,account.getReservedBalance());
        assertTrue(prevUpdatedAt.isBefore(account.getUpdatedAt()));
    }

    @Test
    @DisplayName("Should partly settle debit and retain remaining reservation")
    void shouldPartiallySettleDebitAndRetainRemainingReservation(){
        account.deposit(new BigDecimal("1000"));
        account.reserve(new BigDecimal("700"));
        Instant prevUpdatedAt = account.getUpdatedAt();

        account.settleDebit(new BigDecimal("400"));

        assertEquals(new BigDecimal("600"),account.getBalance());
        assertEquals(new BigDecimal("300"),account.getReservedBalance());
        assertTrue(prevUpdatedAt.isBefore(account.getUpdatedAt()));
    }

    @Test
    @DisplayName("Should throw error when the amount > reserve balance while settling debit")
    void shouldThrowErrorWhenTheAmountIsGreaterThanReserveBalanceWhileSettlingDebit(){
        account.deposit(new BigDecimal("1000"));
        account.reserve(new BigDecimal("700"));

        assertThrows(
                InsufficientReservedBalanceException.class,
                () ->  account.settleDebit(new BigDecimal("1000"))
        );

        assertEquals(new BigDecimal("1000"),account.getBalance());
        assertEquals(new BigDecimal("700"),account.getReservedBalance());
    }

    @ParameterizedTest
    @DisplayName("Should throw error when settle amount is invalid")
    @ValueSource(strings = {"0","-100"})
    @NullSource
    void shouldThrowErrorWhenSettleAmountIsInvalid(String amount){
        BigDecimal prevBalance = account.getBalance();
        BigDecimal prevReserveBalance = account.getReservedBalance();
        BigDecimal settleAmount = amount == null ? null : new BigDecimal(amount);

        assertThrows(
                InvalidTransactionAmountException.class,
                () -> account.settleDebit(settleAmount)
        );

        assertEquals(prevReserveBalance,account.getReservedBalance());
        assertEquals(prevBalance,account.getBalance());
    }

    // Settle credit
    @Test
    @DisplayName("Should increase balance when settle credit is successful")
    void shouldIncreaseBalanceWhenSettleCreditIsSuccessful() {
        // Arrange
        Instant previousUpdatedAt = account.getUpdatedAt();

        // Act
        account.settleCredit(new BigDecimal("1000"));

        // Assert
        assertEquals(new BigDecimal("1000"), account.getBalance());
        assertTrue(account.getUpdatedAt().isAfter(previousUpdatedAt));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-500", "0"})
    @NullSource // used to pass null
    @DisplayName("Should throw exception for invalid settle credit amounts")
    void shouldThrowExceptionForInvalidSettleCreditAmount(String amount) {

        BigDecimal creditAmount =
                amount == null ? null : new BigDecimal(amount);

        assertThrows(
                InvalidTransactionAmountException.class,
                () -> account.settleCredit(creditAmount)
        );

        assertEquals(BigDecimal.ZERO, account.getBalance());
    }

    // Release Reservation
    @Test
    @DisplayName("Should release reservation")
    void shouldReleaseReservation(){
        account.deposit(new BigDecimal("1000"));
        account.reserve(new BigDecimal("500"));
        Instant prevUpdatedAt = account.getUpdatedAt();

        account.releaseReservation(new BigDecimal("200"));

        assertEquals(new BigDecimal("300"), account.getReservedBalance());
        assertEquals(new BigDecimal("1000"), account.getBalance());
        assertTrue(prevUpdatedAt.isBefore(account.getUpdatedAt()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-500", "0"})
    @NullSource // used to pass null
    @DisplayName("Should throw exception for invalid settle credit amounts")
    void shouldThrowExceptionForInvalidReleaseReservationAmount(String amount) {

        account.deposit(new BigDecimal("1000"));
        account.reserve(new BigDecimal("500"));

        BigDecimal releaseReservationAmount =
                amount == null ? null : new BigDecimal(amount);

        assertThrows(
                InvalidTransactionAmountException.class,
                () -> account.releaseReservation(releaseReservationAmount)
        );

        assertEquals(new BigDecimal("1000"), account.getBalance());
        assertEquals(new BigDecimal("500"), account.getReservedBalance());
    }

    @Test
    @DisplayName("Should throw error when the amount > reserve balance while releasing reservation")
    void shouldThrowErrorWhenTheAmountIsGreaterThanReserveBalanceWhileReleasingReservation(){
        account.deposit(new BigDecimal("1000"));
        account.reserve(new BigDecimal("700"));

        assertThrows(
                InsufficientReservedBalanceException.class,
                () ->  account.releaseReservation(new BigDecimal("1000"))
        );

        assertEquals(new BigDecimal("1000"), account.getBalance());
        assertEquals(new BigDecimal("700"),account.getReservedBalance());
    }

    @Test
    @DisplayName("Should block account")
    void shouldBlockAccount(){
        account.block();
        assertEquals(AccountStatus.BLOCKED,account.getStatus());
    }

    @Test
    @DisplayName("Should close account")
    void shouldCloseAccount(){
        account.close();
        assertEquals(AccountStatus.CLOSED,account.getStatus());
    }

    @Test
    @DisplayName("Should activate account")
    void shouldActivateAccount(){
        account.block();

        account.activate();

        assertEquals(AccountStatus.ACTIVE,account.getStatus());
    }

}