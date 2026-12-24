package com.chatflow.auth;

import com.chatflow.auth.dto.RegisterRequest;
import com.chatflow.auth.dto.UserResponse;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new UserAlreadyExistsException("Username already taken");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new UserAlreadyExistsException("Email already registered");
        }

        User user = new User();
        user.setUsername(request.username().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(request.password()));
        String displayName = (request.displayName() != null && !request.displayName().isBlank())
            ? request.displayName().trim()
            : request.username();
        user.setDisplayName(displayName);

        User saved = userRepository.save(user);
        return UserResponse.from(saved);
    }
}