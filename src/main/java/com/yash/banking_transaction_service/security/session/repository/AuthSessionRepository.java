package com.yash.banking_transaction_service.security.session.repository;

import com.yash.banking_transaction_service.security.session.entity.AuthSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthSessionRepository extends JpaRepository<AuthSession, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
            """
                        SELECT s
                        FROM AuthSession s
                        WHERE s.id = :sessionId
                    """)
    Optional<AuthSession> findByIdForUpdate(UUID sessionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
                SELECT s
                FROM AuthSession s
                WHERE s.user.id = :userId
            """)
    List<AuthSession> findAllByUserIdForUpdate(Long userId);
}
