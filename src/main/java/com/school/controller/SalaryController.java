package com.school.controller;

import com.school.dto.PayrollRow;
import com.school.dto.SalaryPaymentForm;
import com.school.dto.SalaryStructureForm;
import com.school.entity.SalaryPayment;
import com.school.entity.SalaryStructure;
import com.school.entity.enums.PaymentMode;
import com.school.service.SalaryService;
import com.school.service.SalarySlipPdfService;
import com.school.utility.ExcelExporter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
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
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Payroll, salary structures, salary disbursement and payslips (URL rules: OWNER, ACCOUNTANT). */
@Controller
@RequestMapping("/salary")
@PreAuthorize("hasAnyRole('OWNER','ACCOUNTANT')")
public class SalaryController {

    private final SalaryService salaryService;
    private final SalarySlipPdfService slipPdfService;

    public SalaryController(SalaryService salaryService, SalarySlipPdfService slipPdfService) {
        this.salaryService = salaryService;
        this.slipPdfService = slipPdfService;
    }

    @GetMapping
    public String payroll(@RequestParam(required = false) String month, Model model) {
        YearMonth ym = SalaryService.parseMonth(month);
        List<PayrollRow> rows = salaryService.payroll(ym.toString());
        model.addAttribute("month", ym.toString());
        model.addAttribute("currentMonth", YearMonth.now().toString());
        model.addAttribute("futureMonth", ym.isAfter(YearMonth.now()));
        model.addAttribute("rows", rows);
        model.addAttribute("paidCount", rows.stream().filter(PayrollRow::isPaid).count());
        model.addAttribute("totalPaid", salaryService.totalPaid(ym.toString()));
        model.addAttribute("missingStructures", salaryService.employeesWithoutStructure());
        return "salary/payroll";
    }

    @GetMapping("/export")
    public void export(@RequestParam(required = false) String month, HttpServletResponse response) throws IOException {
        YearMonth ym = SalaryService.parseMonth(month);
        List<List<Object>> rows = new ArrayList<>();
        for (PayrollRow r : salaryService.payroll(ym.toString())) {
            SalaryPayment p = r.getPayment();
            List<Object> row = new ArrayList<>();
            row.add(r.getEmployee().getEmployeeCode());
            row.add(r.getEmployee().getFullName());
            row.add(r.getEmployee().getDesignation());
            row.add(p != null ? p.getWorkingDays() : r.getComputation().getWorkingDays());
            row.add(p != null ? p.getPaidDays() : r.getComputation().getPaidDays());
            row.add(p != null ? p.getGrossAmount() : r.getComputation().getGross());
            row.add(p != null ? p.getDeductions() : r.getComputation().getDeductions());
            row.add(p != null ? p.getNetAmount() : r.getComputation().getNet());
            row.add(r.isPaid() ? "PAID" : (r.isCancelled() ? "CANCELLED" : "UNPAID"));
            row.add(p != null ? p.getPaymentDate() : null);
            row.add(p != null ? p.getPaymentMode().name() : "");
            row.add(p != null ? p.getPaymentReference() : "");
            rows.add(row);
        }
        ExcelExporter.writeToResponse(response, "payroll-" + ym + ".xlsx", "Payroll " + ym,
                List.of("Code", "Employee", "Designation", "Working days", "Paid days", "Gross", "Deductions", "Net",
                        "Status", "Payment date", "Mode", "Reference"), rows);
    }

    // ---------- Structures ----------

    @GetMapping("/structure")
    public String structures(@RequestParam(required = false) Long employeeId, Model model) {
        model.addAttribute("structureForm", salaryService.structureForm(employeeId));
        return structureView(model);
    }

    @PostMapping("/structure")
    public String saveStructure(@Valid @ModelAttribute("structureForm") SalaryStructureForm form, BindingResult result,
                                Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return structureView(model);
        }
        SalaryStructure saved = salaryService.saveStructure(form);
        redirect.addFlashAttribute("successMessage", "Salary structure saved for "
                + saved.getEmployee().getFullName() + ".");
        return "redirect:/salary/structure";
    }

    // ---------- Payments ----------

    @GetMapping("/pay")
    public String payForm(@RequestParam Long employeeId, @RequestParam(required = false) String month, Model model) {
        model.addAttribute("paymentForm", salaryService.prepareForm(employeeId, month));
        return payView(employeeId, model);
    }

    @PostMapping("/pay")
    public String pay(@Valid @ModelAttribute("paymentForm") SalaryPaymentForm form, BindingResult result,
                      Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            if (form.getEmployeeId() == null) {
                redirect.addFlashAttribute("errorMessage", "Select an employee to pay.");
                return "redirect:/salary";
            }
            return payView(form.getEmployeeId(), model);
        }
        SalaryPayment payment = salaryService.pay(form);
        redirect.addFlashAttribute("successMessage", "Salary for " + payment.getSalaryMonth() + " paid: net Rs. "
                + payment.getNetAmount().toPlainString() + ".");
        redirect.addFlashAttribute("slipPaymentId", payment.getId());
        return "redirect:/salary?month=" + payment.getSalaryMonth();
    }

    @GetMapping("/payments/{id}/slip")
    public ResponseEntity<byte[]> slip(@PathVariable Long id) {
        byte[] pdf = slipPdfService.generate(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"salary-slip-" + id + ".pdf\"")
                .body(pdf);
    }

    @PostMapping("/payments/{id}/cancel")
    @PreAuthorize("hasRole('OWNER')")
    public String cancel(@PathVariable Long id, @RequestParam(required = false) String reason,
                         RedirectAttributes redirect) {
        SalaryPayment payment = salaryService.cancel(id, reason);
        redirect.addFlashAttribute("successMessage", "Salary payment for " + payment.getSalaryMonth() + " cancelled.");
        return "redirect:/salary?month=" + payment.getSalaryMonth();
    }

    private String structureView(Model model) {
        model.addAttribute("structures", salaryService.structures());
        model.addAttribute("missingStructures", salaryService.employeesWithoutStructure());
        return "salary/structure";
    }

    private String payView(Long employeeId, Model model) {
        model.addAttribute("employee", salaryService.employee(employeeId));
        model.addAttribute("structure", salaryService.structureOf(employeeId));
        model.addAttribute("paymentModes", PaymentMode.values());
        model.addAttribute("currentMonth", YearMonth.now().toString());
        return "salary/pay";
    }
}
