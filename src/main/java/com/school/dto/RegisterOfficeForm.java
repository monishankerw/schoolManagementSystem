package com.school.dto;

import com.school.security.PasswordPolicy;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Owner's registration of a principal or another owner: a login without an employee record. */
public class RegisterOfficeForm {

    @NotBlank(message = "Full name is required")
    @Size(max = 120)
    private String fullName;

    @Email(message = "Enter a valid email")
    @Size(max = 120)
    private String email;

    @NotBlank(message = "Username is required")
    @Pattern(regexp = "^$|^[A-Za-z0-9._-]{3,60}$", message = "Username needs at least 3 letters, digits, dots, underscores or hyphens")
    private String username;

    /** Blank: a temporary password is generated and shown once. */
    @Size(max = 72, message = "Password must be at most 72 characters")
    private String password;

    /** The password typed a second time. The pages always send it; API clients may leave it out. */
    private String confirmPassword;

    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        return confirmPassword == null || confirmPassword.equals(password == null ? "" : password);
    }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    @AssertTrue(message = "Password must be 8 to 72 characters and contain letters and digits")
    public boolean isPasswordAcceptable() {
        return password == null || password.isBlank() || PasswordPolicy.isStrong(password);
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
