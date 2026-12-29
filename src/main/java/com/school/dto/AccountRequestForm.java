package com.school.dto;

import com.school.entity.enums.Gender;
import com.school.security.PasswordPolicy;
import com.school.service.LoginAccountService.PersonType;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Public form: a person asks for an account, the owner decides. */
public class AccountRequestForm {

    @NotNull(message = "Choose student, parent or employee")
    private PersonType personType = PersonType.STUDENT;

    @NotBlank(message = "First name is required")
    @Size(max = 60)
    private String firstName;

    @Size(max = 60)
    private String lastName;

    @NotBlank(message = "Mobile number is required")
    @Pattern(regexp = "^$|^[6-9][0-9]{9}$", message = "Enter a valid 10-digit mobile number")
    private String phone;

    @Email
    @Size(max = 120)
    private String email;

    /** Student: own number. Parent: the child's. */
    @Size(max = 30)
    private String admissionNo;

    @Past(message = "Date of birth must be in the past")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;

    private Gender gender;

    @Size(max = 80)
    private String designation;

    @NotBlank(message = "Choose a username")
    @Pattern(regexp = "^$|^[A-Za-z0-9._-]{3,60}$", message = "Username needs at least 3 letters, digits, dots, underscores or hyphens")
    private String username;

    @NotBlank(message = "Choose a password")
    private String password;

    private String confirmPassword;

    @AssertTrue(message = "Admission number is required")
    public boolean isAdmissionNoGiven() {
        return personType == PersonType.EMPLOYEE || hasText(admissionNo);
    }

    @AssertTrue(message = "Date of birth is required")
    public boolean isDateOfBirthGiven() {
        return personType != PersonType.STUDENT || dateOfBirth != null;
    }

    @AssertTrue(message = "Gender is required")
    public boolean isGenderGiven() {
        return personType != PersonType.EMPLOYEE || gender != null;
    }

    @AssertTrue(message = "Your job at the school is required")
    public boolean isDesignationGiven() {
        return personType != PersonType.EMPLOYEE || hasText(designation);
    }

    @AssertTrue(message = "Password must be 8 to 72 characters and contain letters and digits")
    public boolean isPasswordStrong() {
        return !hasText(password) || PasswordPolicy.isStrong(password);
    }

    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        return !hasText(password) || password.equals(confirmPassword);
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    public PersonType getPersonType() { return personType; }
    public void setPersonType(PersonType personType) { this.personType = personType; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAdmissionNo() { return admissionNo; }
    public void setAdmissionNo(String admissionNo) { this.admissionNo = admissionNo; }

    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    public Gender getGender() { return gender; }
    public void setGender(Gender gender) { this.gender = gender; }

    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
}
