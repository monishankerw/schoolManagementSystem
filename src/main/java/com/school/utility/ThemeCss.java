package com.school.utility;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Turns the few colours a school picks into the CSS variables of app.css, with darker shades and readable text worked
 * out here. Used for the pages and for the preview, so both always look the same. Only #rrggbb values get into the CSS.
 */
public final class ThemeCss {

    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    /** More specific than the built-in [data-place] themes. */
    private static final String ROOT = "html[data-bs-theme][data-place]";
    private static final String LIGHT = "html[data-bs-theme=\"light\"][data-place]";

    private ThemeCss() {
    }

    public static boolean isColor(String value) {
        return value != null && HEX.matcher(value).matches();
    }

    /** Colours that are null (or not a colour) keep the built-in look. Empty when nothing is chosen. */
    public static String of(String primary, String secondary, String page, String sidebar, String header, String button) {
        StringBuilder vars = new StringBuilder();
        StringBuilder rules = new StringBuilder();
        if (isColor(primary)) {
            vars.append("--ss-primary:").append(hex(primary)).append(";--ss-primary-dark:").append(mix(primary, 0, .30))
                    .append(";--bs-primary-rgb:").append(rgb(primary)).append(shades(primary))
                    .append(";--ss-depth:").append(rgb(mix(primary, 0, .30))).append(";--ss-shade:").append(rgb(mix(primary, 0, .65)))
                    .append(";--ss-tint:").append(rgb(mix(primary, 0, .30))).append(';');
            rules.append(ROOT).append(" .btn-primary{").append(buttonText(primary)).append('}')
                    .append(ROOT).append(" .ss-nav .nav-link.active{color:").append(textOn(primary)).append('}');
        }
        if (isColor(secondary)) {
            vars.append("--ss-accent:").append(hex(secondary)).append(";--ss-accent-2:").append(hex(secondary)).append(';');
        }
        if (isColor(page)) {
            vars.append("--ss-page:").append(hex(page)).append(";--ss-glow-1:").append(hex(page)).append(";--ss-glow-2:")
                    .append(hex(page)).append(';');
        }
        if (isColor(sidebar)) {
            boolean dark = "#ffffff".equals(textOn(sidebar));
            vars.append("--ss-sidebar-bg:").append(hex(sidebar)).append(";--ss-sidebar-end:").append(mix(sidebar, 0, dark ? .40 : .08))
                    .append(";--ss-sidebar-fg:").append(dark ? "#e2e8f0" : "#1e293b")
                    .append(";--ss-sidebar-muted:").append(dark ? mix(sidebar, 255, .65) : mix(sidebar, 0, .65))
                    .append(";--ss-sidebar-active:").append(dark ? "rgba(255,255,255,.10)" : "rgba(0,0,0,.08)").append(';');
            if (!dark) {
                rules.append(ROOT).append(" .ss-brand,").append(ROOT).append(" .ss-nav .nav-link:not(.active):hover{color:#0f172a}");
            }
        }
        if (isColor(header)) {
            String text = textOn(header);
            rules.append(LIGHT).append(" .ss-navbar{background:").append(hex(header)).append(";color:").append(text)
                    .append(";border-color:").append(mix(header, 0, .10)).append('}')
                    .append(LIGHT).append(" .ss-navbar .ss-icon-btn,").append(LIGHT).append(" .ss-navbar .dropdown>.btn .text-secondary{color:")
                    .append(text).append("!important}");
        }
        if (isColor(button)) {
            rules.append(ROOT).append(" .btn-primary{--bs-btn-bg:").append(hex(button)).append(";--bs-btn-disabled-bg:").append(hex(button))
                    .append(shades(button)).append(';').append(buttonText(button)).append('}');
        }
        return (vars.isEmpty() ? "" : ROOT + "{" + vars + "}") + rules;
    }

    private static String shades(String c) {
        return ";--ss-hover:" + mix(c, 0, .10) + ";--ss-pressed:" + mix(c, 0, .18) + ";--ss-edge:" + mix(c, 0, .35);
    }

    private static String buttonText(String c) {
        String t = textOn(c);
        return "--bs-btn-color:" + t + ";--bs-btn-hover-color:" + t + ";--bs-btn-active-color:" + t + ";--bs-btn-disabled-color:" + t;
    }

    /** White or near-black, whichever has the higher WCAG contrast on this background. */
    static String textOn(String background) {
        double l = luminance(background);
        double white = 1.05 / (l + .05);
        double dark = (l + .05) / (luminance("#0f172a") + .05);
        return white >= dark ? "#ffffff" : "#0f172a";
    }

    private static double luminance(String c) {
        double[] weights = {.2126, .7152, .0722};
        double sum = 0;
        for (int i = 0; i < 3; i++) {
            double v = channel(c, i) / 255.0;
            sum += weights[i] * (v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4));
        }
        return sum;
    }

    private static int channel(String c, int i) {
        return Integer.parseInt(c.substring(1 + 2 * i, 3 + 2 * i), 16);
    }

    private static String hex(String c) {
        return c.toLowerCase(Locale.ROOT);
    }

    private static String rgb(String c) {
        return channel(c, 0) + "," + channel(c, 1) + "," + channel(c, 2);
    }

    /** Moves every channel towards 0 (black) or 255 (white). */
    private static String mix(String c, int target, double share) {
        StringBuilder sb = new StringBuilder("#");
        for (int i = 0; i < 3; i++) {
            sb.append(String.format("%02x", (int) Math.round(channel(c, i) * (1 - share) + target * share)));
        }
        return sb.toString();
    }
}
