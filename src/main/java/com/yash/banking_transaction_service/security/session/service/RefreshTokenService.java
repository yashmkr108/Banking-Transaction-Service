package com.yash.banking_transaction_service.security.session.service;

import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.security.session.Exception.RefreshTokenReuseException;
import com.yash.banking_transaction_service.security.session.entity.AuthSession;
import com.yash.banking_transaction_service.security.session.entity.RefreshToken;
import com.yash.banking_transaction_service.security.session.generator.RefreshTokenGenerator;
import com.yash.banking_transaction_service.security.session.internal.RotatedRefreshToken;
import com.yash.banking_transaction_service.security.session.repository.AuthSessionRepository;
import com.yash.banking_transaction_service.security.session.repository.RefreshTokenRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLOutput;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RefreshTokenService {
    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final AuthSessionRepository authSessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    public RefreshTokenService(
            RefreshTokenGenerator refreshTokenGenerator,
            RefreshTokenRepository refreshTokenRepository,
            AuthSessionRepository authSessionRepository
    ) {
        this.authSessionRepository = authSessionRepository;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional
    public String createSession(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(REFRESH_TOKEN_TTL);

        AuthSession authSession = new AuthSession(
                user,
                expiresAt
        );

        authSessionRepository.save(authSession);

        String rawToken = refreshTokenGenerator.generateToken();
        String tokenHash = refreshTokenGenerator.hashToken(rawToken);

        RefreshToken refreshToken = new RefreshToken(
                authSession,
                tokenHash,
                expiresAt
        );

        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    @Transactional
    public void revokeSession(String rawToken,Long userId) {
        String tokenHash = refreshTokenGenerator.hashToken(rawToken);

        RefreshToken initialToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));

        Long tokenUserId = initialToken.getSession().getUser().getId();

        if(!tokenUserId.equals(userId)){
            throw new AccessDeniedException("Refresh token does not belong to this user");
        }

        UUID sessionId = initialToken.getSession().getId();
        AuthSession session = authSessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found"));

        Instant now = Instant.now();

        if (session.getRevokedAt() == null) {
            session.setRevokedAt(now);
        }

        refreshTokenRepository.revokeActiveTokens(sessionId, now);
    }

    @Transactional
    public void revokeAllSessions(Long userId) {
        List<AuthSession> sessions = authSessionRepository.findAllByUserIdForUpdate(userId);
        Instant now = Instant.now();

        for (AuthSession session : sessions) {
            if (session.getRevokedAt() == null) {
                session.setRevokedAt(now);
            }

            refreshTokenRepository.revokeActiveTokens(session.getId(), now);
        }
    }

    @Transactional(noRollbackFor = RefreshTokenReuseException.class)
    public RotatedRefreshToken rotate(String rawToken) {

        String tokenHash = refreshTokenGenerator.hashToken(rawToken);
        RefreshToken initialToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid refresh token 1"
                ));

        UUID sessionId = initialToken.getSession().getId();

        // Lock
        AuthSession session = authSessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Session not found"
                ));

        RefreshToken refreshToken = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid refresh token 2"
                ));

        Instant now = Instant.now();

        if(refreshToken.getConsumedAt() != null){
            // old token reuse -> revoke entire session
            if(session.getRevokedAt() == null){
                session.setRevokedAt(now);
            }

            refreshTokenRepository.revokeActiveTokens(
                    session.getId(),
                    now
            );

            throw new RefreshTokenReuseException();
        }

        if (refreshToken.getRevokedAt() != null) {
            throw new IllegalArgumentException(
                    "Refresh token revoked"
            );
        }

        if (!refreshToken.getExpiredAt().isAfter(now)) {
            throw new IllegalArgumentException(
                    "Refresh token expired"
            );
        }

        if(!refreshToken.getSession().getId().equals(session.getId())){
            throw new IllegalStateException("Refresh token session mismatch");
        }

        if (session.getRevokedAt() != null) {
            throw new IllegalArgumentException(
                    "Session revoked"
            );
        }

        if (!session.getExpiredAt().isAfter(now)) {
            throw new IllegalArgumentException(
                    "Session expired"
            );
        }

        String email = session.getUser().getEmail();

        String newRawToken = refreshTokenGenerator.generateToken();
        String newTokenHash = refreshTokenGenerator.hashToken(newRawToken);

        Instant newExpiry = now.plus(REFRESH_TOKEN_TTL);

        RefreshToken newToken = new RefreshToken(
                session,
                newTokenHash,
                newExpiry
        );

        refreshTokenRepository.save(newToken);

        refreshToken.setConsumedAt(now);
        refreshToken.setReplacedBy(newToken);

        session.setLastUsedAt(now);
        session.setExpiredAt(newExpiry);

        return new RotatedRefreshToken(
                newRawToken,
                email
        );
    }
}
