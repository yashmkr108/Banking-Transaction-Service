package com.yash.banking_transaction_service.repository;

import com.yash.banking_transaction_service.entity.Account;
import com.yash.banking_transaction_service.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByAccountNumber(String accountNumber);

    Optional<Account> findByAccountNumberAndUser(String accountNumber, User user);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT a FROM Account a
        WHERE a.accountNumber = :accountNumber
        AND a.user = :user
        """)
    Optional<Account> findByAccountNumberAndUserForUpdate(
            @Param("accountNumber") String accountNumber,
            @Param("user") User user
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT a FROM Account a
        WHERE a.accountNumber = :accountNumber
        AND a.user.email = :email
        """)
    Optional<Account> findByAccountNumberAndUserEmailForUpdate(
            String accountNumber,
            String email
    );

    @Query("""
        SELECT a FROM Account a
        WHERE a.accountNumber = :accountNumber
        AND a.user.email = :email
        """)
    Optional<Account> findByAccountNumberAndUserEmail(
            String accountNumber,
            String email
    );

    List<Account> findAllByUser(User user);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a FROM Account a WHERE a.accountNumber = :accountNumber
            """)
    Optional<Account> findByAccountNumberForUpdate(
            @Param("accountNumber") String accountNumber
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a FROM Account a WHERE a.id = :id
            """)
    Optional<Account> findByIdForUpdate(@Param("id") Long id);

}
