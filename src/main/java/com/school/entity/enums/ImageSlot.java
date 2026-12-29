package com.school.entity.enums;

/**
 * Every replaceable image in the application. Multi-image slots rotate automatically; single slots show the most
 * recently uploaded active image. When a slot has no upload the bundled default file is used.
 */
public enum ImageSlot {
    LOGIN_BACKGROUND(true, true, "/images/campus-photo.webp", "Login & registration page background"),
    DASHBOARD_BACKGROUND(true, true, "/images/campus-photo.webp", "Dashboard and portal banner background"),
    LOGO(false, true, "/images/logo.svg", "Logo (sidebar, login, receipts)"),
    FAVICON(false, true, "/images/favicon.svg", "Browser tab icon"),
    STUDENT_PLACEHOLDER(false, true, "/images/student-placeholder.svg", "Photo shown for students without a photo"),
    STUDENT_PHOTO(false, false, null, "Individual student photo"),
    USER_PHOTO(false, false, null, "Profile photo");

    private final boolean multiple;
    private final boolean branding;
    private final String defaultPath;
    private final String description;

    ImageSlot(boolean multiple, boolean branding, String defaultPath, String description) {
        this.multiple = multiple;
        this.branding = branding;
        this.defaultPath = defaultPath;
        this.description = description;
    }

    /** True when several images can be active at once (they rotate). */
    public boolean isMultiple() {
        return multiple;
    }

    /** Branding images are public (needed on the login page); student photos require a signed-in user. */
    public boolean isBranding() {
        return branding;
    }

    public String getDefaultPath() {
        return defaultPath;
    }

    public String getDescription() {
        return description;
    }
}
