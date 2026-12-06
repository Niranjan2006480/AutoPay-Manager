package com.autopaymanager.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configures Spring MVC interceptors for REST API routes.
 * Scopes CSRF protection strictly to /api/** so React SPA routes and static assets remain unaffected.
 */
// @Configuration registers this Spring MVC configuration bean.
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final CsrfProtectionInterceptor csrfProtectionInterceptor;

    /**
     * Constructor injection providing the CSRF protection interceptor.
     */
    public WebMvcConfig(CsrfProtectionInterceptor csrfProtectionInterceptor) {
        this.csrfProtectionInterceptor = csrfProtectionInterceptor;
    }

    /**
     * Registers CsrfProtectionInterceptor exclusively for REST endpoints under /api/**.
     *
     * @param registry Spring MVC InterceptorRegistry
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(csrfProtectionInterceptor)
                .addPathPatterns("/api/**");
    }
}
