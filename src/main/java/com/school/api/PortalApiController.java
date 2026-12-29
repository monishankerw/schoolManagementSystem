package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.security.SecurityUser;
import com.school.service.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

/** Student and parent portal. Every call checks that the student is the caller, or a child of the caller. */
@RestController
@RequestMapping("/api/portal/children")
@PreAuthorize("hasAnyRole('STUDENT','PARENT')")
public class PortalApiController {

    private final PortalAccessService access;
    private final StudentAttendanceService attendance;
    private final ExamService exams;
    private final ReportCardPdfService reportCards;
    private final FeeService fees;
    private final FeeReceiptPdfService receipts;
    private final TimetableService timetable;
    private final LibraryService library;

    public PortalApiController(PortalAccessService access, StudentAttendanceService attendance, ExamService exams, ReportCardPdfService reportCards, FeeService fees, FeeReceiptPdfService receipts, TimetableService timetable, LibraryService library) {
        this.access = access;
        this.attendance = attendance;
        this.exams = exams;
        this.reportCards = reportCards;
        this.fees = fees;
        this.receipts = receipts;
        this.timetable = timetable;
        this.library = library;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<StudentView> children(@AuthenticationPrincipal SecurityUser user) {
        return access.accessibleStudents(user).stream().map(StudentView::of).toList();
    }

    @GetMapping("/{studentId}/attendance")
    @Transactional(readOnly = true)
    public List<AttendanceView> attendance(@AuthenticationPrincipal SecurityUser user, @PathVariable Long studentId, @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        Long id = access.requireAccessibleStudent(user, studentId).getId();
        YearMonth m = month == null ? YearMonth.now() : month;
        return attendance.history(id, m.atDay(1), m.atEndOfMonth()).stream().map(AttendanceView::of).toList();
    }

    @GetMapping("/{studentId}/results")
    @Transactional(readOnly = true)
    public List<ResultView> results(@AuthenticationPrincipal SecurityUser user, @PathVariable Long studentId) {
        return exams.publishedResultsOfStudent(access.requireAccessibleStudent(user, studentId).getId()).stream().map(ResultView::of).toList();
    }

    @GetMapping("/{studentId}/results/{examId}/report-card")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> reportCard(@AuthenticationPrincipal SecurityUser user, @PathVariable Long studentId, @PathVariable Long examId) {
        Long id = access.requireAccessibleStudent(user, studentId).getId();
        exams.reportCard(examId, id);   // only a published exam with a result
        return ApiFiles.pdf(reportCards.generate(examId, id), "report-card-" + examId + ".pdf");
    }

    @GetMapping("/{studentId}/fees")
    @Transactional(readOnly = true)
    public List<DueView> fees(@AuthenticationPrincipal SecurityUser user, @PathVariable Long studentId) {
        return fees.duesForStudent(access.requireAccessibleStudent(user, studentId)).stream().map(DueView::of).toList();
    }

    @GetMapping("/{studentId}/payments")
    @Transactional(readOnly = true)
    public List<PaymentView> payments(@AuthenticationPrincipal SecurityUser user, @PathVariable Long studentId) {
        return fees.paymentsOf(access.requireAccessibleStudent(user, studentId).getId()).stream().map(PaymentView::of).toList();
    }

    @GetMapping("/payments/{paymentId}/receipt")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> receipt(@AuthenticationPrincipal SecurityUser user, @PathVariable Long paymentId) {
        Long receiptId = fees.receiptForPayment(access.requireAccessiblePayment(user, paymentId).getId()).getId();
        return ApiFiles.pdf(receipts.generate(receiptId), "receipt-" + paymentId + ".pdf");
    }

    @GetMapping("/{studentId}/timetable")
    @Transactional(readOnly = true)
    public List<SlotView> timetable(@AuthenticationPrincipal SecurityUser user, @PathVariable Long studentId) {
        return SlotView.of(timetable.sectionGrid(access.requireAccessibleStudent(user, studentId).getSection().getId()));
    }

    @GetMapping("/{studentId}/library")
    @Transactional(readOnly = true)
    public List<BookIssueView> library(@AuthenticationPrincipal SecurityUser user, @PathVariable Long studentId) {
        return library.issuesOfStudent(access.requireAccessibleStudent(user, studentId).getId()).stream().map(BookIssueView::of).toList();
    }
}
