package com.autopaymanager.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuration class that defines the password hashing bean for the application.
 * Keeping this in a dedicated configuration class avoids creating encoders manually inside services.
 */
// @Configuration tells Spring that this class contains bean definitions to register in the application context.
@Configuration
public class PasswordEncoderConfig {

    /**
     * Creates and registers a BCrypt-based PasswordEncoder bean.
     *
     * @return a BCryptPasswordEncoder instance used to hash and verify user passwords safely
     */
    // @Bean instructs Spring to manage the returned PasswordEncoder object so services can receive it via injection.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
