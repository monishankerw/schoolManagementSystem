package com.school.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Contact details people may change themselves. */
public class ProfileForm {

    @Email(message = "Enter a valid email address")
    @Size(max = 120)
    private String email;

    @Pattern(regexp = "^$|^[0-9+\\- ]{8,20}$", message = "Enter a valid phone number")
    private String phone;

    /** Needed to change the email address, because codes and password links are sent there. */
    @Size(max = 72)
    private String currentPassword;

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

    public String getCurrentPassword() {
        return currentPassword;
    }

    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = currentPassword;
    }
}
