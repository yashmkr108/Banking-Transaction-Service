package com.yash.banking_transaction_service.security.service;

import com.yash.banking_transaction_service.dto.UserResponse;
import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.exceptions.user.UserAlreadyExists;
import com.yash.banking_transaction_service.exceptions.user.UserNotFoundException;
import com.yash.banking_transaction_service.mapper.UserMapper;
import com.yash.banking_transaction_service.repository.UserRepository;
import com.yash.banking_transaction_service.security.dto.LoginRequest;
import com.yash.banking_transaction_service.security.dto.LoginResponse;
import com.yash.banking_transaction_service.security.dto.RegistrationRequest;
import com.yash.banking_transaction_service.security.jwt.JwtService;
import io.jsonwebtoken.Jwt;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PostMapping;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       UserMapper userMapper,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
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
        System.out.println("Reached the service");
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new UserNotFoundException());
        System.out.println(
                passwordEncoder.matches(request.password(), user.getPasswordHash())
        );
        Authentication authentication = authenticationManager
                .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                        request.email(),
                        request.password()
                ));

        String email = authentication.getName();


        String accessToken = jwtService.generateToken(email);
        return new LoginResponse(accessToken, "Bearer");
    }
}
