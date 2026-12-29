package com.school.service;

import java.util.EnumMap;
import java.util.HashMap;
import com.school.email.EmailEvents;
import com.school.dto.PayrollRow;
import com.school.dto.SalaryComputation;
import com.school.dto.SalaryPaymentForm;
import com.school.dto.SalaryStructureForm;
import com.school.entity.Employee;
import com.school.entity.SalaryPayment;
import com.school.entity.SalaryStructure;
import com.school.entity.enums.AttendanceStatus;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.PaymentMode;
import com.school.entity.enums.PaymentStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.EmployeeRepository;
import com.school.repository.SalaryPaymentRepository;
import com.school.repository.SalaryStructureRepository;
import com.school.repository.TeacherAttendanceRepository;
import com.school.security.CurrentUserService;
import com.school.utility.ReferenceGenerator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Salary structures, the monthly payroll and salary disbursement.
 *
 * <p>Proration rule: gross = structure gross x paidDays / workingDays (2 decimals, HALF_UP). Provident fund is
 * prorated the same way; professional tax, TDS and other deductions are fixed monthly amounts. Deductions are capped
 * at the gross amount so the net pay is never negative.</p>
 *
 * <p>Double payment protection: (1) the form's idempotency key ({@code paymentReference}, unique) makes a resubmission
 * return the original payment; (2) one successful payment per employee and month, checked up front and enforced by
 * the {@code uk_salary_employee_month} constraint (a race is converted into a {@link DuplicateResourceException}).
 * A cancelled payment row is re-used when the month is paid again, since the unique constraint covers it too;
 * the audit log keeps the history.</p>
 */
@Service
public class SalaryService {

    /** Statuses counted as paid days when defaulting from staff attendance. */
    static final Set<AttendanceStatus> PAID_STATUSES = EnumSet.of(AttendanceStatus.PRESENT, AttendanceStatus.LATE,
            AttendanceStatus.HALF_DAY, AttendanceStatus.LEAVE);

    private final SalaryStructureRepository structureRepository;
    private final SalaryPaymentRepository paymentRepository;
    private final EmployeeRepository employeeRepository;
    private final TeacherAttendanceRepository teacherAttendanceRepository;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final EmailEvents emailEvents;

