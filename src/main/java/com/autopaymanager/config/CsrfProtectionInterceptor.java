package com.autopaymanager.config;

import com.autopaymanager.dto.response.ErrorResponse;
import com.autopaymanager.exception.InvalidCsrfTokenException;
import com.autopaymanager.service.RestCsrfService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Spring MVC interceptor enforcing session-bound CSRF token validation for state-changing
 * REST API requests under /api/** while leaving GET, HEAD, OPTIONS, and React SPA routes unaffected.
 */
// @Component registers this interceptor so WebMvcConfig can inject and map it to /api/**.
@Component
public class CsrfProtectionInterceptor implements HandlerInterceptor {

    private final RestCsrfService restCsrfService;
    private final ObjectMapper objectMapper;

    /**
     * Constructor injection for CSRF validation and fallback JSON error serialization.
     */
    public CsrfProtectionInterceptor(RestCsrfService restCsrfService, ObjectMapper objectMapper) {
        this.restCsrfService = restCsrfService;
        this.objectMapper = objectMapper;
    }

    /**
     * Validates the X-CSRF-TOKEN header on state-changing HTTP methods (POST, PUT, PATCH, DELETE).
     * Allows safe methods (GET, HEAD, OPTIONS) without CSRF validation.
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String method = request.getMethod();
        if ("GET".equalsIgnoreCase(method)
                || "HEAD".equalsIgnoreCase(method)
                || "OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }

        if (restCsrfService.isValidToken(request)) {
            return true;
        }

        // Let GlobalExceptionHandler serialize the 403 JSON response when targeting a @RestController.
        if (handler instanceof HandlerMethod handlerMethod
                && handlerMethod.getBeanType().isAnnotationPresent(RestController.class)) {
            throw new InvalidCsrfTokenException("Missing or invalid CSRF token");
        }

        // Fallback consistent 403 JSON response if an unmapped /api/** route is targeted directly.
        ErrorResponse errorBody = new ErrorResponse(
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                "Missing or invalid CSRF token",
                request.getRequestURI()
        );
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(errorBody));
        return false;
    }
}
