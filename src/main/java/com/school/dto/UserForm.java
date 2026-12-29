package com.school.dto;

import com.school.entity.enums.*;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

public class UserForm {

    private Long id;

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 60)
    @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Only letters, digits, dot, underscore and hyphen are allowed")
    private String username;

    @NotBlank(message = "Full name is required")
    @Size(max = 120)
    private String fullName;

    @Email
    @Size(max = 120)
    private String email;

    @Pattern(regexp = "^$|^[0-9+\\- ]{8,20}$", message = "Enter a valid phone number")
    private String phone;

    /** Required when creating; optional on edit (blank keeps the current password). */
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

    private boolean enabled = true;

    @NotEmpty(message = "Select at least one role")
    private Set<String> roles = new HashSet<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Set<String> getRoles() {
        return roles;
    }

    public void setRoles(Set<String> roles) {
        this.roles = roles;
    }
}
