package com.school.dto;

import com.school.entity.enums.RoleName;
import com.school.security.PasswordPolicy;
import jakarta.validation.constraints.*;

/** Owner's registration of a new employee: the employee details plus the login. */
public class RegisterEmployeeForm extends EmployeeForm {

    /** Blank: generated from the admission number, mobile number or employee code. */
    @Size(max = 60)
    @Pattern(regexp = "^$|^[A-Za-z0-9._-]{3,60}$", message = "Username needs at least 3 letters, digits, dots, underscores or hyphens")
    private String username;

    /** Blank: a temporary password is generated and shown once. */
    @Size(max = 72, message = "Password must be at most 72 characters")
    private String password;

    /** Used for non-teaching staff only; teaching staff always get the teacher role. */
    private RoleName loginRole;

    /** The password typed a second time. The pages always send it; API clients may leave it out. */
    private String confirmPassword;

    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        return confirmPassword == null || confirmPassword.equals(password == null ? "" : password);
    }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    @AssertTrue(message = "Choose a role for the login")
    public boolean isLoginRoleChosen() {
        return isTeacher() || loginRole != null;
    }

    @AssertTrue(message = "Password must be 8 to 72 characters and contain letters and digits")
    public boolean isPasswordAcceptable() {
        return password == null || password.isBlank() || PasswordPolicy.isStrong(password);
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public RoleName getLoginRole() { return loginRole; }
    public void setLoginRole(RoleName loginRole) { this.loginRole = loginRole; }
}
