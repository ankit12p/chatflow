package com.chatflow.auth;

import com.chatflow.auth.dto.LoginRequest;
import com.chatflow.auth.dto.LoginResponse;
import com.chatflow.auth.dto.RegisterRequest;
import com.chatflow.auth.dto.UpdateProfileRequest;
import com.chatflow.auth.dto.UserResponse;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AuthService {

    // Valid-format BCrypt hash used to run a constant-time password check when user is absent.
    // Prevents user-enumeration via timing side channel.
    private static final String DUMMY_BCRYPT_HASH =
        "$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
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

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String identifier = request.usernameOrEmail().trim();
        Optional<User> userOpt = userRepository.findByUsername(identifier)
            .or(() -> userRepository.findByEmail(identifier.toLowerCase()));

        // Always run BCrypt (constant-time) to avoid leaking user existence via response time.
        String hashToCompare = userOpt.map(User::getPassword).orElse(DUMMY_BCRYPT_HASH);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hashToCompare);

        if (userOpt.isEmpty() || !passwordMatches) {
            throw new InvalidCredentialsException("Invalid credentials");
        }

        User user = userOpt.get();
        String token = jwtService.generateToken(user);
        return LoginResponse.of(token, jwtService.getExpirationMs(), user);
    }

    @Transactional
    public UserResponse updateProfile(User currentUser, UpdateProfileRequest request) {
        User managed = userRepository.findById(currentUser.getId())
            .orElseThrow(() -> new InvalidCredentialsException("User not found"));

        if (request.displayName() != null) {
            String trimmed = request.displayName().trim();
            if (!trimmed.isEmpty()) {
                managed.setDisplayName(trimmed);
            }
        }

        if (request.avatarUrl() != null) {
            String trimmedUrl = request.avatarUrl().trim();
            managed.setAvatarUrl(trimmedUrl.isEmpty() ? null : trimmedUrl);
        }

        User saved = userRepository.save(managed);
        return UserResponse.from(saved);
    }
}