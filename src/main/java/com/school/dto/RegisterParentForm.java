package com.school.dto;

import com.school.security.PasswordPolicy;
import jakarta.validation.constraints.*;

/** Owner's registration of a parent of a student who is already admitted. */
public class RegisterParentForm {

    @NotBlank(message = "The child's admission number is required")
    @Size(max = 30)
    private String childAdmissionNo;

    @Size(max = 120)
    private String fatherName;

    @Size(max = 120)
    private String motherName;

    @Size(max = 120)
    private String guardianName;

    @NotBlank(message = "Mobile number is required")
    @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Enter a valid 10-digit mobile number")
    private String parentPhone;

    @Email
    @Size(max = 120)
    private String parentEmail;

    /** Blank: generated from the admission number, mobile number or employee code. */
    @Size(max = 60)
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

    @AssertTrue(message = "Enter the father's, mother's or guardian's name")
    public boolean isParentNamePresent() {
        return notBlank(fatherName) || notBlank(motherName) || notBlank(guardianName);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    @AssertTrue(message = "Password must be 8 to 72 characters and contain letters and digits")
    public boolean isPasswordAcceptable() {
        return password == null || password.isBlank() || PasswordPolicy.isStrong(password);
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getChildAdmissionNo() { return childAdmissionNo; }
    public void setChildAdmissionNo(String childAdmissionNo) { this.childAdmissionNo = childAdmissionNo; }
    public String getFatherName() { return fatherName; }
    public void setFatherName(String fatherName) { this.fatherName = fatherName; }
    public String getMotherName() { return motherName; }
    public void setMotherName(String motherName) { this.motherName = motherName; }
    public String getGuardianName() { return guardianName; }
    public void setGuardianName(String guardianName) { this.guardianName = guardianName; }
    public String getParentPhone() { return parentPhone; }
    public void setParentPhone(String parentPhone) { this.parentPhone = parentPhone; }
    public String getParentEmail() { return parentEmail; }
    public void setParentEmail(String parentEmail) { this.parentEmail = parentEmail; }
}
