package com.autopaymanager.service;

import com.autopaymanager.config.GoogleIntegrationProperties;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/**
 * Encrypts and decrypts sensitive OAuth tokens using AES-256-GCM authenticated encryption
 * with a unique random 96-bit IV per ciphertext. Never logs plaintext tokens or keys.
 */
@Service
public class TokenEncryptionService {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final String PREFIX = "v1:";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final GoogleIntegrationProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public TokenEncryptionService(GoogleIntegrationProperties properties) {
        this.properties = properties;
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return null;
        }
        SecretKey key = resolveSecretKey();
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            return PREFIX
                    + Base64.getEncoder().encodeToString(iv)
                    + ":"
                    + Base64.getEncoder().encodeToString(ciphertext);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encrypt OAuth token securely");
        }
    }

    public String decrypt(String encryptedValue) {
        if (encryptedValue == null || encryptedValue.isBlank()) {
            return null;
        }
        if (!encryptedValue.startsWith(PREFIX)) {
            throw new IllegalStateException("Unsupported encrypted token format");
        }
        SecretKey key = resolveSecretKey();
        try {
            String[] parts = encryptedValue.substring(PREFIX.length()).split(":", 2);
            if (parts.length != 2) {
                throw new IllegalStateException("Malformed encrypted token payload");
            }
            byte[] iv = Base64.getDecoder().decode(parts[0]);
            byte[] ciphertext = Base64.getDecoder().decode(parts[1]);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] plaintext = cipher.doFinal(ciphertext);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to decrypt OAuth token — verify GOOGLE_TOKEN_ENCRYPTION_KEY");
        }
    }

    public boolean isKeyConfigured() {
        String rawKey = properties.getTokenEncryptionKey();
        if (rawKey == null || rawKey.isBlank()) {
            return false;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(rawKey);
            return decoded.length == 32;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private SecretKey resolveSecretKey() {
        String rawKey = properties.getTokenEncryptionKey();
        if (rawKey == null || rawKey.isBlank()) {
            throw new IllegalStateException(
                    "GOOGLE_TOKEN_ENCRYPTION_KEY is not configured. Generate one with: openssl rand -base64 32");
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(rawKey);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("GOOGLE_TOKEN_ENCRYPTION_KEY must be valid Base64 encoding a 32-byte key");
        }
        if (decoded.length != 32) {
            throw new IllegalStateException(
                    "GOOGLE_TOKEN_ENCRYPTION_KEY must decode to exactly 32 bytes (256 bits) for AES-256-GCM");
        }
        return new SecretKeySpec(decoded, "AES");
    }
}
