package com.autopaymanager.config;

import jakarta.annotation.PostConstruct;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Validates critical security invariants whenever the 'prod' profile is active.
 * Fails startup safely if production database TLS verification, schema validation mode,
 * or Secure session cookie settings are weakened or misconfigured.
 */
// @Configuration registers this startup validator; @Profile("prod") limits it strictly to production.
@Configuration
@Profile("prod")
public class ProductionSecurityConfig {

    private final String datasourceUrl;
    private final String datasourceUsername;
    private final String datasourcePassword;
    private final String ddlAuto;
    private final boolean cookieSecure;
    private final boolean cookieHttpOnly;
    private final String cookieSameSite;
    private final String trackingModes;

    /**
     * Constructor injection reading resolved production properties without logging sensitive values.
     */
    public ProductionSecurityConfig(
            @Value("${spring.datasource.url}") String datasourceUrl,
            @Value("${spring.datasource.username}") String datasourceUsername,
            @Value("${spring.datasource.password}") String datasourcePassword,
            @Value("${spring.jpa.hibernate.ddl-auto}") String ddlAuto,
            @Value("${server.servlet.session.cookie.secure:false}") boolean cookieSecure,
            @Value("${server.servlet.session.cookie.http-only:false}") boolean cookieHttpOnly,
            @Value("${server.servlet.session.cookie.same-site:}") String cookieSameSite,
            @Value("${server.servlet.session.tracking-modes:}") String trackingModes) {
        this.datasourceUrl = datasourceUrl;
        this.datasourceUsername = datasourceUsername;
        this.datasourcePassword = datasourcePassword;
        this.ddlAuto = ddlAuto;
        this.cookieSecure = cookieSecure;
        this.cookieHttpOnly = cookieHttpOnly;
        this.cookieSameSite = cookieSameSite;
        this.trackingModes = trackingModes;
    }

    /**
     * Validates production environment security settings after bean construction.
     * Never includes credentials or raw JDBC URLs in exception messages.
     */
    @PostConstruct
    public void validateProductionSettings() {
        if (datasourceUrl == null || datasourceUrl.isBlank()) {
            throw new IllegalStateException("Production DB_URL must be configured");
        }
        if (datasourceUsername == null || datasourceUsername.isBlank()
                || datasourcePassword == null || datasourcePassword.isBlank()) {
            throw new IllegalStateException("Production database credentials must be configured via environment variables");
        }

        validateDatabaseTls(datasourceUrl);

        if (!"validate".equalsIgnoreCase(ddlAuto)) {
            throw new IllegalStateException(
                    "Production spring.jpa.hibernate.ddl-auto must be 'validate', found: " + ddlAuto);
        }
        if (!cookieSecure) {
            throw new IllegalStateException("Production session cookies must enable Secure=true");
        }
        if (!cookieHttpOnly) {
            throw new IllegalStateException("Production session cookies must enable HttpOnly=true");
        }

        validateCookieSameSite(cookieSameSite);
        validateCookieOnlyTracking(trackingModes);
    }

    /**
     * Ensures production session cookies explicitly restrict cross-site transmission via SameSite=Lax or Strict.
     */
    public static void validateCookieSameSite(String sameSite) {
        if (sameSite == null || sameSite.isBlank()) {
            throw new IllegalStateException(
                    "Production server.servlet.session.cookie.same-site must be configured as 'lax' or 'strict'");
        }
        String normalized = sameSite.trim().toLowerCase(Locale.ROOT);
        if (!"lax".equals(normalized) && !"strict".equals(normalized)) {
            throw new IllegalStateException(
                    "Production session cookie SameSite must be 'lax' or 'strict', found: " + normalized);
        }
    }

    /**
     * Ensures production session tracking uses cookies exclusively (no URL rewriting).
     */
    public static void validateCookieOnlyTracking(String trackingModes) {
        if (trackingModes == null || trackingModes.isBlank()) {
            throw new IllegalStateException(
                    "Production server.servlet.session.tracking-modes must be configured as 'cookie'");
        }
        String[] parts = trackingModes.split(",");
        boolean hasCookie = false;
        for (String part : parts) {
            String normalized = part.trim().toLowerCase(Locale.ROOT);
            if (!"cookie".equals(normalized)) {
                throw new IllegalStateException(
                        "Production session tracking-modes must be cookie-only, found: " + trackingModes);
            }
            hasCookie = true;
        }
        if (!hasCookie) {
            throw new IllegalStateException(
                    "Production server.servlet.session.tracking-modes must be configured as 'cookie'");
        }
    }

    /**
     * Ensures the production MySQL JDBC URL enforces verified TLS certificate validation
     * and does not disable SSL or server certificate checks.
     *
     * @param jdbcUrl configured JDBC connection string (never logged)
     */
    public static void validateDatabaseTls(String jdbcUrl) {
        String lower = jdbcUrl.toLowerCase(Locale.ROOT);
        if (lower.contains("usessl=false")
                || lower.contains("sslmode=disabled")
                || lower.contains("sslmode=preferred")
                || lower.contains("sslmode=required")
                || lower.contains("verifyservercertificate=false")
                || lower.contains("allowpublickeyretrieval=true")) {
            throw new IllegalStateException(
                    "Production database URL must not disable TLS or certificate verification");
        }

        boolean hasVerifiedSslMode = lower.contains("sslmode=verify_identity")
                || lower.contains("sslmode=verify_ca");
        boolean hasLegacyVerifiedSsl = lower.contains("usessl=true")
                && lower.contains("verifyservercertificate=true");

        if (!hasVerifiedSslMode && !hasLegacyVerifiedSsl) {
            throw new IllegalStateException(
                    "Production database URL must enable verified TLS (sslMode=VERIFY_IDENTITY or VERIFY_CA)");
        }
    }
}
