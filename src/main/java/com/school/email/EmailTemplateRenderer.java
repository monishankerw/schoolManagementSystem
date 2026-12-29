package com.school.email;

import org.springframework.web.util.HtmlUtils;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal, safe template engine: {{name}} inserts the HTML-escaped value, {{{name}}} inserts trusted HTML generated
 * by the application. Unknown placeholders become empty. Also wraps bodies in the common email layout and derives the
 * plain-text alternative.
 */
public final class EmailTemplateRenderer {

    private static final Pattern RAW = Pattern.compile("\\{\\{\\{\\s*([A-Za-z0-9_]+)\\s*}}}");
    private static final Pattern ESCAPED = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_]+)\\s*}}");

    private EmailTemplateRenderer() {
    }

    public static String render(String template, Map<String, String> vars) {
        if (template == null) {
            return "";
        }
        String out = replace(RAW, template, vars, false);
        return replace(ESCAPED, out, vars, true);
    }

    /** Subjects are plain text: placeholders are inserted unescaped and line breaks removed. */
    public static String renderSubject(String template, Map<String, String> vars) {
        String s = replace(RAW, template == null ? "" : template, vars, false);
        s = replace(ESCAPED, s, vars, false);
        s = s.replaceAll("[\\r\\n]+", " ").trim();
        return s.length() > 250 ? s.substring(0, 250) : s;
    }

    private static String replace(Pattern pattern, String template, Map<String, String> vars, boolean escape) {
        Matcher m = pattern.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String value = vars.getOrDefault(m.group(1), "");
            if (value == null) {
                value = "";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(escape ? HtmlUtils.htmlEscape(value) : value));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** Responsive, table-based layout with inline styles (what mail clients support). */
    public static String layout(String schoolName, String schoolAddress, String bodyHtml) {
        String name = HtmlUtils.htmlEscape(schoolName == null ? "School" : schoolName);
        String address = HtmlUtils.htmlEscape(schoolAddress == null ? "" : schoolAddress);
        return "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width\">"
                + "<title>" + name + "</title></head>"
                + "<body style=\"margin:0;padding:0;background:#f1f5f9;font-family:Segoe UI,Arial,sans-serif;color:#0f172a\">"
                + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"background:#f1f5f9;padding:24px 0\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"600\" cellspacing=\"0\" cellpadding=\"0\" style=\"max-width:600px;width:100%;background:#ffffff;border-radius:12px;overflow:hidden\">"
                + "<tr><td style=\"background:linear-gradient(120deg,#1e40af,#7c3aed);background-color:#1e40af;padding:22px 28px;color:#ffffff\">"
                + "<div style=\"font-size:20px;font-weight:700\">" + name + "</div>"
                + "</td></tr>"
                + "<tr><td style=\"padding:28px;font-size:15px;line-height:1.6\">" + bodyHtml + "</td></tr>"
                + "<tr><td style=\"padding:16px 28px;background:#f8fafc;color:#64748b;font-size:12px;line-height:1.5\">"
                + name + (address.isEmpty() ? "" : "<br>" + address)
                + "<br>This is an automated message. Please do not reply to this email.</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    /** Plain-text alternative for clients that do not render HTML. */
    public static String htmlToText(String html) {
        if (html == null) {
            return "";
        }
        String text = html.replaceAll("(?is)<(script|style|head)[^>]*>.*?</\\1>", "")
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|h[1-6]|tr|li|table)>", "\n")
                .replaceAll("(?i)<a [^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>", "$2 ($1)")
                .replaceAll("(?i)</t[dh]>", "  ")
                .replaceAll("<[^>]+>", "");
        text = HtmlUtils.htmlUnescape(text);
        return text.replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").trim();
    }

    // ---------- Building blocks for trusted HTML variables ----------

    public static String detailsTable(Map<String, String> rows) {
        StringBuilder sb = new StringBuilder("<table role=\"presentation\" cellspacing=\"0\" cellpadding=\"0\" "
                + "style=\"width:100%;border-collapse:collapse;margin:16px 0;font-size:14px\">");
        rows.forEach((k, v) -> sb.append("<tr><td style=\"padding:8px 10px;border-bottom:1px solid #e2e8f0;color:#64748b;width:42%\">")
                .append(HtmlUtils.htmlEscape(k)).append("</td><td style=\"padding:8px 10px;border-bottom:1px solid #e2e8f0;font-weight:600\">")
                .append(HtmlUtils.htmlEscape(v == null ? "-" : v)).append("</td></tr>"));
        return sb.append("</table>").toString();
    }

    public static String button(String label, String url) {
        return "<p style=\"margin:22px 0\"><a href=\"" + HtmlUtils.htmlEscape(url) + "\" style=\"background:#2563eb;"
                + "color:#ffffff;text-decoration:none;padding:12px 22px;border-radius:8px;font-weight:600;"
                + "display:inline-block\">" + HtmlUtils.htmlEscape(label) + "</a></p>";
    }

    /** Escapes user text and keeps its line breaks. */
    public static String paragraphs(String text) {
        return text == null ? "" : HtmlUtils.htmlEscape(text).replace("\r\n", "\n").replace("\n", "<br>");
    }
}
