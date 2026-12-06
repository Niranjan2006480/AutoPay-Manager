package com.autopaymanager.service;

import com.autopaymanager.entity.User;
import com.autopaymanager.exception.DuplicateResourceException;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.repository.UserRepository;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service class responsible for user registration, BCrypt authentication,
 * and user lookup operations.
 */
// @Service marks this class as a Spring-managed business logic component.
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Constructor injection: Spring automatically provides UserRepository and the
     * PasswordEncoder bean configured in PasswordEncoderConfig when creating UserService.
     */
    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Registers a new user with rawPassword.
     * Checks if email is already present, hashes rawPassword with BCrypt,
     * sets passwordHash, and saves the user. Plain password is never saved.
     */
    // @Transactional ensures the database check and insert execute inside a single transaction.
    @Transactional
    public User registerUser(User user, String rawPassword) {
        if (user == null) {
            throw new IllegalArgumentException("User details cannot be null");
        }
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required for registration");
        }
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("Raw password cannot be null or empty");
        }

        // Normalize email consistently across registration and authentication
        String normalizedEmail = user.getEmail().trim().toLowerCase();
        user.setEmail(normalizedEmail);

        // Check whether the email already exists
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new DuplicateResourceException("Email is already registered: " + normalizedEmail);
        }

        // Hash the raw password securely using BCrypt before saving
        String hashedPassword = passwordEncoder.encode(rawPassword);
        user.setPasswordHash(hashedPassword);

        return userRepository.save(user);
    }

    /**
     * Authenticates a user by email and raw password using BCrypt matches.
     */
    public Optional<User> authenticateUser(String email, String rawPassword) {
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            return Optional.empty();
        }

        Optional<User> optionalUser = userRepository.findByEmail(email.trim().toLowerCase());
        if (optionalUser.isPresent()) {
            User user = optionalUser.get();
            if (passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
                return Optional.of(user);
            }
        }

        return Optional.empty();
    }

    /**
     * Retrieves a user by ID.
     */
    @Transactional(readOnly = true)
    public Optional<User> getUserById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return userRepository.findById(id);
    }

    /**
     * Retrieves a user by ID or throws ResourceNotFoundException if the user does not exist.
     */
    @Transactional(readOnly = true)
    public User getRequiredUserById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    /**
     * Updates only the authenticated user's fullName.
     * Email and passwordHash are intentionally never modified here.
     */
    @Transactional
    public User updateUserProfile(Long userId, String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name is required");
        }
        User existingUser = getRequiredUserById(userId);
        existingUser.setFullName(fullName.trim());
        return userRepository.save(existingUser);
    }

    /**
     * Retrieves a user by email.
     */
    @Transactional(readOnly = true)
    public Optional<User> getUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email cannot be empty");
        }
        return userRepository.findByEmail(email.trim().toLowerCase());
    }
}
