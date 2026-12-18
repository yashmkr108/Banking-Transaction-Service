package com.yash.banking_transaction_service.security.auth.service;

import com.yash.banking_transaction_service.dto.UserResponse;
import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.exceptions.user.UserAlreadyExists;
import com.yash.banking_transaction_service.exceptions.user.UserNotFoundException;
import com.yash.banking_transaction_service.mapper.UserMapper;
import com.yash.banking_transaction_service.repository.UserRepository;
import com.yash.banking_transaction_service.security.auth.dto.*;
import com.yash.banking_transaction_service.security.jwt.JwtService;
import com.yash.banking_transaction_service.security.session.entity.RefreshToken;
import com.yash.banking_transaction_service.security.session.internal.RotatedRefreshToken;
import com.yash.banking_transaction_service.security.session.service.RefreshTokenService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       UserMapper userMapper,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       RefreshTokenService refreshTokenService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    public UserResponse register(RegistrationRequest request) {
        boolean userExists = userRepository.existsByEmail(request.email());
        if (userExists) {
            throw new UserAlreadyExists();
        }
        String hashedPassword = passwordEncoder.encode(request.password());

        User user = new User(request.name(), request.email(), hashedPassword);

        User savedUser = userRepository.save(user);

        return userMapper.toResponse(savedUser);
    }

    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager
                .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                        request.email(),
                        request.password()
                ));

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        String refreshToken = refreshTokenService.createSession(user);
        String accessToken = jwtService.generateToken(email);

        return new LoginResponse(accessToken, refreshToken, "Bearer");
    }

    public RefreshResponse refresh(RefreshRequest request) {
        RotatedRefreshToken refreshToken =
                refreshTokenService.rotate(request.refreshToken());

        String accessToken = jwtService.generateToken(refreshToken.email());

        return new RefreshResponse(
                accessToken,
                refreshToken.rawToken(),
                "Bearer"
        );
    }

    public void logout(RefreshRequest request,Authentication authentication) {
        // Validate authentication
        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken
        ) {
            throw new AccessDeniedException("User is not authenticated");
        }

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        refreshTokenService.revokeSession(request.refreshToken(),user.getId());
    }

    public void logoutAll(Authentication authentication) {
        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken
        ) {
            throw new AccessDeniedException("User is not authenticated");
        }

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException(
                        "Authenticated user not found"
                ));

        refreshTokenService.revokeAllSessions(user.getId());
    }
}
