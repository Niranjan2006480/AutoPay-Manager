package com.autopaymanager.dto.response;

/**
 * Response DTO returned by GET /api/auth/csrf containing the session-bound CSRF token
 * and the HTTP request header name expected on state-changing API calls.
 */
public class CsrfTokenResponse {

    private String csrfToken;
    private String headerName;

    public CsrfTokenResponse() {
    }

    public CsrfTokenResponse(String csrfToken, String headerName) {
        this.csrfToken = csrfToken;
        this.headerName = headerName;
    }

    public String getCsrfToken() {
        return csrfToken;
    }

    public void setCsrfToken(String csrfToken) {
        this.csrfToken = csrfToken;
    }

    public String getHeaderName() {
        return headerName;
    }

    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }
}
