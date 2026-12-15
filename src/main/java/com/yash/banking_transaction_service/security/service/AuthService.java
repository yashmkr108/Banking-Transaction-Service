package com.yash.banking_transaction_service.security.service;

import com.yash.banking_transaction_service.dto.UserResponse;
import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.exceptions.user.UserAlreadyExists;
import com.yash.banking_transaction_service.mapper.UserMapper;
import com.yash.banking_transaction_service.repository.UserRepository;
import com.yash.banking_transaction_service.security.dto.RegistrationRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PostMapping;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    public UserResponse register(RegistrationRequest request){
        boolean userExists = userRepository.existsByEmail(request.email());
        if (userExists) {
            throw new UserAlreadyExists();
        }
        String hashedPassword = passwordEncoder.encode(request.password());

        User user = new User(request.name(), request.email(), hashedPassword);

        User savedUser = userRepository.save(user);

        return userMapper.toResponse(savedUser);
    }
}