    public SalaryService(SalaryStructureRepository structureRepository, SalaryPaymentRepository paymentRepository,
                         EmployeeRepository employeeRepository, TeacherAttendanceRepository teacherAttendanceRepository,
                         CurrentUserService currentUserService, NotificationService notificationService,
                         AuditService auditService, EmailEvents emailEvents) {
        this.emailEvents = emailEvents;
        this.structureRepository = structureRepository;
        this.paymentRepository = paymentRepository;
        this.employeeRepository = employeeRepository;
        this.teacherAttendanceRepository = teacherAttendanceRepository;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    // ---------- Structures ----------

    @Transactional(readOnly = true)
    public List<SalaryStructure> structures() {
        return structureRepository.findAllWithEmployee();
    }

    @Transactional(readOnly = true)
    public SalaryStructure structureOf(Long employeeId) {
        return structureRepository.findByEmployeeId(employeeId).orElse(null);
    }

    /** Active employees that do not have a salary structure yet. */
    @Transactional(readOnly = true)
    public List<Employee> employeesWithoutStructure() {
        Set<Long> withStructure = structureRepository.findAllWithEmployee().stream()
                .map(s -> s.getEmployee().getId()).collect(Collectors.toSet());
        return employeeRepository.findByStatusOrderByFirstNameAsc(EmployeeStatus.ACTIVE).stream()
                .filter(e -> !withStructure.contains(e.getId())).toList();
    }

    @Transactional(readOnly = true)
    public SalaryStructureForm structureForm(Long employeeId) {
        SalaryStructureForm f = new SalaryStructureForm();
        f.setEffectiveFrom(LocalDate.now().withDayOfMonth(1));
        if (employeeId == null) {
            return f;
        }
        f.setEmployeeId(employeeId);
        SalaryStructure s = structureOf(employeeId);
        if (s != null) {
            f.setId(s.getId());
            f.setBasicPay(s.getBasicPay());
            f.setHra(s.getHra());
            f.setDa(s.getDa());
            f.setConveyance(s.getConveyance());
            f.setOtherAllowances(s.getOtherAllowances());
            f.setPfDeduction(s.getPfDeduction());
            f.setProfessionalTax(s.getProfessionalTax());
            f.setTds(s.getTds());
            f.setOtherDeductions(s.getOtherDeductions());
            f.setEffectiveFrom(s.getEffectiveFrom());
        }
        return f;
    }

    @Transactional
    public SalaryStructure saveStructure(SalaryStructureForm form) {
        Employee employee = employeeRepository.findById(form.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", form.getEmployeeId()));
        SalaryStructure structure = structureRepository.findByEmployeeId(employee.getId()).orElse(null);
        boolean creating = structure == null;
        if (form.getId() == null && !creating) {
            throw new DuplicateResourceException(employee.getFullName() + " already has a salary structure. Edit it instead.");
        }
        if (form.getId() != null && (creating || !Objects.equals(structure.getId(), form.getId()))) {
            throw new BusinessException("The salary structure does not belong to the selected employee.");
        }
        if (creating) {
            structure = new SalaryStructure();
            structure.setEmployee(employee);
        }
        structure.setBasicPay(scale(form.getBasicPay()));
        structure.setHra(scale(form.getHra()));
        structure.setDa(scale(form.getDa()));
        structure.setConveyance(scale(form.getConveyance()));
        structure.setOtherAllowances(scale(form.getOtherAllowances()));
        structure.setPfDeduction(scale(form.getPfDeduction()));
        structure.setProfessionalTax(scale(form.getProfessionalTax()));
        structure.setTds(scale(form.getTds()));
        structure.setOtherDeductions(scale(form.getOtherDeductions()));
        structure.setEffectiveFrom(form.getEffectiveFrom());
        if (structure.getTotalDeductions().compareTo(structure.getGrossSalary()) > 0) {
            throw new BusinessException("Total deductions cannot exceed the gross salary.");
        }
        SalaryStructure saved;
        try {
            saved = structureRepository.saveAndFlush(structure);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException(employee.getFullName() + " already has a salary structure.");
        }
        auditService.log(creating ? "CREATE" : "UPDATE", "SalaryStructure", saved.getId(),
                "Salary structure for " + employee.getEmployeeCode() + ": gross " + saved.getGrossSalary()
                        + ", deductions " + saved.getTotalDeductions());
        return saved;
    }

    // ---------- Computation ----------

    /** Prorates the structure for the given days (see class comment for the rule). */
    public SalaryComputation compute(SalaryStructure s, int workingDays, int paidDays) {
        if (workingDays <= 0) {
            throw new BusinessException("Working days must be at least 1.");
        }
        if (paidDays < 0) {
            throw new BusinessException("Paid days cannot be negative.");
        }
        if (paidDays > workingDays) {
            throw new BusinessException("Paid days (" + paidDays + ") cannot exceed working days (" + workingDays + ").");
        }
        BigDecimal fullGross = s.getGrossSalary();
        BigDecimal gross = prorate(fullGross, paidDays, workingDays);
        BigDecimal pf = prorate(s.getPfDeduction(), paidDays, workingDays);
        BigDecimal pt = scale(s.getProfessionalTax());
        BigDecimal tds = scale(s.getTds());
        BigDecimal other = scale(s.getOtherDeductions());
        BigDecimal deductions = pf.add(pt).add(tds).add(other);
        if (deductions.compareTo(gross) > 0) {
            deductions = gross;
        }
        BigDecimal net = gross.subtract(deductions).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        return new SalaryComputation(workingDays, paidDays, scale(fullGross), gross, pf, pt, tds, other,
                deductions.setScale(2, RoundingMode.HALF_UP), net);
    }

    /** Default paid days: attended days (present, late, half day, leave) when attendance exists, else working days. */
    @Transactional(readOnly = true)
    public int defaultPaidDays(Long employeeId, YearMonth month, int workingDays) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();
        if (teacherAttendanceRepository.countByEmployeeAndRange(employeeId, from, to) == 0) {
            return workingDays;
        }
        long attended = teacherAttendanceRepository.countByEmployeeAndStatuses(employeeId, PAID_STATUSES, from, to);
        return (int) Math.min(attended, workingDays);
    }

    // ---------- Payroll ----------

    /** Active employees with a structure (plus anyone already paid for the month), with payment status. */
    @Transactional(readOnly = true)
    public List<PayrollRow> payroll(String month) {
        YearMonth ym = parseMonth(month);
        String key = ym.toString();
        Map<Long, SalaryPayment> payments = paymentRepository.search(key).stream()
                .collect(Collectors.toMap(p -> p.getEmployee().getId(), Function.identity(), (a, b) -> a));
        Map<Long, Map<AttendanceStatus, Long>> attendance = new HashMap<>();
        for (Object[] r : teacherAttendanceRepository.countByEmployeeAndStatus(ym.atDay(1), ym.atEndOfMonth())) {
            attendance.computeIfAbsent((Long) r[0], k -> new EnumMap<>(AttendanceStatus.class))
                    .put((AttendanceStatus) r[1], (Long) r[2]);
        }
        int workingDays = ym.lengthOfMonth();
        List<PayrollRow> rows = new ArrayList<>();
        for (SalaryStructure s : structureRepository.findAllWithEmployee()) {
            Employee e = s.getEmployee();
            SalaryPayment p = payments.get(e.getId());
            if (e.getStatus() != EmployeeStatus.ACTIVE && p == null) {
                continue;
            }
            Map<AttendanceStatus, Long> days = attendance.getOrDefault(e.getId(), Map.of());
            boolean attendanceBased = !days.isEmpty();
            long attended = PAID_STATUSES.stream().mapToLong(st -> days.getOrDefault(st, 0L)).sum();
            int paidDays = attendanceBased ? (int) Math.min(attended, workingDays) : workingDays;
            rows.add(new PayrollRow(e, s, p, compute(s, workingDays, paidDays), attendanceBased));
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public BigDecimal totalPaid(String month) {
        return paymentRepository.totalPaidForMonth(parseMonth(month).toString());
    }

    /** Pay form pre-filled with defaults (working days = days in month, paid days from attendance). */
    @Transactional(readOnly = true)
    public SalaryPaymentForm prepareForm(Long employeeId, String month) {
        YearMonth ym = parseMonth(month);
        SalaryPaymentForm form = new SalaryPaymentForm();
        form.setEmployeeId(employeeId);
        form.setSalaryMonth(ym.toString());
        form.setWorkingDays(ym.lengthOfMonth());
        if (employeeId != null) {
            form.setPaidDays(defaultPaidDays(employeeId, ym, ym.lengthOfMonth()));
        }
        form.setPaymentDate(LocalDate.now());
        form.setPaymentMode(PaymentMode.BANK_TRANSFER);
        form.setPaymentReference(ReferenceGenerator.idempotencyKey());
        return form;
    }

    @Transactional(readOnly = true)
    public Employee employee(Long employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
    }

    // ---------- Payments ----------

    @Transactional
    public SalaryPayment pay(SalaryPaymentForm form) {
        // (1) Idempotency: the same form submitted twice returns the first payment.
        SalaryPayment previous = paymentRepository.findByPaymentReference(form.getPaymentReference()).orElse(null);
        if (previous != null) {
            if (!previous.getEmployee().getId().equals(form.getEmployeeId())
                    || !previous.getSalaryMonth().equals(form.getSalaryMonth())) {
                throw new DuplicateResourceException("Payment reference already used.");
            }
            return previous;
        }

        if (form.getPaymentMode() == null) {
            throw new BusinessException("Payment mode is required.");
        }
        if (form.getPaymentMode() != PaymentMode.CASH && !StringUtils.hasText(form.getTransactionRef())) {
            throw new BusinessException("Transaction / cheque reference is required for non-cash payments.");
        }
        YearMonth ym = parseMonth(form.getSalaryMonth());
        if (ym.isAfter(YearMonth.now())) {
            throw new BusinessException("Salary cannot be paid for a future month.");
        }
        Employee employee = employeeRepository.findWithUserById(form.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", form.getEmployeeId()));
        if (employee.getJoiningDate() != null && employee.getJoiningDate().isAfter(ym.atEndOfMonth())) {
            throw new BusinessException(employee.getFullName() + " joined after " + ym + ".");
        }
        SalaryStructure structure = structureRepository.findByEmployeeId(employee.getId())
                .orElseThrow(() -> new BusinessException("Define a salary structure for " + employee.getFullName()
                        + " before paying salary."));

        int workingDays = form.getWorkingDays() != null ? form.getWorkingDays() : ym.lengthOfMonth();
        if (workingDays < 1 || workingDays > ym.lengthOfMonth()) {
            throw new BusinessException("Working days must be between 1 and " + ym.lengthOfMonth() + " for " + ym + ".");
        }
        int paidDays = form.getPaidDays() != null ? form.getPaidDays() : defaultPaidDays(employee.getId(), ym, workingDays);
        SalaryComputation c = compute(structure, workingDays, paidDays);

        // (2) One successful payment per employee and month.
        SalaryPayment payment = paymentRepository.findByEmployeeIdAndSalaryMonth(employee.getId(), ym.toString())
                .orElse(null);
        if (payment != null && payment.getStatus() == PaymentStatus.SUCCESS) {
            throw new DuplicateResourceException("Salary for " + ym + " has already been paid to "
                    + employee.getFullName() + ".");
        }
        boolean repay = payment != null;
        if (payment == null) {
            payment = new SalaryPayment();
            payment.setEmployee(employee);
            payment.setSalaryMonth(ym.toString());
        }
        payment.setWorkingDays(workingDays);
        payment.setPaidDays(paidDays);
        payment.setGrossAmount(c.getGross());
        payment.setDeductions(c.getDeductions());
        payment.setNetAmount(c.getNet());
        payment.setPaymentDate(form.getPaymentDate() != null ? form.getPaymentDate() : LocalDate.now());
        payment.setPaymentMode(form.getPaymentMode());
        payment.setPaymentReference(form.getPaymentReference());
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setRemarks(buildRemarks(form));
        payment.setPaidBy(currentUserService.currentUserReference());
        try {
            payment = paymentRepository.saveAndFlush(payment);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("Salary for " + ym + " has already been paid to "
                    + employee.getFullName() + ".");
        }

        auditService.log("SALARY_PAYMENT", "SalaryPayment", payment.getId(), (repay ? "Re-paid " : "Paid ")
                + ym + " salary to " + employee.getEmployeeCode() + ": net " + c.getNet() + " (" + paidDays + "/"
                + workingDays + " days, " + form.getPaymentMode() + ")");
        emailEvents.salarySlip(payment, employee);
        if (employee.getUser() != null) {
            notificationService.notify(employee.getUser(), "Salary credited",
                    "Your salary for " + ym + " (net Rs. " + c.getNet().toPlainString() + ") has been paid.", null);
        }
        return payment;
    }

    @Transactional
    public SalaryPayment cancel(Long paymentId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BusinessException("Enter a reason for cancelling the payment.");
        }
        SalaryPayment payment = getPayment(paymentId);
        if (payment.getStatus() == PaymentStatus.CANCELLED) {
            throw new BusinessException("This payment is already cancelled.");
        }
        payment.setStatus(PaymentStatus.CANCELLED);
        String note = "Cancelled: " + reason.trim();
        String remarks = payment.getRemarks() == null ? note : payment.getRemarks() + " | " + note;
        payment.setRemarks(remarks.length() > 255 ? remarks.substring(0, 255) : remarks);
        auditService.log("CANCEL", "SalaryPayment", paymentId, "Cancelled " + payment.getSalaryMonth()
                + " salary of " + payment.getEmployee().getEmployeeCode() + ": " + reason.trim());
        Employee employee = employeeRepository.findWithUserById(payment.getEmployee().getId()).orElse(null);
        if (employee != null && employee.getUser() != null) {
            notificationService.notify(employee.getUser(), "Salary payment cancelled",
                    "Your salary payment for " + payment.getSalaryMonth() + " was cancelled.", null);
        }
        return payment;
    }

    @Transactional(readOnly = true)
    public SalaryPayment getPayment(Long id) {
        return paymentRepository.findWithDetailsById(id).orElseThrow(() -> new ResourceNotFoundException("Salary payment", id));
    }

    @Transactional(readOnly = true)
    public List<SalaryPayment> paymentsOf(Long employeeId) {
        return paymentRepository.findByEmployeeId(employeeId);
    }

    @Transactional(readOnly = true)
    public List<SalaryPayment> paymentsForMonth(String month) {
        return paymentRepository.search(parseMonth(month).toString());
    }

    public static YearMonth parseMonth(String month) {
        if (!StringUtils.hasText(month)) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException("Month must be in yyyy-MM format.");
        }
    }

    private static String buildRemarks(SalaryPaymentForm form) {
        StringBuilder sb = new StringBuilder();
        if (form.getPaymentMode() != PaymentMode.CASH && StringUtils.hasText(form.getTransactionRef())) {
            sb.append("Txn ref: ").append(form.getTransactionRef().trim().toUpperCase());
        }
        if (StringUtils.hasText(form.getRemarks())) {
            if (!sb.isEmpty()) {
                sb.append(" | ");
            }
            sb.append(form.getRemarks().trim());
        }
        String s = sb.toString();
        return s.isEmpty() ? null : (s.length() > 255 ? s.substring(0, 255) : s);
    }

    private static BigDecimal prorate(BigDecimal amount, int paidDays, int workingDays) {
        return amount.multiply(BigDecimal.valueOf(paidDays))
                .divide(BigDecimal.valueOf(workingDays), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal scale(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }
}
