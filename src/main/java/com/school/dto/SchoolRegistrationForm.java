package com.school.dto;

import com.school.entity.enums.InstitutionType;
import com.school.security.PasswordPolicy;
import jakarta.validation.constraints.*;

/** Administrator: a new school and its first owner. */
public class SchoolRegistrationForm {

    /** School, college or coaching centre: decides the wording and the classes it starts with. */
    @NotNull(message = "Choose a type")
    private InstitutionType type = InstitutionType.SCHOOL;

    @NotBlank(message = "Name is required")
    @Size(max = 150)
    private String name;

    /** Part of the sign-in address. Blank: made from the name. */
    @Pattern(regexp = "^$|^[A-Za-z0-9-]{3,20}$", message = "Use 3 to 20 letters, digits or hyphens")
    private String code;

    @Size(max = 40)
    private String board;

    @Size(max = 80)
    private String city;

    @NotBlank(message = "State is required")
    @Size(max = 80)
    private String state;

    @Pattern(regexp = "^$|^[1-9][0-9]{5}$", message = "Enter a valid 6-digit PIN code")
    private String pincode;

    @Pattern(regexp = "^$|^[0-9 +-]{6,20}$", message = "Enter a valid phone number")
    private String phone;

    @Email
    @Size(max = 120)
    private String email;

    @NotBlank(message = "Owner's name is required")
    @Size(max = 120)
    private String adminName;

    @NotBlank(message = "Username is required")
    @Pattern(regexp = "^$|^[A-Za-z0-9._-]{3,60}$", message = "Username needs at least 3 letters, digits, dots, underscores or hyphens")
    private String adminUsername = "admin";

    @Email
    @Size(max = 120)
    private String adminEmail;

    /** Blank: a temporary password is generated and shown once. */
    private String adminPassword;

    /** The password typed a second time. The pages always send it; API clients may leave it out. */
    private String confirmPassword;

    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        return confirmPassword == null || confirmPassword.equals(adminPassword == null ? "" : adminPassword);
    }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    @AssertTrue(message = "Password must be 8 to 72 characters and contain letters and digits")
    public boolean isPasswordAcceptable() {
        return adminPassword == null || adminPassword.isBlank() || PasswordPolicy.isStrong(adminPassword);
    }

    public InstitutionType getType() { return type; }
    public void setType(InstitutionType type) { this.type = type; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getBoard() { return board; }
    public void setBoard(String board) { this.board = board; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getPincode() { return pincode; }
    public void setPincode(String pincode) { this.pincode = pincode; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAdminName() { return adminName; }
    public void setAdminName(String adminName) { this.adminName = adminName; }

    public String getAdminUsername() { return adminUsername; }
    public void setAdminUsername(String adminUsername) { this.adminUsername = adminUsername; }

    public String getAdminEmail() { return adminEmail; }
    public void setAdminEmail(String adminEmail) { this.adminEmail = adminEmail; }

    public String getAdminPassword() { return adminPassword; }
    public void setAdminPassword(String adminPassword) { this.adminPassword = adminPassword; }
}
