package com.school.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Look of the school. An empty colour goes back to the built-in one. */
public class ThemeForm {

    private static final String COLOR = "^$|^#[0-9a-fA-F]{6}$";

    @Pattern(regexp = COLOR, message = "Primary colour must look like #1a2b3c")
    private String primaryColor;

    @Pattern(regexp = COLOR, message = "Secondary colour must look like #1a2b3c")
    private String secondaryColor;

    @Pattern(regexp = COLOR, message = "Page background colour must look like #1a2b3c")
    private String backgroundColor;

    @Pattern(regexp = COLOR, message = "Sidebar colour must look like #1a2b3c")
    private String sidebarColor;

    @Pattern(regexp = COLOR, message = "Header colour must look like #1a2b3c")
    private String headerColor;

    @Pattern(regexp = COLOR, message = "Button colour must look like #1a2b3c")
    private String buttonColor;

    @Size(max = 300, message = "The footer can have at most 300 characters")
    private String footerText;

    public String getPrimaryColor() {
        return primaryColor;
    }

    public void setPrimaryColor(String primaryColor) {
        this.primaryColor = primaryColor;
    }

    public String getSecondaryColor() {
        return secondaryColor;
    }

    public void setSecondaryColor(String secondaryColor) {
        this.secondaryColor = secondaryColor;
    }

    public String getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(String backgroundColor) {
        this.backgroundColor = backgroundColor;
    }

    public String getSidebarColor() {
        return sidebarColor;
    }

    public void setSidebarColor(String sidebarColor) {
        this.sidebarColor = sidebarColor;
    }

    public String getHeaderColor() {
        return headerColor;
    }

    public void setHeaderColor(String headerColor) {
        this.headerColor = headerColor;
    }

    public String getButtonColor() {
        return buttonColor;
    }

    public void setButtonColor(String buttonColor) {
        this.buttonColor = buttonColor;
    }

    public String getFooterText() {
        return footerText;
    }

    public void setFooterText(String footerText) {
        this.footerText = footerText;
    }
}
