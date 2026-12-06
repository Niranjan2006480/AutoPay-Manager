package com.autopaymanager.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configures hardened Cross-Origin Resource Sharing (CORS) for REST API endpoints under /api/**.
 * Only explicitly configured trusted origins are permitted when session-cookie credentials are enabled.
 */
// @Configuration registers this Spring MVC CORS configuration bean.
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;

    /**
     * Constructor injection reading comma-separated allowed origins from application properties
     * and validating that no empty or wildcard ('*') origins are configured.
     *
     * @param rawAllowedOrigins comma-separated list of trusted frontend origins
     */
    public CorsConfig(@Value("${app.cors.allowed-origins:http://localhost:5173}") String rawAllowedOrigins) {
        this.allowedOrigins = parseAndValidateAllowedOrigins(rawAllowedOrigins);
    }

    /**
     * Parses comma-separated origin entries, trims whitespace, and rejects empty values or wildcards
     * because wildcard origins are unsafe and disallowed alongside allowCredentials(true).
     *
     * @param rawAllowedOrigins raw property string
     * @return validated array of explicit origins
     */
    public static String[] parseAndValidateAllowedOrigins(String rawAllowedOrigins) {
        if (rawAllowedOrigins == null || rawAllowedOrigins.isBlank()) {
            throw new IllegalArgumentException(
                    "app.cors.allowed-origins must contain at least one explicit origin when credentials are enabled");
        }

        String[] parts = rawAllowedOrigins.split(",");
        List<String> validOrigins = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("CORS allowed origins must not contain empty entries");
            }
            if (trimmed.contains("*")) {
                throw new IllegalArgumentException(
                        "Wildcard CORS origin ('*') is not permitted when credentials are enabled: " + trimmed);
            }
            validOrigins.add(trimmed);
        }

        if (validOrigins.isEmpty()) {
            throw new IllegalArgumentException("At least one valid CORS allowed origin is required");
        }
        return validOrigins.toArray(new String[0]);
    }

    /**
     * Applies strict CORS rules exclusively to /api/** so static React SPA assets remain unaffected.
     *
     * @param registry Spring MVC CorsRegistry
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                // Only allow explicitly configured origins (never '*').
                .allowedOrigins(allowedOrigins)
                // Restrict to required REST API methods and preflight OPTIONS.
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                // Allow only required request headers (Content-Type, Accept, and X-CSRF-TOKEN).
                .allowedHeaders("Content-Type", "Accept", "X-CSRF-TOKEN")
                // Enable session-cookie credentials for the explicit trusted origins only.
                .allowCredentials(true);
    }
}
