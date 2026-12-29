package com.school.controller;

import com.school.dto.FeeDueView;
import com.school.dto.FeePaymentForm;
import com.school.dto.FeeStructureForm;
import com.school.dto.PendingFeeRow;
import com.school.entity.FeePayment;
import com.school.entity.FeeReceipt;
import com.school.entity.Student;
import com.school.entity.enums.FeeType;
import com.school.entity.enums.PaymentMode;
import com.school.entity.enums.StudentStatus;
import com.school.mapper.FeeMapper;
import com.school.service.AcademicService;
import com.school.service.AcademicYearService;
import com.school.service.FeeReceiptPdfService;
import com.school.service.FeeService;
import com.school.service.StudentService;
import com.school.utility.ExcelExporter;
import com.school.utility.PageUtils;
import com.school.utility.ReferenceGenerator;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Fee collection, receipts, fee structure and pending-fee reports. Read: Admin, Principal, Accountant. */
@Controller
@RequestMapping("/fees")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','ACCOUNTANT')")
public class FeeController {

    private static final String COLLECT = "hasAnyRole('OWNER','ACCOUNTANT')";
    private static final Set<String> SORTABLE = Set.of("paymentDate", "amount", "paymentMode", "status");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "paymentDate").and(Sort.by(Sort.Direction.DESC, "id"));

    private final FeeService feeService;
    private final FeeReceiptPdfService pdfService;
    private final StudentService studentService;
    private final AcademicService academicService;
    private final AcademicYearService academicYearService;
    private final FeeMapper mapper;
    private final com.school.email.FeeReminderService feeReminderService;

    public FeeController(FeeService feeService, FeeReceiptPdfService pdfService, StudentService studentService,
                         AcademicService academicService, AcademicYearService academicYearService, FeeMapper mapper,
                         com.school.email.FeeReminderService feeReminderService) {
        this.feeService = feeService;
        this.pdfService = pdfService;
        this.studentService = studentService;
        this.academicService = academicService;
        this.academicYearService = academicYearService;
        this.mapper = mapper;
        this.feeReminderService = feeReminderService;
    }

    // ---------- Collection home: payments + student finder ----------

    @GetMapping
    public String index(@RequestParam(required = false) String q,
                        @RequestParam(required = false) String student,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "10") int size,
                        @RequestParam(required = false) String sort,
                        Model model) {
        Page<FeePayment> payments = feeService.searchPayments(PageUtils.normalize(q), from, to,
                PageUtils.pageable(page, size, sort, SORTABLE, DEFAULT_SORT));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("q", q);
        filters.put("from", from);
        filters.put("to", to);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        model.addAttribute("payments", payments);
        model.addAttribute("q", q);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("sort", sort);
        model.addAttribute("studentQuery", student);
        if (PageUtils.normalize(student) != null) {
            model.addAttribute("studentMatches", studentService.search(student.trim(), null, null, StudentStatus.ACTIVE,
                    PageRequest.of(0, 10, Sort.by("firstName"))).getContent());
        }
        return "fees/index";
    }

    @GetMapping("/payments/export")
    public void exportPayments(@RequestParam(required = false) String q,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                               HttpServletResponse response) throws IOException {
        List<List<Object>> rows = new ArrayList<>();
        for (FeePayment p : feeService.searchPayments(PageUtils.normalize(q), from, to, PageRequest.of(0, 10000, DEFAULT_SORT))) {
            rows.add(List.of(p.getPaymentDate(), p.getStudent().getAdmissionNo(), p.getStudent().getFullName(),
                    p.getStudent().getSection().getDisplayName(), p.getFeeStructure().getFeeType().name(),
                    p.getPaymentMode().name(), p.getTransactionRef() == null ? "" : p.getTransactionRef(),
                    p.getAmount(), p.getStatus().name(), p.getCollectedBy() == null ? "" : p.getCollectedBy().getFullName()));
        }
        ExcelExporter.writeToResponse(response, "fee-payments-" + LocalDate.now() + ".xlsx", "Payments",
                List.of("Date", "Admission No", "Student", "Class/Course", "Fee", "Mode", "Reference", "Amount", "Status", "Collected by"),
                rows);
    }

    // ---------- Collect ----------

    @GetMapping("/collect/{studentId}")
    @PreAuthorize(COLLECT)
    public String collectForm(@PathVariable Long studentId, @RequestParam(required = false) Long feeStructureId, Model model) {
        FeePaymentForm form = new FeePaymentForm();
        form.setStudentId(studentId);
        form.setFeeStructureId(feeStructureId);
        form.setPaymentReference(ReferenceGenerator.idempotencyKey());
        model.addAttribute("paymentForm", form);
        return collectView(studentId, model);
    }

    @PostMapping("/collect")
    @PreAuthorize(COLLECT)
    public String collect(@Valid @ModelAttribute("paymentForm") FeePaymentForm form, BindingResult result,
                          Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return collectView(form.getStudentId(), model);
        }
        FeeReceipt receipt = feeService.collect(form);
        redirect.addFlashAttribute("successMessage", "Payment recorded. Receipt " + receipt.getReceiptNo() + " generated.");
        return "redirect:/fees/receipts/" + receipt.getId();
    }

    private String collectView(Long studentId, Model model) {
        Student student = studentService.get(studentId);
        List<FeeDueView> dues = feeService.duesForStudent(student);
        model.addAttribute("student", student);
        model.addAttribute("dues", dues);
        model.addAttribute("openDues", dues.stream().filter(d -> !d.isFullyPaid()).toList());
        model.addAttribute("payments", feeService.paymentsOf(studentId));
        model.addAttribute("modes", PaymentMode.values());
        return "fees/collect";
    }

    // ---------- Receipts ----------

    @GetMapping("/receipts/{id}")
    public String receipt(@PathVariable Long id, Model model) {
        model.addAttribute("receipt", feeService.getReceipt(id));
        return "fees/receipt";
    }

    @GetMapping("/receipts/{id}/pdf")
    public ResponseEntity<byte[]> receiptPdf(@PathVariable Long id) {
        return pdf(pdfService.generate(id), "receipt-" + id + ".pdf");
    }

    @GetMapping("/payments/{paymentId}/receipt")
    public ResponseEntity<byte[]> receiptForPayment(@PathVariable Long paymentId) {
        FeeReceipt receipt = feeService.receiptForPayment(paymentId);
        return pdf(pdfService.generate(receipt.getId()), receipt.getReceiptNo() + ".pdf");
    }

    @PostMapping("/payments/{id}/cancel")
    @PreAuthorize("hasRole('OWNER')")
    public String cancel(@PathVariable Long id, @RequestParam String reason, RedirectAttributes redirect) {
        feeService.cancelPayment(id, reason);
        redirect.addFlashAttribute("successMessage", "Payment cancelled.");
        return "redirect:/fees";
    }

    static ResponseEntity<byte[]> pdf(byte[] bytes, String fileName) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + ExcelExporter.safeFileName(fileName) + "\"")
                .body(bytes);
    }

    // ---------- Fee structure ----------

    @GetMapping("/structure")
    public String structure(@RequestParam(required = false) Long yearId, @RequestParam(required = false) Long classId,
                            Model model) {
        Long year = yearId != null ? yearId : academicYearService.findCurrent().map(y -> y.getId()).orElse(null);
        model.addAttribute("structures", feeService.structures(year, classId));
        model.addAttribute("years", academicYearService.findAll());
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("yearId", year);
        model.addAttribute("classId", classId);
        return "fees/structure";
    }

    @GetMapping("/structure/new")
    @PreAuthorize(COLLECT)
    public String newStructure(Model model) {
        FeeStructureForm form = new FeeStructureForm();
        academicYearService.findCurrent().ifPresent(y -> form.setAcademicYearId(y.getId()));
        model.addAttribute("structureForm", form);
        return structureFormView(model);
    }

    @GetMapping("/structure/{id}/edit")
    @PreAuthorize(COLLECT)
    public String editStructure(@PathVariable Long id, Model model) {
        model.addAttribute("structureForm", mapper.toForm(feeService.getStructure(id)));
        return structureFormView(model);
    }

    @PostMapping("/structure")
    @PreAuthorize(COLLECT)
    public String saveStructure(@Valid @ModelAttribute("structureForm") FeeStructureForm form, BindingResult result,
                                Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return structureFormView(model);
        }
        feeService.saveStructure(form);
        redirect.addFlashAttribute("successMessage", "Fee structure saved.");
        return "redirect:/fees/structure?yearId=" + form.getAcademicYearId();
    }

    @PostMapping("/structure/{id}/delete")
    @PreAuthorize(COLLECT)
    public String deleteStructure(@PathVariable Long id, RedirectAttributes redirect) {
        feeService.deleteStructure(id);
        redirect.addFlashAttribute("successMessage", "Fee structure deleted.");
        return "redirect:/fees/structure";
    }

    private String structureFormView(Model model) {
        model.addAttribute("years", academicYearService.findAll());
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("feeTypes", FeeType.values());
        return "fees/structure-form";
    }

    // ---------- Pending fees ----------

    @GetMapping("/pending")
    public String pending(@RequestParam(required = false) Long classId, Model model) {
        List<PendingFeeRow> rows = feeService.pendingFees(classId);
        model.addAttribute("rows", rows);
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("classId", classId);
        model.addAttribute("totalPending", rows.stream().map(PendingFeeRow::getBalance)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        return "fees/pending";
    }

    @PostMapping("/pending/remind")
    @PreAuthorize(COLLECT)
    public String remind(@RequestParam(required = false) Long classId, RedirectAttributes redirect) {
        int n = feeReminderService.sendReminders(classId);
        redirect.addFlashAttribute("successMessage", n == 0
                ? "No reminders queued (no dues with a parent email, or already reminded today)."
                : n + " reminder email(s) queued.");
        return "redirect:/fees/pending" + (classId == null ? "" : "?classId=" + classId);
    }

    @GetMapping("/pending/export")
    public void exportPending(@RequestParam(required = false) Long classId, HttpServletResponse response) throws IOException {
        List<List<Object>> rows = new ArrayList<>();
        for (PendingFeeRow r : feeService.pendingFees(classId)) {
            Student s = r.getStudent();
            rows.add(List.of(s.getAdmissionNo(), s.getFullName(), s.getSection().getDisplayName(),
                    s.getParent() != null ? s.getParent().getPrimaryPhone() : "", r.getTotalDue(), r.getTotalPaid(),
                    r.getBalance(), r.getOverdueHeads()));
        }
        ExcelExporter.writeToResponse(response, "pending-fees-" + LocalDate.now() + ".xlsx", "Pending fees",
                List.of("Admission No", "Student", "Class/Course", "Parent phone", "Total due", "Paid", "Balance", "Overdue heads"), rows);
    }
}
