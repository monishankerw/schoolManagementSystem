package com.school.entity.enums;

import java.util.List;

/**
 * Built-in email templates. Bodies are HTML fragments placed inside the common email layout.
 * {{name}} inserts an HTML-escaped value; {{{name}}} inserts trusted HTML produced by the application
 * (tables, buttons). Schools can override subject/body per template from the template management page.
 */
public enum EmailTemplateType {

    ADMISSION_CONFIRMATION("Student admission confirmation", "Parent",
            "Admission confirmed: {{studentName}} ({{admissionNo}})",
            "<p>Dear {{recipientName}},</p>"
                    + "<p>We are delighted to confirm the admission of <strong>{{studentName}}</strong> to "
                    + "<strong>{{className}}</strong> at {{schoolName}}.</p>"
                    + "{{{detailsTable}}}"
                    + "<p>Please keep the admission number for all future communication. With a parent portal login you can "
                    + "follow attendance, results and fees.</p>{{{portalButton}}}",
            List.of("recipientName", "studentName", "admissionNo", "className", "admissionDate", "schoolName")),

    ATTENDANCE_ABSENT("Parent attendance notification", "Parent",
            "{{studentName}} was absent on {{date}}",
            "<p>Dear {{recipientName}},</p>"
                    + "<p>This is to inform you that <strong>{{studentName}}</strong> ({{className}}) was marked "
                    + "<strong>absent</strong> on <strong>{{date}}</strong>.</p>"
                    + "<p>If this is unexpected, please contact the class teacher. Regular attendance helps your child "
                    + "keep up with lessons.</p>{{{portalButton}}}",
            List.of("recipientName", "studentName", "className", "date", "schoolName")),

    FEE_RECEIPT("Fee payment receipt", "Parent",
            "Fee receipt {{receiptNo}} - {{studentName}}",
            "<p>Dear {{recipientName}},</p>"
                    + "<p>Thank you. We have received a payment of <strong>Rs. {{amount}}</strong> towards "
                    + "<strong>{{feeType}}</strong> for {{studentName}}.</p>"
                    + "{{{detailsTable}}}"
                    + "<p>The official receipt is attached as a PDF.</p>",
            List.of("recipientName", "studentName", "receiptNo", "amount", "feeType", "paymentDate", "paymentMode", "schoolName")),

    FEE_REMINDER("Pending fee reminder", "Parent",
            "Fee reminder: Rs. {{balance}} pending for {{studentName}}",
            "<p>Dear {{recipientName}},</p>"
                    + "<p>Our records show the following fees pending for <strong>{{studentName}}</strong> "
                    + "({{className}}):</p>"
                    + "{{{duesTable}}}"
                    + "<p>Kindly clear the dues at the office at the earliest. Please ignore this message if you "
                    + "have already paid.</p>",
            List.of("recipientName", "studentName", "className", "balance", "schoolName")),

    EXAM_SCHEDULED("Exam notification", "Parent",
            "{{examName}} for {{className}}: {{startDate}} to {{endDate}}",
            "<p>Dear {{recipientName}},</p>"
                    + "<p>The <strong>{{examName}}</strong> for <strong>{{className}}</strong> is scheduled from "
                    + "<strong>{{startDate}}</strong> to <strong>{{endDate}}</strong>.</p>"
                    + "<p>Please ensure that {{studentName}} prepares well and attends on all exam days.</p>",
            List.of("recipientName", "studentName", "examName", "className", "startDate", "endDate", "schoolName")),

    REPORT_CARD("Student report card", "Parent",
            "Report card: {{studentName}} - {{examName}}",
            "<p>Dear {{recipientName}},</p>"
                    + "<p>The results of <strong>{{examName}}</strong> have been published.</p>"
                    + "{{{detailsTable}}}"
                    + "<p>The detailed report card is attached as a PDF.</p>{{{portalButton}}}",
            List.of("recipientName", "studentName", "examName", "percentage", "grade", "rank", "result", "schoolName")),

