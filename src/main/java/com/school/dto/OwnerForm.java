package com.school.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** One more owner for a school, added by the administrator. The password is generated. */
public record OwnerForm(
        @NotBlank(message = "Username is required") @Size(min = 3, max = 60, message = "Username: 3 to 60 characters")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Username: only letters, digits, dot, underscore and hyphen") String username,
        @NotBlank(message = "Full name is required") @Size(max = 120) String fullName,
        @Email(message = "Enter a valid email address") @Size(max = 120) String email) {

    public String emailOrNull() {
        return email == null || email.isBlank() ? null : email.trim();
    }
}
