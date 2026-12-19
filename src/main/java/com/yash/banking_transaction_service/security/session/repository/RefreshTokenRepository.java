package com.yash.banking_transaction_service.security.session.repository;

import com.yash.banking_transaction_service.security.session.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
            UPDATE RefreshToken rt
            SET rt.revokedAt = :revokedAt
            WHERE rt.session.id = :sessionId
            AND rt.consumedAt IS NULL
            AND rt.revokedAt IS NULL
            """)
    void revokeActiveTokens(
            UUID sessionId,
            Instant revokedAt
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT  rt
            FROM RefreshToken rt
            JOIN FETCH rt.session s
            JOIN FETCH s.user u
            WHERE rt.tokenHash = :tokenHash
            """)
    Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

}
