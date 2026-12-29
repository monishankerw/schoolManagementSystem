package com.school.email;

import com.school.service.SchoolContext;
import com.school.config.AppProperties;
import com.school.dto.FeeDueView;
import com.school.entity.Employee;
import com.school.entity.Exam;
import com.school.entity.FeePayment;
import com.school.entity.FeeReceipt;
import com.school.entity.Notice;
import com.school.entity.Parent;
import com.school.entity.Result;
import com.school.entity.SalaryPayment;
import com.school.entity.Student;
import com.school.entity.User;
import com.school.entity.enums.EmailTemplateType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns business events into outbox emails. Every method joins the caller's transaction (MANDATORY), so the email is
 * committed together with the event. Event ids make each email idempotent (e.g. a receipt is emailed once).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class EmailEvents {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final EmailOutboxService outbox;
    private final AppProperties properties;
    private final SchoolContext schoolContext;

    public EmailEvents(EmailOutboxService outbox, AppProperties properties, SchoolContext schoolContext) {
        this.schoolContext = schoolContext;
        this.outbox = outbox;
        this.properties = properties;
    }

    public void admissionConfirmed(Student s) {
        Parent p = s.getParent();
        Map<String, String> rows = new LinkedHashMap<>();
        rows.put("Student", s.getFullName());
        rows.put("Admission number", s.getAdmissionNo());
        rows.put("Class/Course", s.getSection().getDisplayName());
        rows.put("Roll number", s.getRollNumber() == null ? "-" : s.getRollNumber().toString());
        rows.put("Admission date", date(s.getAdmissionDate()));
        outbox.enqueue(EmailRequest.of("ADMISSION:" + s.getId(), EmailTemplateType.ADMISSION_CONFIRMATION,
                        parentEmail(p), parentName(p))
                .var("studentName", s.getFullName()).var("admissionNo", s.getAdmissionNo())
                .var("className", s.getSection().getDisplayName()).var("admissionDate", date(s.getAdmissionDate()))
                .var("detailsTable", EmailTemplateRenderer.detailsTable(rows))
                .var("portalButton", properties.getRegistration().isEnabled()
                        ? EmailTemplateRenderer.button("Create parent portal login", url("/register"))
                        : EmailTemplateRenderer.button("Open the parent portal", url("/login")))
                .related("Student", s.getId()));
    }

    public void studentAbsent(Student s, LocalDate date) {
        Parent p = s.getParent();
        outbox.enqueue(EmailRequest.of("ATTENDANCE_ABSENT:" + s.getId() + ":" + date, EmailTemplateType.ATTENDANCE_ABSENT,
                        parentEmail(p), parentName(p))
                .var("studentName", s.getFullName()).var("className", s.getSection().getDisplayName())
                .var("date", date(date))
                .var("portalButton", EmailTemplateRenderer.button("View attendance", url("/portal/attendance")))
                .related("Student", s.getId()));
    }

    public void feePaymentReceived(Student s, FeeReceipt receipt) {
        FeePayment pay = receipt.getPayment();
        Parent p = s.getParent();
        Map<String, String> rows = new LinkedHashMap<>();
        rows.put("Receipt number", receipt.getReceiptNo());
        rows.put("Student", s.getFullName() + " (" + s.getAdmissionNo() + ")");
        rows.put("Fee", pay.getFeeStructure().getFeeType().name());
        rows.put("Amount", "Rs. " + money(pay.getAmount()));
        rows.put("Payment date", date(pay.getPaymentDate()));
        rows.put("Mode", pay.getPaymentMode().name() + (pay.getTransactionRef() != null ? " (" + pay.getTransactionRef() + ")" : ""));
        outbox.enqueue(EmailRequest.of("FEE_RECEIPT:" + pay.getId(), EmailTemplateType.FEE_RECEIPT, parentEmail(p), parentName(p))
                .var("studentName", s.getFullName()).var("receiptNo", receipt.getReceiptNo())
                .var("amount", money(pay.getAmount())).var("feeType", pay.getFeeStructure().getFeeType().name())
                .var("paymentDate", date(pay.getPaymentDate())).var("paymentMode", pay.getPaymentMode().name())
                .var("detailsTable", EmailTemplateRenderer.detailsTable(rows))
                .attachGenerated(receipt.getReceiptNo() + ".pdf", AttachmentRenderer.FEE_RECEIPT, receipt.getId().toString())
                .related("FeePayment", pay.getId()));
    }

    /** One reminder per student per day at most (event id includes the date). */
    public boolean feeReminder(Student s, List<FeeDueView> dues) {
        Parent p = s.getParent();
        Map<String, String> rows = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (FeeDueView d : dues) {
            if (d.getBalance().signum() > 0) {
                rows.put(d.getFeeStructure().getFeeType().name() + " (due " + date(d.getFeeStructure().getDueDate()) + ")",
                        "Rs. " + money(d.getBalance()));
                total = total.add(d.getBalance());
            }
        }
        if (total.signum() == 0) {
            return false;
        }
        rows.put("Total pending", "Rs. " + money(total));
        return outbox.enqueue(EmailRequest.of("FEE_REMINDER:" + s.getId() + ":" + LocalDate.now(), EmailTemplateType.FEE_REMINDER,
                        parentEmail(p), parentName(p))
                .var("studentName", s.getFullName()).var("className", s.getSection().getDisplayName())
                .var("balance", money(total)).var("duesTable", EmailTemplateRenderer.detailsTable(rows))
                .related("Student", s.getId())).isPresent();
    }

    public void examScheduled(Exam exam, List<Student> students) {
        for (Student s : students) {
            Parent p = s.getParent();
            outbox.enqueue(EmailRequest.of("EXAM_SCHEDULED:" + exam.getId() + ":" + s.getId(), EmailTemplateType.EXAM_SCHEDULED,
                            parentEmail(p), parentName(p))
                    .var("studentName", s.getFullName()).var("examName", exam.getName())
                    .var("className", exam.getSchoolClass().getName())
                    .var("startDate", date(exam.getStartDate())).var("endDate", date(exam.getEndDate()))
                    .related("Exam", exam.getId()));
        }
    }

    public void reportCardPublished(Exam exam, Student s, Result r) {
        Parent p = s.getParent();
        Map<String, String> rows = new LinkedHashMap<>();
        rows.put("Student", s.getFullName());
        rows.put("Examination", exam.getName());
        rows.put("Percentage", r.getPercentage().toPlainString() + "%");
        rows.put("Grade", r.getGrade());
        rows.put("Rank", r.getClassRank() == null ? "-" : r.getClassRank().toString());
        rows.put("Result", r.getStatus().name());
        outbox.enqueue(EmailRequest.of("REPORT_CARD:" + exam.getId() + ":" + s.getId(), EmailTemplateType.REPORT_CARD,
                        parentEmail(p), parentName(p))
                .var("studentName", s.getFullName()).var("examName", exam.getName())
                .var("percentage", r.getPercentage().toPlainString()).var("grade", r.getGrade())
                .var("rank", r.getClassRank()).var("result", r.getStatus().name())
                .var("detailsTable", EmailTemplateRenderer.detailsTable(rows))
                .var("portalButton", EmailTemplateRenderer.button("View results", url("/portal/results")))
                .attachGenerated("report-card-" + s.getAdmissionNo() + ".pdf", AttachmentRenderer.REPORT_CARD,
                        exam.getId() + ":" + s.getId())
                .related("Exam", exam.getId()));
    }

    /** Event id includes the payment reference, so re-paying a cancelled month emails the new slip. */
    public void salarySlip(SalaryPayment pay, Employee e) {
        Map<String, String> rows = new LinkedHashMap<>();
        rows.put("Employee", e.getFullName() + " (" + e.getEmployeeCode() + ")");
        rows.put("Month", pay.getSalaryMonth());
        rows.put("Gross", "Rs. " + money(pay.getGrossAmount()));
        rows.put("Deductions", "Rs. " + money(pay.getDeductions()));
        rows.put("Net pay", "Rs. " + money(pay.getNetAmount()));
        rows.put("Paid on", date(pay.getPaymentDate()));
        outbox.enqueue(EmailRequest.of("SALARY_SLIP:" + pay.getId() + ":" + pay.getPaymentReference(), EmailTemplateType.SALARY_SLIP,
                        e.getEmail() != null ? e.getEmail() : (e.getUser() != null ? e.getUser().getEmail() : null), e.getFullName())
                .var("month", pay.getSalaryMonth()).var("netAmount", money(pay.getNetAmount()))
                .var("paymentDate", date(pay.getPaymentDate()))
                .var("detailsTable", EmailTemplateRenderer.detailsTable(rows))
                .attachGenerated("salary-slip-" + e.getEmployeeCode() + "-" + pay.getSalaryMonth() + ".pdf",
                        AttachmentRenderer.SALARY_SLIP, pay.getId().toString())
                .related("SalaryPayment", pay.getId()));
    }

    public int announcement(Notice notice, List<User> recipients) {
        int queued = 0;
        for (User u : recipients) {
            if (outbox.enqueue(EmailRequest.of("NOTICE:" + notice.getId() + ":" + u.getId(), EmailTemplateType.ANNOUNCEMENT,
                            u.getEmail(), u.getFullName())
                    .var("title", notice.getTitle()).var("publishDate", date(notice.getPublishDate()))
                    .var("contentHtml", EmailTemplateRenderer.paragraphs(notice.getContent()))
                    .var("portalButton", EmailTemplateRenderer.button("Open notice board", url("/notices/" + notice.getId())))
                    .related("Notice", notice.getId())).isPresent()) {
                queued++;
            }
        }
        return queued;
    }

    public void passwordReset(User u, String rawToken, long tokenId, int minutes) {
        outbox.enqueue(EmailRequest.of("PASSWORD_RESET:" + tokenId, EmailTemplateType.PASSWORD_RESET, u.getEmail(), u.getFullName())
                .var("username", u.getUsername()).var("expiresInMinutes", minutes)
                .var("resetButton", EmailTemplateRenderer.button("Reset password", url("/reset-password?token=" + rawToken)))
                .related("User", u.getId()));
    }

    public void accountActivation(User u, String address, String rawToken, long tokenId, int hours) {
        outbox.enqueue(EmailRequest.of("ACTIVATION:" + tokenId, EmailTemplateType.ACCOUNT_ACTIVATION, address, u.getFullName())
                .var("username", u.getUsername()).var("expiresInHours", hours)
                .var("schoolCode", schoolContext.currentSchool().getCode())
                .var("activateButton", EmailTemplateRenderer.button("Choose your password", url("/reset-password?token=" + rawToken)))
                .related("User", u.getId()));
    }

    public void otp(User u, String code, long otpId, int minutes) {
        outbox.enqueue(EmailRequest.of("OTP:" + otpId, EmailTemplateType.OTP_VERIFICATION, u.getEmail(), u.getFullName())
                .var("otp", code).var("expiresInMinutes", minutes)
                .related("User", u.getId()));
    }

    // ---------- helpers ----------

    private String url(String path) {
        String base = properties.getBaseUrl() == null ? "" : properties.getBaseUrl().replaceAll("/+$", "");
        // The code opens the right school's sign-in page.
        return base + path + (path.contains("?") ? "&" : "?") + "school=" + schoolContext.currentSchool().getCode();
    }

    private static String parentEmail(Parent p) {
        if (p == null) {
            return null;
        }
        if (StringUtils.hasText(p.getEmail())) {
            return p.getEmail();
        }
        return p.getUser() != null ? p.getUser().getEmail() : null;
    }

    private static String parentName(Parent p) {
        return p == null ? null : p.getDisplayName();
    }

    static String date(LocalDate d) {
        return d == null ? "-" : d.format(DATE);
    }

    static String money(BigDecimal amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return nf.format(amount == null ? BigDecimal.ZERO : amount.setScale(2, RoundingMode.HALF_UP));
    }
}