    PASSWORD_RESET("Forgot password", "User",
            "Reset your {{schoolName}} password",
            "<p>Hello {{recipientName}},</p>"
                    + "<p>We received a request to reset the password of your account <strong>{{username}}</strong>.</p>"
                    + "{{{resetButton}}}"
                    + "<p>This link expires in <strong>{{expiresInMinutes}} minutes</strong> and can be used once.</p>"
                    + "<p>If you did not request this, you can ignore this email; your password will not change.</p>",
            List.of("recipientName", "username", "expiresInMinutes", "schoolName")),

    ACCOUNT_ACTIVATION("New account", "User",
            "Your {{schoolName}} account",
            "<p>Hello {{recipientName}},</p>"
                    + "<p>An account was created for you at <strong>{{schoolName}}</strong>. Your username is "
                    + "<strong>{{username}}</strong>.</p>"
                    + "{{{activateButton}}}"
                    + "<p>This link expires in <strong>{{expiresInHours}} hours</strong> and can be used once. After that, use "
                    + "<em>Forgot password</em> on the sign-in page.</p>",
            List.of("recipientName", "username", "schoolCode", "expiresInHours", "schoolName")),

    OTP_VERIFICATION("OTP verification", "User",
            "Your {{schoolName}} code",
            "<p>Hello {{recipientName}},</p>"
                    + "<p>Your one-time verification code is:</p>"
                    + "<p style=\"font-size:28px;font-weight:bold;letter-spacing:6px;margin:16px 0\">{{otp}}</p>"
                    + "<p>It expires in <strong>{{expiresInMinutes}} minutes</strong>. Never share this code with anyone; "
                    + "school staff will never ask for it.</p>",
            List.of("recipientName", "otp", "expiresInMinutes", "schoolName")),

    SALARY_SLIP("Staff salary slip", "Employee",
            "Salary slip for {{month}}",
            "<p>Dear {{recipientName}},</p>"
                    + "<p>Your salary for <strong>{{month}}</strong> has been credited.</p>"
                    + "{{{detailsTable}}}"
                    + "<p>Your salary slip is attached as a PDF.</p>",
            List.of("recipientName", "month", "netAmount", "paymentDate", "schoolName")),

    ANNOUNCEMENT("Announcement", "Users in the notice audience",
            "{{title}}",
            "<p>Dear {{recipientName}},</p>"
                    + "<h2 style=\"font-size:18px;margin:16px 0 8px\">{{title}}</h2>"
                    + "<div>{{{contentHtml}}}</div>"
                    + "<p style=\"color:#64748b;font-size:13px\">Published on {{publishDate}}</p>{{{portalButton}}}",
            List.of("recipientName", "title", "publishDate", "schoolName")),

    GENERAL("Simple message", "Any recipient",
            "{{subject}}",
            "<div>{{{messageHtml}}}</div>",
            List.of("subject", "schoolName")),

    TEST_EMAIL("Test email", "Owner",
            "Test email from {{schoolName}}",
            "<p>This is a test email sent from the <strong>{{schoolName}}</strong> school management system.</p>"
                    + "<p>If you can read this, email delivery through <strong>{{provider}}</strong> is working.</p>",
            List.of("provider", "schoolName"));

    private final String label;
    private final String recipients;
    private final String defaultSubject;
    private final String defaultHtml;
    private final List<String> variables;

    EmailTemplateType(String label, String recipients, String defaultSubject, String defaultHtml, List<String> variables) {
        this.label = label;
        this.recipients = recipients;
        this.defaultSubject = defaultSubject;
        this.defaultHtml = defaultHtml;
        this.variables = variables;
    }

    public String getLabel() {
        return label;
    }

    public String getRecipients() {
        return recipients;
    }

    public String getDefaultSubject() {
        return defaultSubject;
    }

    public String getDefaultHtml() {
        return defaultHtml;
    }

    public List<String> getVariables() {
        return variables;
    }

    /** The email contains a code or link that opens an account: its text must not be logged, shown or kept. */
    public boolean isSecret() {
        return this == PASSWORD_RESET || this == OTP_VERIFICATION || this == ACCOUNT_ACTIVATION;
    }

    /** Security emails cannot be switched off. */
    public boolean isMandatory() {
        return isSecret() || this == TEST_EMAIL || this == GENERAL;
    }
}
