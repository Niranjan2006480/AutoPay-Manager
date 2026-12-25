package com.autopaymanager.service;

import com.autopaymanager.entity.AuthProviderType;
import com.autopaymanager.entity.User;
import com.autopaymanager.entity.UserAuthProvider;
import com.autopaymanager.exception.DuplicateResourceException;
import com.autopaymanager.exception.InvalidCredentialsException;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.repository.UserAuthProviderRepository;
import com.autopaymanager.repository.UserRepository;
import com.autopaymanager.service.GoogleIdTokenService.VerifiedGoogleIdentity;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles Google Sign-In authentication, registration, and explicit account linking.
 * Security rules:
 * - Always trusts Google's verified 'sub' claim, never frontend-supplied email/userId.
 * - Never auto-merges an existing password account based on matching email alone.
 */
@Service
public class GoogleAuthService {

    private final GoogleIdTokenService googleIdTokenService;
    private final UserAuthProviderRepository authProviderRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    public record GoogleAuthResult(User user, boolean newlyCreated) {}

    public GoogleAuthService(GoogleIdTokenService googleIdTokenService,
                             UserAuthProviderRepository authProviderRepository,
                             UserRepository userRepository,
                             PasswordEncoder passwordEncoder) {
        this.googleIdTokenService = googleIdTokenService;
        this.authProviderRepository = authProviderRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public GoogleAuthResult authenticateWithGoogle(String idToken) {
        VerifiedGoogleIdentity identity = googleIdTokenService.verifyIdToken(idToken);
        if (identity.email() == null || identity.email().isBlank()) {
            throw new InvalidCredentialsException("Google account did not provide an email address");
        }
        if (!identity.emailVerified()) {
            throw new InvalidCredentialsException("Google email address must be verified");
        }

        // 1. Existing Google identity lookup by stable 'sub' claim
        Optional<UserAuthProvider> existingLink = authProviderRepository
                .findByProviderAndProviderSubject(AuthProviderType.GOOGLE, identity.subject());
        if (existingLink.isPresent()) {
            UserAuthProvider link = existingLink.get();
            // Keep provider email metadata fresh without changing the local account identity email
            if (!identity.email().equalsIgnoreCase(link.getProviderEmail())) {
                link.setProviderEmail(identity.email());
                authProviderRepository.save(link);
            }
            return new GoogleAuthResult(link.getUser(), false);
        }

        // 2. Refuse automatic merging if an existing account already owns this email
        Optional<User> existingEmailUser = userRepository.findByEmail(identity.email());
        if (existingEmailUser.isPresent()) {
            throw new DuplicateResourceException(
                    "An account with this email already exists. Please sign in with your password and link Google from Settings → Connected Accounts.");
        }

        // 3. Create new Google-only user with an unusable random BCrypt hash
        User newUser = new User();
        newUser.setFullName(identity.fullName());
        newUser.setEmail(identity.email());
        newUser.setPasswordHash(generateUnusablePasswordHash());
        newUser.setPasswordLoginEnabled(Boolean.FALSE);
        User savedUser = userRepository.save(newUser);

        UserAuthProvider link = new UserAuthProvider();
        link.setUser(savedUser);
        link.setProvider(AuthProviderType.GOOGLE);
        link.setProviderSubject(identity.subject());
        link.setProviderEmail(identity.email());
        link.setEmailVerified(identity.emailVerified());
        authProviderRepository.save(link);

        return new GoogleAuthResult(savedUser, true);
    }

    @Transactional
    public Map<String, Object> linkGoogleToAuthenticatedUser(Long userId, String idToken) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        VerifiedGoogleIdentity identity = googleIdTokenService.verifyIdToken(idToken);
        if (!identity.emailVerified()) {
            throw new InvalidCredentialsException("Google email address must be verified before linking");
        }

        // Prevent linking a Google sub already owned by another account
        Optional<UserAuthProvider> bySubject = authProviderRepository
                .findByProviderAndProviderSubject(AuthProviderType.GOOGLE, identity.subject());
        if (bySubject.isPresent()) {
            if (bySubject.get().getUser().getId().equals(userId)) {
                return buildProviderStatus(user);
            }
            throw new DuplicateResourceException("This Google account is already linked to another AutoPay-Manager account.");
        }

        // Prevent overwriting an already-linked different Google account on the same user
        Optional<UserAuthProvider> byUser = authProviderRepository
                .findByUserIdAndProvider(userId, AuthProviderType.GOOGLE);
        if (byUser.isPresent()) {
            throw new DuplicateResourceException("Your account is already linked to a Google account. Unlink it first to switch.");
        }

        UserAuthProvider link = new UserAuthProvider();
        link.setUser(user);
        link.setProvider(AuthProviderType.GOOGLE);
        link.setProviderSubject(identity.subject());
        link.setProviderEmail(identity.email());
        link.setEmailVerified(identity.emailVerified());
        authProviderRepository.save(link);

        return buildProviderStatus(user);
    }

    @Transactional
    public Map<String, Object> unlinkGoogleFromAuthenticatedUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        Optional<UserAuthProvider> existing = authProviderRepository
                .findByUserIdAndProvider(userId, AuthProviderType.GOOGLE);
        if (existing.isEmpty()) {
            return buildProviderStatus(user);
        }

        if (Boolean.FALSE.equals(user.getPasswordLoginEnabled())) {
            throw new IllegalStateException(
                    "Set a password in Profile before unlinking Google Sign-In so you do not lose access to your account.");
        }

        authProviderRepository.delete(existing.get());
        return buildProviderStatus(user);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getLinkedProvidersStatus(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        return buildProviderStatus(user);
    }

    private Map<String, Object> buildProviderStatus(User user) {
        List<UserAuthProvider> providers = authProviderRepository.findByUserId(user.getId());
        UserAuthProvider google = providers.stream()
                .filter(p -> p.getProvider() == AuthProviderType.GOOGLE)
                .findFirst()
                .orElse(null);

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("passwordLoginEnabled", Boolean.TRUE.equals(user.getPasswordLoginEnabled()));
        map.put("googleLinked", google != null);
        map.put("googleEmail", google != null ? google.getProviderEmail() : null);
        map.put("googleLinkedAt", google != null ? google.getLinkedAt() : null);
        return map;
    }

    private String generateUnusablePasswordHash() {
        byte[] random = new byte[48];
        secureRandom.nextBytes(random);
        return passwordEncoder.encode(Base64.getUrlEncoder().withoutPadding().encodeToString(random));
    }
}
