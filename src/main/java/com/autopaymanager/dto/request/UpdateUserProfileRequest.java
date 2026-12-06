package com.autopaymanager.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO used for updating the authenticated user's profile via PUT /api/users/me.
 * Only fullName is editable to preserve account email identity and password security.
 */
public class UpdateUserProfileRequest {

    @NotBlank(message = "Full name is required")
    @Size(max = 255, message = "Full name must not exceed 255 characters")
    private String fullName;

    public UpdateUserProfileRequest() {
    }

    public UpdateUserProfileRequest(String fullName) {
        this.fullName = fullName;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }
}
