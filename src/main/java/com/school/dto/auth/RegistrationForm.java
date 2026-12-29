package com.school.dto.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Self-registration for a portal account, used by both the web page (/register) and the API (POST /api/auth/register).
 * The account is linked to an existing admission record, so only families already admitted can register, and staff
 * or owner accounts can never be created this way.
 */
public class RegistrationForm {

    @NotNull(message = "Choose whether you are a parent or a student")
    private RegistrationType accountType = RegistrationType.PARENT;

    @NotBlank(message = "Admission number is required")
    @Size(max = 30)
    private String admissionNo;

    /** Parent verification: the mobile number registered with the school. */
    @Pattern(regexp = "^$|^[6-9][0-9]{9}$", message = "Enter the 10-digit mobile number registered with the school")
    private String parentPhone;

    /** Student verification: date of birth as recorded at admission. */
    @Past(message = "Date of birth must be in the past")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 60, message = "Username must be 3 to 60 characters")
    @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Only letters, digits, dot, underscore and hyphen are allowed")
    private String username;

    @Email(message = "Enter a valid email address")
    @Size(max = 120)
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Password must contain letters and digits")
    private String password;

    @NotBlank(message = "Please confirm the password")
    private String confirmPassword;

    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        return password == null || password.equals(confirmPassword);
    }

    @AssertTrue(message = "Parents must enter the registered mobile number; students must enter their date of birth")
    public boolean isVerificationProvided() {
        if (accountType == RegistrationType.PARENT) {
            return parentPhone != null && !parentPhone.isBlank();
        }
        return accountType != RegistrationType.STUDENT || dateOfBirth != null;
    }

    public RegistrationType getAccountType() {
        return accountType;
    }

    public void setAccountType(RegistrationType accountType) {
        this.accountType = accountType;
    }

    public String getAdmissionNo() {
        return admissionNo;
    }

    public void setAdmissionNo(String admissionNo) {
        this.admissionNo = admissionNo;
    }

    public String getParentPhone() {
        return parentPhone;
    }

    public void setParentPhone(String parentPhone) {
        this.parentPhone = parentPhone;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }
}
