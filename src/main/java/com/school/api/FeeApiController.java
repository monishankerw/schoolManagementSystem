package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.service.*;
import com.school.email.FeeReminderService;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Fee structure, collection, receipts and pending fees. Repeating a payment with the same paymentReference does not collect twice. */
@RestController
@RequestMapping("/api/fees")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','ACCOUNTANT')")
public class FeeApiController {

    private final FeeService fees;
    private final FeeReceiptPdfService receipts;
    private final AcademicYearService years;
    private final FeeReminderService reminders;

    public FeeApiController(FeeService fees, FeeReceiptPdfService receipts, AcademicYearService years, FeeReminderService reminders) {
        this.fees = fees;
        this.receipts = receipts;
        this.years = years;
        this.reminders = reminders;
    }

    @GetMapping("/structure")
    @Transactional(readOnly = true)
    public List<FeeStructureView> structure(@RequestParam(required = false) Long yearId, @RequestParam(required = false) Long classId) {
        Long year = yearId != null ? yearId : years.findCurrent().map(AcademicYear::getId).orElse(null);
        return fees.structures(year, classId).stream().map(FeeStructureView::of).toList();
    }

    @GetMapping("/structure/{id}")
    @Transactional(readOnly = true)
    public FeeStructureView getStructure(@PathVariable Long id) {
        return FeeStructureView.of(fees.getStructure(id));
    }

    @PostMapping("/structure")
    @PreAuthorize("hasAnyRole('OWNER','ACCOUNTANT')")
    @ResponseStatus(HttpStatus.CREATED)
    public FeeStructureView createStructure(@Valid @RequestBody FeeStructureForm form) {
        form.setId(null);
        return FeeStructureView.of(fees.getStructure(fees.saveStructure(form).getId()));
    }

    @PutMapping("/structure/{id}")
    @PreAuthorize("hasAnyRole('OWNER','ACCOUNTANT')")
    public FeeStructureView updateStructure(@PathVariable Long id, @Valid @RequestBody FeeStructureForm form) {
        form.setId(id);
        fees.saveStructure(form);
        return FeeStructureView.of(fees.getStructure(id));
    }

    @DeleteMapping("/structure/{id}")
    @PreAuthorize("hasAnyRole('OWNER','ACCOUNTANT')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStructure(@PathVariable Long id) {
        fees.deleteStructure(id);
    }

    @GetMapping("/payments")
    @Transactional(readOnly = true)
    public PageView<PaymentView> payments(@RequestParam(required = false) String q, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageView.of(fees.searchPayments(PageUtils.normalize(q), from, to, PageUtils.pageable(page, size, null, Set.of(),
                Sort.by(Sort.Direction.DESC, "paymentDate", "id"))), PaymentView::of);
    }

    @PostMapping("/payments")
    @PreAuthorize("hasAnyRole('OWNER','ACCOUNTANT')")
    @ResponseStatus(HttpStatus.CREATED)
    public ReceiptView collect(@Valid @RequestBody FeePaymentForm form) {
        return ReceiptView.of(fees.getReceipt(fees.collect(form).getId()));
    }

    @PostMapping("/payments/{id}/cancel")
    @PreAuthorize("hasRole('OWNER')")
    public PaymentView cancel(@PathVariable Long id, @RequestParam String reason) {
        fees.cancelPayment(id, reason);
        return PaymentView.of(fees.getPayment(id));
    }

    @GetMapping("/payments/{id}/receipt")
    @Transactional(readOnly = true)
    public ReceiptView receiptOf(@PathVariable Long id) {
        return ReceiptView.of(fees.receiptForPayment(id));
    }

    @GetMapping("/receipts/{id}/pdf")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> receiptPdf(@PathVariable Long id) {
        return ApiFiles.pdf(receipts.generate(id), "receipt-" + id + ".pdf");
    }

    @GetMapping("/pending")
    @Transactional(readOnly = true)
    public List<PendingFeeView> pending(@RequestParam(required = false) Long classId) {
        return fees.pendingFees(classId).stream().map(PendingFeeView::of).toList();
    }

    @PostMapping("/pending/remind")
    @PreAuthorize("hasAnyRole('OWNER','ACCOUNTANT')")
    public Count remind(@RequestParam(required = false) Long classId) {
        return new Count(reminders.sendReminders(classId));
    }
}
