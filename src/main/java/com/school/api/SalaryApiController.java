package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Salary structures, monthly payroll, payments and payslips. Months are written 2026-12. */
@RestController
@RequestMapping("/api/salary")
@PreAuthorize("hasAnyRole('OWNER','ACCOUNTANT')")
public class SalaryApiController {

    private final SalaryService salaries;
    private final SalarySlipPdfService slips;

    public SalaryApiController(SalaryService salaries, SalarySlipPdfService slips) {
        this.salaries = salaries;
        this.slips = slips;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<PayrollView> payroll(@RequestParam(required = false) String month) {
        return salaries.payroll(SalaryService.parseMonth(month).toString()).stream().map(PayrollView::of).toList();
    }

    @GetMapping("/structures")
    @Transactional(readOnly = true)
    public List<SalaryStructureView> structures() {
        return salaries.structures().stream().map(SalaryStructureView::of).toList();
    }

    @PutMapping("/structures")
    public Created saveStructure(@Valid @RequestBody SalaryStructureForm form) {
        SalaryStructure existing = salaries.structureOf(form.getEmployeeId());   // one per employee: created or replaced
        form.setId(existing == null ? null : existing.getId());
        SalaryStructure saved = salaries.saveStructure(form);
        return new Created(saved.getId(), String.valueOf(form.getEmployeeId()));
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public SalaryPaymentView pay(@Valid @RequestBody SalaryPaymentForm form) {
        return SalaryPaymentView.of(salaries.getPayment(salaries.pay(form).getId()));
    }

    @PostMapping("/payments/{id}/cancel")
    @PreAuthorize("hasRole('OWNER')")
    public SalaryPaymentView cancel(@PathVariable Long id, @RequestParam(required = false) String reason) {
        salaries.cancel(id, reason);
        return SalaryPaymentView.of(salaries.getPayment(id));
    }

    @GetMapping("/payments/{id}")
    @Transactional(readOnly = true)
    public SalaryPaymentView payment(@PathVariable Long id) {
        return SalaryPaymentView.of(salaries.getPayment(id));
    }

    @GetMapping("/payments/{id}/slip")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> slip(@PathVariable Long id) {
        return ApiFiles.pdf(slips.generate(id), "salary-slip-" + id + ".pdf");
    }
}
