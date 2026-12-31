package com.yash.banking_transaction_service.security.session.service;

import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.security.session.Exception.RefreshTokenReuseException;
import com.yash.banking_transaction_service.security.session.entity.AuthSession;
import com.yash.banking_transaction_service.security.session.entity.RefreshToken;
import com.yash.banking_transaction_service.security.session.generator.RefreshTokenGenerator;
import com.yash.banking_transaction_service.security.session.internal.RotatedRefreshToken;
import com.yash.banking_transaction_service.security.session.repository.AuthSessionRepository;
import com.yash.banking_transaction_service.security.session.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
public class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenGenerator refreshTokenGenerator;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private AuthSessionRepository authSessionRepository;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);

    @Test
    @DisplayName("Should create session")
    void shouldCreateSession() {
        User user = new User(
                "John Wick",
                "john@gmail.com",
                "password-hash"
        );
        String refreshToken = "refresh-token";
        String tokenHash = "token-hash";

        ArgumentCaptor<AuthSession> sessionArgumentCaptor = ArgumentCaptor.forClass(AuthSession.class);
        ArgumentCaptor<RefreshToken> refreshTokenArgumentCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        when(refreshTokenGenerator.generateToken())
                .thenReturn(refreshToken);
        when(refreshTokenGenerator.hashToken(refreshToken))
                .thenReturn(tokenHash);
        Instant now = Instant.now();


        String actualRefreshToken = refreshTokenService.createSession(user);

        assertEquals(refreshToken, actualRefreshToken);
        verify(authSessionRepository).save(sessionArgumentCaptor.capture());
        AuthSession authSession = sessionArgumentCaptor.getValue();
        assertEquals(user, authSession.getUser());
        assertNotNull(authSession.getExpiredAt());
        assertTrue(
                authSession.getExpiredAt().isAfter(now.plus(REFRESH_TOKEN_TTL).minusSeconds(5))
        );

        assertTrue(
                authSession.getExpiredAt().isBefore(now.plus(REFRESH_TOKEN_TTL).plusSeconds(5))
        );


        verify(refreshTokenGenerator).generateToken();
        verify(refreshTokenGenerator).hashToken(refreshToken);

        verify(refreshTokenRepository).save(refreshTokenArgumentCaptor.capture());
        RefreshToken savedRefreshToken = refreshTokenArgumentCaptor.getValue();
        assertSame(authSession, savedRefreshToken.getSession());
        assertEquals(tokenHash, savedRefreshToken.getTokenHash());
        assertNotNull(savedRefreshToken.getExpiredAt());
        assertEquals(authSession.getExpiredAt(), savedRefreshToken.getExpiredAt());

        InOrder inOrder = inOrder(
                authSessionRepository,
                refreshTokenRepository
        );

        inOrder.verify(authSessionRepository).save(any(AuthSession.class));
        inOrder.verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Nested
    @DisplayName("Revoke Session Tests")
    class RevokeSessionTests {

        private final String rawToken = "refresh-token";
        private final String tokenHash = "token-hash";
        private final Long userId = 1L;
        private final UUID sessionId = UUID.randomUUID();

        private User user;
        private AuthSession initialSession;
        private AuthSession session;
        private RefreshToken refreshToken;

        @BeforeEach
        void setUp() {
            user = mock(User.class);
            initialSession = mock(AuthSession.class);
            session = mock(AuthSession.class);
            refreshToken = mock(RefreshToken.class);
        }

        @Test
        @DisplayName("Should revoke session and active refresh tokens")
        void shouldRevokeSession() {
            when(refreshTokenGenerator.hashToken(rawToken)).thenReturn(tokenHash);
            when(refreshTokenRepository.findByTokenHash(tokenHash))
                    .thenReturn(Optional.of(refreshToken));
            when(refreshToken.getSession()).thenReturn(initialSession);
            when(initialSession.getUser()).thenReturn(user);
            when(user.getId()).thenReturn(userId);
            when(initialSession.getId()).thenReturn(sessionId);
            when(authSessionRepository.findByIdForUpdate(sessionId))
                    .thenReturn(Optional.of(session));
            when(session.getRevokedAt()).thenReturn(null);

            refreshTokenService.revokeSession(rawToken, userId);

            verify(session).setRevokedAt(any(Instant.class));
            verify(refreshTokenRepository).revokeActiveTokens(
                    eq(sessionId), any(Instant.class)
            );
        }

        @Test
        @DisplayName("Should throw exception when refresh token is invalid")
        void shouldThrowExceptionWhenRefreshTokenNotFound() {
            when(refreshTokenGenerator.hashToken(rawToken)).thenReturn(tokenHash);
            when(refreshTokenRepository.findByTokenHash(tokenHash))
                    .thenReturn(Optional.empty());

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.revokeSession(rawToken, userId)
            );

            verifyNoInteractions(authSessionRepository);
            verify(refreshTokenRepository, never())
                    .revokeActiveTokens(any(), any());
        }

        @Test
        @DisplayName("Should deny revocation when token belongs to another user")
        void shouldDenyRevocationForDifferentUser() {
            when(refreshTokenGenerator.hashToken(rawToken)).thenReturn(tokenHash);
            when(refreshTokenRepository.findByTokenHash(tokenHash))
                    .thenReturn(Optional.of(refreshToken));
            when(refreshToken.getSession()).thenReturn(initialSession);
            when(initialSession.getUser()).thenReturn(user);
            when(user.getId()).thenReturn(2L);

            assertThrows(
                    AccessDeniedException.class,
                    () -> refreshTokenService.revokeSession(rawToken, userId)
            );

            verifyNoInteractions(authSessionRepository);
            verify(refreshTokenRepository, never())
                    .revokeActiveTokens(any(), any());
        }

        @Test
        @DisplayName("Should throw exception when session is not found")
        void shouldThrowExceptionWhenSessionNotFound() {
            when(refreshTokenGenerator.hashToken(rawToken)).thenReturn(tokenHash);
            when(refreshTokenRepository.findByTokenHash(tokenHash))
                    .thenReturn(Optional.of(refreshToken));
            when(refreshToken.getSession()).thenReturn(initialSession);
            when(initialSession.getUser()).thenReturn(user);
            when(user.getId()).thenReturn(userId);
            when(initialSession.getId()).thenReturn(sessionId);
            when(authSessionRepository.findByIdForUpdate(sessionId))
                    .thenReturn(Optional.empty());

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.revokeSession(rawToken, userId)
            );

            verify(refreshTokenRepository, never())
                    .revokeActiveTokens(any(), any());
        }

        @Test
        @DisplayName("Should preserve existing revocation timestamp")
        void shouldNotOverwriteExistingRevocationTimestamp() {
            when(refreshTokenGenerator.hashToken(rawToken)).thenReturn(tokenHash);
            when(refreshTokenRepository.findByTokenHash(tokenHash))
                    .thenReturn(Optional.of(refreshToken));
            when(refreshToken.getSession()).thenReturn(initialSession);
            when(initialSession.getUser()).thenReturn(user);
            when(user.getId()).thenReturn(userId);
            when(initialSession.getId()).thenReturn(sessionId);
            when(authSessionRepository.findByIdForUpdate(sessionId))
                    .thenReturn(Optional.of(session));

            Instant existingRevokedAt = Instant.now().minusSeconds(60);
            when(session.getRevokedAt()).thenReturn(existingRevokedAt);

            refreshTokenService.revokeSession(rawToken, userId);

            verify(session, never()).setRevokedAt(any());
            verify(refreshTokenRepository).revokeActiveTokens(
                    eq(sessionId), any(Instant.class)
            );
        }
    }

    @Nested
    @DisplayName("Revoke All Sessions Tests")
    class RevokeAllSessionsTests {

        private final Long userId = 1L;

        @Test
        @DisplayName("Should revoke all active sessions and their refresh tokens")
        void shouldRevokeAllSessions() {
            UUID sessionId1 = UUID.randomUUID();
            UUID sessionId2 = UUID.randomUUID();

            AuthSession session1 = mock(AuthSession.class);
            AuthSession session2 = mock(AuthSession.class);

            when(session1.getId()).thenReturn(sessionId1);
            when(session2.getId()).thenReturn(sessionId2);

            when(session1.getRevokedAt()).thenReturn(null);
            when(session2.getRevokedAt()).thenReturn(null);

            when(authSessionRepository.findAllByUserIdForUpdate(userId))
                    .thenReturn(List.of(session1, session2));

            refreshTokenService.revokeAllSessions(userId);

            verify(session1).setRevokedAt(any(Instant.class));
            verify(session2).setRevokedAt(any(Instant.class));

            verify(refreshTokenRepository).revokeActiveTokens(
                    eq(sessionId1), any(Instant.class)
            );

            verify(refreshTokenRepository).revokeActiveTokens(
                    eq(sessionId2), any(Instant.class)
            );

            verify(authSessionRepository).findAllByUserIdForUpdate(userId);
        }


        @Test
        @DisplayName("Should do nothing when user has no sessions")
        void shouldDoNothingWhenNoSessionsExist() {
            when(authSessionRepository.findAllByUserIdForUpdate(userId))
                    .thenReturn(List.of());

            refreshTokenService.revokeAllSessions(userId);

            verify(authSessionRepository).findAllByUserIdForUpdate(userId);

            verifyNoInteractions(refreshTokenRepository);
        }
    }


    @Nested
    @DisplayName("Rotate Refresh Token Tests")
    class RotateTests {

        private final String rawToken = "old-refresh-token";
        private final String tokenHash = "old-token-hash";
        private final String newRawToken = "new-refresh-token";
        private final String newTokenHash = "new-token-hash";

        private final UUID sessionId = UUID.randomUUID();

        private User user;
        private AuthSession session;
        private AuthSession initialSession;
        private RefreshToken initialToken;
        private RefreshToken refreshToken;

        @BeforeEach
        void setUp() {
            user = mock(User.class);
            session = mock(AuthSession.class);
            initialSession = mock(AuthSession.class);
            initialToken = mock(RefreshToken.class);
            refreshToken = mock(RefreshToken.class);
        }

        private void stubInitialTokenLookup() {
            when(refreshTokenGenerator.hashToken(rawToken))
                    .thenReturn(tokenHash);

            when(refreshTokenRepository.findByTokenHash(tokenHash))
                    .thenReturn(Optional.of(initialToken));

            when(initialToken.getSession()).thenReturn(initialSession);
            when(initialSession.getId()).thenReturn(sessionId);
        }

        private void stubLockedSession() {
            when(authSessionRepository.findByIdForUpdate(sessionId))
                    .thenReturn(Optional.of(session));
        }

        private void stubLockedRefreshToken() {
            when(refreshTokenRepository.findByTokenHashForUpdate(tokenHash))
                    .thenReturn(Optional.of(refreshToken));
        }

        private void stubValidRotation() {
            stubInitialTokenLookup();
            stubLockedSession();
            stubLockedRefreshToken();

            when(refreshToken.getConsumedAt()).thenReturn(null);
            when(refreshToken.getRevokedAt()).thenReturn(null);
            when(refreshToken.getExpiredAt())
                    .thenReturn(Instant.now().plus(Duration.ofDays(8)));
            when(refreshToken.getSession()).thenReturn(session);

            when(session.getId()).thenReturn(sessionId);
            when(session.getRevokedAt()).thenReturn(null);
            when(session.getExpiredAt())
                    .thenReturn(Instant.now().plus(Duration.ofDays(8)));

            when(session.getUser()).thenReturn(user);
            when(user.getEmail()).thenReturn("john@gmail.com");

            when(refreshTokenGenerator.generateToken())
                    .thenReturn(newRawToken);

            when(refreshTokenGenerator.hashToken(newRawToken))
                    .thenReturn(newTokenHash);
        }

        @Test
        @DisplayName("Should successfully rotate refresh token")
        void shouldRotateRefreshToken() {
            stubValidRotation();

            ArgumentCaptor<RefreshToken> tokenCaptor =
                    ArgumentCaptor.forClass(RefreshToken.class);

            RotatedRefreshToken result = refreshTokenService.rotate(rawToken);

            assertEquals(newRawToken, result.rawToken());
            assertEquals("john@gmail.com", result.email());

            verify(refreshTokenGenerator).generateToken();
            verify(refreshTokenGenerator).hashToken(newRawToken);

            verify(refreshTokenRepository).save(tokenCaptor.capture());

            RefreshToken savedToken = tokenCaptor.getValue();

            assertSame(session, savedToken.getSession());
            assertEquals(newTokenHash, savedToken.getTokenHash());
            assertNotNull(savedToken.getExpiredAt());

            verify(refreshToken).setConsumedAt(any(Instant.class));
            verify(refreshToken).setReplacedBy(savedToken);

            verify(session).setLastUsedAt(any(Instant.class));
            verify(session).setExpiredAt(any(Instant.class));
        }

        @Test
        @DisplayName("Should throw exception when initial refresh token is invalid")
        void shouldThrowExceptionWhenInitialTokenNotFound() {
            when(refreshTokenGenerator.hashToken(rawToken))
                    .thenReturn(tokenHash);

            when(refreshTokenRepository.findByTokenHash(tokenHash))
                    .thenReturn(Optional.empty());

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verifyNoInteractions(authSessionRepository);
            verify(refreshTokenRepository, never())
                    .findByTokenHashForUpdate(anyString());
        }

        @Test
        @DisplayName("Should throw exception when session is not found")
        void shouldThrowExceptionWhenSessionNotFound() {
            stubInitialTokenLookup();

            when(authSessionRepository.findByIdForUpdate(sessionId))
                    .thenReturn(Optional.empty());

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(refreshTokenRepository, never())
                    .findByTokenHashForUpdate(anyString());
        }

        @Test
        @DisplayName("Should throw exception when locked refresh token is not found")
        void shouldThrowExceptionWhenLockedTokenNotFound() {
            stubInitialTokenLookup();
            stubLockedSession();

            when(refreshTokenRepository.findByTokenHashForUpdate(tokenHash))
                    .thenReturn(Optional.empty());

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should revoke session when consumed refresh token is reused")
        void shouldRevokeSessionWhenTokenIsReused() {
            stubInitialTokenLookup();
            stubLockedSession();
            stubLockedRefreshToken();

            when(refreshToken.getConsumedAt())
                    .thenReturn(Instant.now().minusSeconds(60));

            when(session.getRevokedAt()).thenReturn(null);
            when(session.getId()).thenReturn(sessionId);

            assertThrows(
                    RefreshTokenReuseException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(session).setRevokedAt(any(Instant.class));

            verify(refreshTokenRepository).revokeActiveTokens(
                    eq(sessionId),
                    any(Instant.class)
            );

            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should not overwrite session revocation timestamp during token reuse")
        void shouldPreserveRevocationTimestampWhenTokenIsReused() {
            stubInitialTokenLookup();
            stubLockedSession();
            stubLockedRefreshToken();

            when(refreshToken.getConsumedAt())
                    .thenReturn(Instant.now().minusSeconds(60));

            when(session.getRevokedAt())
                    .thenReturn(Instant.now().minusSeconds(120));

            when(session.getId()).thenReturn(sessionId);

            assertThrows(
                    RefreshTokenReuseException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(session, never()).setRevokedAt(any());

            verify(refreshTokenRepository).revokeActiveTokens(
                    eq(sessionId),
                    any(Instant.class)
            );
        }

        @Test
        @DisplayName("Should throw exception when refresh token is revoked")
        void shouldThrowExceptionWhenRefreshTokenIsRevoked() {
            stubInitialTokenLookup();
            stubLockedSession();
            stubLockedRefreshToken();

            when(refreshToken.getConsumedAt()).thenReturn(null);
            when(refreshToken.getRevokedAt()).thenReturn(Instant.now());

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw exception when refresh token is expired")
        void shouldThrowExceptionWhenRefreshTokenIsExpired() {
            stubInitialTokenLookup();
            stubLockedSession();
            stubLockedRefreshToken();

            when(refreshToken.getConsumedAt()).thenReturn(null);
            when(refreshToken.getRevokedAt()).thenReturn(null);
            when(refreshToken.getExpiredAt())
                    .thenReturn(Instant.now().minusSeconds(60));

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw exception when refresh token session does not match")
        void shouldThrowExceptionWhenSessionMismatch() {
            stubInitialTokenLookup();
            stubLockedSession();
            stubLockedRefreshToken();

            AuthSession differentSession = mock(AuthSession.class);

            when(refreshToken.getConsumedAt()).thenReturn(null);
            when(refreshToken.getRevokedAt()).thenReturn(null);
            when(refreshToken.getExpiredAt())
                    .thenReturn(Instant.now().plus(Duration.ofDays(8)));

            when(refreshToken.getSession()).thenReturn(differentSession);
            when(differentSession.getId()).thenReturn(UUID.randomUUID());

            when(session.getId()).thenReturn(sessionId);

            assertThrows(
                    IllegalStateException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw exception when session is revoked")
        void shouldThrowExceptionWhenSessionIsRevoked() {
            stubInitialLookupAndValidToken();

            when(session.getRevokedAt()).thenReturn(Instant.now());

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw exception when session is expired")
        void shouldThrowExceptionWhenSessionIsExpired() {
            stubInitialLookupAndValidToken();

            when(session.getRevokedAt()).thenReturn(null);
            when(session.getExpiredAt())
                    .thenReturn(Instant.now().minusSeconds(60));

            assertThrows(
                    IllegalArgumentException.class,
                    () -> refreshTokenService.rotate(rawToken)
            );

            verify(refreshTokenRepository, never()).save(any());
        }

        private void stubInitialLookupAndValidToken() {
            stubInitialTokenLookup();
            stubLockedSession();
            stubLockedRefreshToken();

            when(refreshToken.getConsumedAt()).thenReturn(null);
            when(refreshToken.getRevokedAt()).thenReturn(null);
            when(refreshToken.getExpiredAt())
                    .thenReturn(Instant.now().plus(Duration.ofDays(8)));
            when(refreshToken.getSession()).thenReturn(session);

            when(session.getId()).thenReturn(sessionId);
        }
    }
}
