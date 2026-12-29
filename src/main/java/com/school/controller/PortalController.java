package com.school.controller;

import org.springframework.transaction.annotation.Transactional;
import com.school.dto.AttendanceSummary;
import com.school.dto.FeeDueView;
import com.school.entity.AcademicYear;
import com.school.entity.FeePayment;
import com.school.entity.Student;
import com.school.security.SecurityUser;
import com.school.service.AcademicYearService;
import com.school.service.ExamService;
import com.school.service.FeeReceiptPdfService;
import com.school.service.FeeService;
import com.school.service.LibraryService;
import com.school.service.NoticeService;
import com.school.service.PortalAccessService;
import com.school.service.ReportCardPdfService;
import com.school.service.StudentAttendanceService;
import com.school.service.TimetableService;
import com.school.service.TransportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Student and parent portal. Every handler resolves the student through {@link PortalAccessService}, so a parent
 * can only ever see their own children and a student only themself, whatever ids are put in the URL.
 */
@Controller
@RequestMapping("/portal")
@PreAuthorize("hasAnyRole('STUDENT','PARENT')")
public class PortalController {

    private final PortalAccessService access;
    private final StudentAttendanceService attendanceService;
    private final ExamService examService;
    private final ReportCardPdfService reportCardPdfService;
    private final FeeService feeService;
    private final FeeReceiptPdfService receiptPdfService;
    private final TimetableService timetableService;
    private final LibraryService libraryService;
    private final TransportService transportService;
    private final NoticeService noticeService;
    private final AcademicYearService academicYearService;
    private final com.school.service.HomeworkService homeworkService;
    private final com.school.service.DocumentService documentService;

    public PortalController(PortalAccessService access, StudentAttendanceService attendanceService,
                            ExamService examService, ReportCardPdfService reportCardPdfService, FeeService feeService,
                            FeeReceiptPdfService receiptPdfService, TimetableService timetableService,
                            LibraryService libraryService, TransportService transportService,
                            NoticeService noticeService, AcademicYearService academicYearService,
                            com.school.service.HomeworkService homeworkService, com.school.service.DocumentService documentService) {
        this.homeworkService = homeworkService;
        this.documentService = documentService;
        this.access = access;
        this.attendanceService = attendanceService;
        this.examService = examService;
        this.reportCardPdfService = reportCardPdfService;
        this.feeService = feeService;
        this.receiptPdfService = receiptPdfService;
        this.timetableService = timetableService;
        this.libraryService = libraryService;
        this.transportService = transportService;
        this.noticeService = noticeService;
        this.academicYearService = academicYearService;
    }

    @Transactional(readOnly = true)
    @GetMapping
    public String overview(@AuthenticationPrincipal SecurityUser user, Model model) {
        List<Student> children = access.accessibleStudents(user);
        LocalDate from = yearStart();
        LocalDate to = LocalDate.now();
        List<Map<String, Object>> cards = new ArrayList<>();
        for (Student s : children) {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("student", s);
            card.put("attendance", attendanceService.summary(s.getId(), from, to));
            List<FeeDueView> dues = feeService.duesForStudent(s);
            card.put("feeBalance", dues.stream().map(FeeDueView::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add));
            card.put("overdue", dues.stream().anyMatch(FeeDueView::isOverdue));
            card.put("results", examService.publishedResultsOfStudent(s.getId()));
            card.put("transport", transportService.forStudent(s.getId()).orElse(null));
            cards.add(card);
        }
        model.addAttribute("cards", cards);
        model.addAttribute("notices", noticeService.latestFor(user, 5));
        return "portal/index";
    }

    @GetMapping("/attendance")
    public String attendance(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) Long studentId,
                             @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                             Model model) {
        Student student = select(user, studentId, model);
        YearMonth m = month != null ? month : YearMonth.now();
        LocalDate end = m.atEndOfMonth().isAfter(LocalDate.now()) ? LocalDate.now() : m.atEndOfMonth();
        LocalDate start = m.atDay(1);
        model.addAttribute("month", m);
        model.addAttribute("records", end.isBefore(start) ? List.of() : attendanceService.history(student.getId(), start, end));
        AttendanceSummary yearSummary = attendanceService.summary(student.getId(), yearStart(), LocalDate.now());
        model.addAttribute("yearSummary", yearSummary);
        return "portal/attendance";
    }

    @GetMapping("/results")
    public String results(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) Long studentId,
                          Model model) {
        Student student = select(user, studentId, model);
        model.addAttribute("results", examService.publishedResultsOfStudent(student.getId()));
        return "portal/results";
    }

    @GetMapping("/results/{examId}/report-card")
    public ResponseEntity<byte[]> reportCard(@AuthenticationPrincipal SecurityUser user, @PathVariable Long examId,
                                             @RequestParam(required = false) Long studentId) {
        Student student = access.requireAccessibleStudent(user, studentId);
        examService.reportCard(examId, student.getId());   // verifies the exam is published and has a result
        return FeeController.pdf(reportCardPdfService.generate(examId, student.getId()), "report-card-" + examId + ".pdf");
    }

    @GetMapping("/fees")
    public String fees(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) Long studentId,
                       Model model) {
        Student student = select(user, studentId, model);
        List<FeeDueView> dues = feeService.duesForStudent(student);
        model.addAttribute("dues", dues);
        model.addAttribute("totalBalance", dues.stream().map(FeeDueView::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("payments", feeService.paymentsOf(student.getId()));
        return "portal/fees";
    }

    @GetMapping("/fees/receipt/{paymentId}")
    public ResponseEntity<byte[]> receipt(@AuthenticationPrincipal SecurityUser user, @PathVariable Long paymentId) {
        FeePayment payment = access.requireAccessiblePayment(user, paymentId);
        Long receiptId = feeService.receiptForPayment(payment.getId()).getId();
        return FeeController.pdf(receiptPdfService.generate(receiptId), "receipt-" + paymentId + ".pdf");
    }

    @GetMapping("/timetable")
    public String timetable(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) Long studentId,
                            Model model) {
        Student student = select(user, studentId, model);
        model.addAttribute("grid", timetableService.sectionGrid(student.getSection().getId()));
        return "portal/timetable";
    }

    @Transactional(readOnly = true)
    @GetMapping("/homework")
    public String homework(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) Long studentId, Model model) {
        List<com.school.entity.Homework> list = homeworkService.ofStudent(select(user, studentId, model));
        model.addAttribute("homework", list);
        model.addAttribute("files", documentService.attachments(list));
        model.addAttribute("today", LocalDate.now());
        return "portal/homework";
    }

    @GetMapping("/library")
    public String library(@AuthenticationPrincipal SecurityUser user, @RequestParam(required = false) Long studentId,
                          Model model) {
        Student student = select(user, studentId, model);
        model.addAttribute("issues", libraryService.issuesOfStudent(student.getId()));
        model.addAttribute("today", LocalDate.now());
        return "portal/library";
    }

    /** Resolves (and authorises) the student and adds the child switcher data to the model. */
    private Student select(SecurityUser user, Long studentId, Model model) {
        List<Student> children = access.accessibleStudents(user);
        Student student = access.requireOneOf(children, studentId);
        model.addAttribute("student", student);
        model.addAttribute("children", children);
        return student;
    }

    private LocalDate yearStart() {
        return academicYearService.findCurrent().map(AcademicYear::getStartDate).orElse(LocalDate.now().withDayOfYear(1));
    }
}
