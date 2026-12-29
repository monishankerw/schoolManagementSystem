package com.school.dto;

import com.school.entity.enums.InstitutionType;
import com.school.entity.enums.*;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

public class SchoolForm {

    /** Null leaves the type as it is. */
    private InstitutionType type;

    @NotBlank(message = "Name is required")
    @Size(max = 150)
    private String name;

    @Size(max = 40)
    private String board;

    @Size(max = 50)
    private String affiliationNo;

    @Size(max = 255)
    private String address;

    @Size(max = 80)
    private String city;

    @Size(max = 80)
    private String state;

    @Pattern(regexp = "^$|^[1-9][0-9]{5}$", message = "Enter a valid 6-digit PIN code")
    private String pincode;

    @Pattern(regexp = "^$|^[0-9+\\- ]{8,20}$", message = "Enter a valid phone number")
    private String phone;

    @Email
    @Size(max = 120)
    private String email;

    @Size(max = 150)
    private String website;

    @Size(max = 120)
    private String principalName;

    @Pattern(regexp = "^$|^(https://|/).{1,250}$", message = "Logo must be an https:// URL or a path starting with /")
    private String logoUrl;

    public static SchoolForm of(com.school.entity.School s) {
        SchoolForm f = new SchoolForm();
        if (s != null) {
            org.springframework.beans.BeanUtils.copyProperties(s, f);
        }
        return f;
    }

    public InstitutionType getType() {
        return type;
    }

    public void setType(InstitutionType type) {
        this.type = type;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getBoard() {
        return board;
    }

    public void setBoard(String board) {
        this.board = board;
    }

    public String getAffiliationNo() {
        return affiliationNo;
    }

    public void setAffiliationNo(String affiliationNo) {
        this.affiliationNo = affiliationNo;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getPincode() {
        return pincode;
    }

    public void setPincode(String pincode) {
        this.pincode = pincode;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getWebsite() {
        return website;
    }

    public void setWebsite(String website) {
        this.website = website;
    }

    public String getPrincipalName() {
        return principalName;
    }

    public void setPrincipalName(String principalName) {
        this.principalName = principalName;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public void setLogoUrl(String logoUrl) {
        this.logoUrl = logoUrl;
    }
}
