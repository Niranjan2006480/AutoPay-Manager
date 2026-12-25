package com.autopaymanager.dto.request;

import jakarta.validation.constraints.NotBlank;

public class GoogleSignInRequest {

    @NotBlank(message = "Google ID token is required")
    private String idToken;

    public GoogleSignInRequest() {
    }

    public GoogleSignInRequest(String idToken) {
        this.idToken = idToken;
    }

    public String getIdToken() { return idToken; }
    public void setIdToken(String idToken) { this.idToken = idToken; }
}
