package com.school.dto;

import com.school.utility.JsonUtils;

import java.util.List;

/** The images every page uses right now (uploaded ones, or the bundled defaults). Immutable. */
public final class BrandingView {

    private final String logoUrl;
    private final String faviconUrl;
    private final String studentPlaceholderUrl;
    private final List<String> loginBackgrounds;
    private final List<String> dashboardBackgrounds;
    private final int rotationSeconds;
    private final String themeCss;
    private final String footerText;

    public BrandingView(String logoUrl, String faviconUrl, String studentPlaceholderUrl, List<String> loginBackgrounds,
                        List<String> dashboardBackgrounds, int rotationSeconds, String themeCss, String footerText) {
        this.themeCss = themeCss;
        this.footerText = footerText;
        this.logoUrl = logoUrl;
        this.faviconUrl = faviconUrl;
        this.studentPlaceholderUrl = studentPlaceholderUrl;
        this.loginBackgrounds = List.copyOf(loginBackgrounds);
        this.dashboardBackgrounds = List.copyOf(dashboardBackgrounds);
        this.rotationSeconds = rotationSeconds;
    }

    /** Rules for a style element; made only of checked colour values (see ThemeCss). */
    public String getThemeCss() {
        return themeCss;
    }

    /** Null when the school wrote none. */
    public String getFooterText() {
        return footerText;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public String getFaviconUrl() {
        return faviconUrl;
    }

    public String getStudentPlaceholderUrl() {
        return studentPlaceholderUrl;
    }

    public List<String> getLoginBackgrounds() {
        return loginBackgrounds;
    }

    public List<String> getDashboardBackgrounds() {
        return dashboardBackgrounds;
    }

    public int getRotationSeconds() {
        return rotationSeconds;
    }

    public String getFirstLoginBackground() {
        return loginBackgrounds.get(0);
    }

    public String getFirstDashboardBackground() {
        return dashboardBackgrounds.get(0);
    }

    /** JSON arrays for data attributes read by app.js (script-safe escaping). */
    public String getLoginBackgroundsJson() {
        return JsonUtils.toJson(loginBackgrounds);
    }

    public String getDashboardBackgroundsJson() {
        return JsonUtils.toJson(dashboardBackgrounds);
    }
}
