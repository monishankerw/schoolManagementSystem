package com.school.service;

import com.school.dto.SalaryComputation;
import com.school.dto.SalaryPaymentForm;
import com.school.entity.Employee;
import com.school.entity.SalaryPayment;
import com.school.entity.SalaryStructure;
import com.school.entity.enums.EmployeeStatus;
import com.school.entity.enums.EmployeeType;
import com.school.entity.enums.PaymentMode;
import com.school.entity.enums.PaymentStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.repository.EmployeeRepository;
import com.school.repository.SalaryPaymentRepository;
import com.school.repository.SalaryStructureRepository;
import com.school.repository.TeacherAttendanceRepository;
import com.school.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalaryServiceTest {

    @Mock
    com.school.email.EmailEvents emailEvents;

    @Mock SalaryStructureRepository structureRepository;
    @Mock SalaryPaymentRepository paymentRepository;
    @Mock EmployeeRepository employeeRepository;
    @Mock TeacherAttendanceRepository teacherAttendanceRepository;
    @Mock CurrentUserService currentUserService;
    @Mock NotificationService notificationService;
    @Mock AuditService auditService;

    SalaryService service;
    Employee employee;
    SalaryStructure structure;
    String lastMonth;

    @BeforeEach
    void setUp() {
        service = new SalaryService(structureRepository, paymentRepository, employeeRepository,
                teacherAttendanceRepository, currentUserService, notificationService, auditService, emailEvents);
        employee = new Employee();
        employee.setId(1L);
        employee.setEmployeeCode("EMP-0001");
        employee.setFirstName("Anita");
        employee.setEmployeeType(EmployeeType.TEACHING);
        employee.setStatus(EmployeeStatus.ACTIVE);
        employee.setJoiningDate(LocalDate.of(2015, 6, 1));
        structure = new SalaryStructure();
        structure.setEmployee(employee);
        structure.setBasicPay(new BigDecimal("45000"));
        structure.setHra(new BigDecimal("18000"));
        structure.setDa(new BigDecimal("9000"));
        structure.setConveyance(new BigDecimal("1600"));
        structure.setOtherAllowances(new BigDecimal("2000"));   // gross 75600
        structure.setPfDeduction(new BigDecimal("5400"));
        structure.setProfessionalTax(new BigDecimal("200"));
        structure.setTds(new BigDecimal("3500"));
        lastMonth = YearMonth.now().minusMonths(1).toString();
    }

    private SalaryPaymentForm form(int working, int paid) {
        SalaryPaymentForm f = new SalaryPaymentForm();
        f.setEmployeeId(1L);
        f.setSalaryMonth(lastMonth);
        f.setWorkingDays(working);
        f.setPaidDays(paid);
        f.setPaymentDate(LocalDate.now());
        f.setPaymentMode(PaymentMode.CASH);
        f.setPaymentReference("ref-1");
        return f;
    }

    private void stubForPayment() {
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        when(employeeRepository.findWithUserById(1L)).thenReturn(Optional.of(employee));
        when(structureRepository.findByEmployeeId(1L)).thenReturn(Optional.of(structure));
    }

    @Test
    void fullMonthIsNotProrated() {
        SalaryComputation c = service.compute(structure, 30, 30);
        assertThat(c.getGross()).isEqualByComparingTo("75600.00");
        assertThat(c.getDeductions()).isEqualByComparingTo("9100.00");
        assertThat(c.getNet()).isEqualByComparingTo("66500.00");
    }

    @Test
    void grossAndPfProratedOtherDeductionsFixed() {
        SalaryComputation c = service.compute(structure, 30, 15);
        assertThat(c.getGross()).isEqualByComparingTo("37800.00");
        assertThat(c.getPf()).isEqualByComparingTo("2700.00");
        assertThat(c.getDeductions()).isEqualByComparingTo("6400.00");   // 2700 + 200 + 3500
        assertThat(c.getNet()).isEqualByComparingTo("31400.00");
    }

    @Test
    void prorationRoundsHalfUpToTwoDecimals() {
        SalaryComputation c = service.compute(structure, 31, 20);
        // 75600 * 20 / 31 = 48774.193... -> 48774.19
        assertThat(c.getGross()).isEqualByComparingTo("48774.19");
        assertThat(c.getGross().scale()).isEqualTo(2);
    }

    @Test
    void netNeverNegative() {
        SalaryComputation c = service.compute(structure, 30, 0);
        assertThat(c.getGross()).isEqualByComparingTo("0.00");
        assertThat(c.getDeductions()).isEqualByComparingTo("0.00");
        assertThat(c.getNet()).isEqualByComparingTo("0.00");
    }

    @Test
    void paidDaysAboveWorkingDaysRejected() {
        stubForPayment();
        assertThatThrownBy(() -> service.pay(form(26, 27))).isInstanceOf(BusinessException.class)
                .hasMessageContaining("cannot exceed working days");
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void paysAndStoresProratedAmounts() {
        stubForPayment();
        when(paymentRepository.findByEmployeeIdAndSalaryMonth(1L, lastMonth)).thenReturn(Optional.empty());
        when(paymentRepository.saveAndFlush(any(SalaryPayment.class))).thenAnswer(inv -> {
            SalaryPayment p = inv.getArgument(0);
            p.setId(50L);
            return p;
        });

        SalaryPayment p = service.pay(form(30, 15));

        assertThat(p.getGrossAmount()).isEqualByComparingTo("37800.00");
        assertThat(p.getDeductions()).isEqualByComparingTo("6400.00");
        assertThat(p.getNetAmount()).isEqualByComparingTo("31400.00");
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(p.getSalaryMonth()).isEqualTo(lastMonth);
        verify(auditService).log(eq("SALARY_PAYMENT"), eq("SalaryPayment"), eq(50L), anyString());
    }

    @Test
    void secondPaymentForSameMonthRejected() {
        stubForPayment();
        SalaryPayment existing = new SalaryPayment();
        existing.setStatus(PaymentStatus.SUCCESS);
        when(paymentRepository.findByEmployeeIdAndSalaryMonth(1L, lastMonth)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.pay(form(30, 30))).isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already been paid");
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void uniqueConstraintRaceBecomesDuplicate() {
        stubForPayment();
        when(paymentRepository.findByEmployeeIdAndSalaryMonth(1L, lastMonth)).thenReturn(Optional.empty());
        when(paymentRepository.saveAndFlush(any(SalaryPayment.class)))
                .thenThrow(new DataIntegrityViolationException("uk_salary_employee_month"));

        assertThatThrownBy(() -> service.pay(form(30, 30))).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void sameIdempotencyKeyReturnsOriginalPayment() {
        SalaryPayment original = new SalaryPayment();
        original.setId(7L);
        original.setEmployee(employee);
        original.setSalaryMonth(lastMonth);
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.of(original));

        assertThat(service.pay(form(30, 30))).isSameAs(original);
        verify(paymentRepository, never()).saveAndFlush(any());
        verify(auditService, never()).log(anyString(), anyString(), any(), anyString());
    }

    @Test
    void idempotencyKeyReusedForOtherMonthRejected() {
        SalaryPayment original = new SalaryPayment();
        original.setEmployee(employee);
        original.setSalaryMonth("2020-01");
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.of(original));

        assertThatThrownBy(() -> service.pay(form(30, 30))).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void futureMonthRejected() {
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        SalaryPaymentForm f = form(30, 30);
        f.setSalaryMonth(YearMonth.now().plusMonths(1).toString());

        assertThatThrownBy(() -> service.pay(f)).isInstanceOf(BusinessException.class).hasMessageContaining("future");
    }

    @Test
    void nonCashRequiresTransactionReference() {
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        SalaryPaymentForm f = form(30, 30);
        f.setPaymentMode(PaymentMode.BANK_TRANSFER);

        assertThatThrownBy(() -> service.pay(f)).isInstanceOf(BusinessException.class).hasMessageContaining("reference");
    }

    @Test
    void defaultsComeFromAttendanceWhenAvailable() {
        YearMonth ym = YearMonth.of(2026, 11);
        when(teacherAttendanceRepository.countByEmployeeAndRange(eq(1L), any(), any())).thenReturn(22L);
        when(teacherAttendanceRepository.countByEmployeeAndStatuses(eq(1L), anyCollection(), any(), any())).thenReturn(20L);
        assertThat(service.defaultPaidDays(1L, ym, 30)).isEqualTo(20);
    }

    @Test
    void defaultsToWorkingDaysWithoutAttendance() {
        when(teacherAttendanceRepository.countByEmployeeAndRange(eq(1L), any(), any())).thenReturn(0L);
        assertThat(service.defaultPaidDays(1L, YearMonth.of(2026, 11), 30)).isEqualTo(30);
    }

    @Test
    void cancelRequiresReasonAndMarksCancelled() {
        assertThatThrownBy(() -> service.cancel(5L, " ")).isInstanceOf(BusinessException.class);

        SalaryPayment p = new SalaryPayment();
        p.setId(5L);
        p.setEmployee(employee);
        p.setSalaryMonth(lastMonth);
        p.setStatus(PaymentStatus.SUCCESS);
        when(paymentRepository.findWithDetailsById(5L)).thenReturn(Optional.of(p));
        when(employeeRepository.findWithUserById(1L)).thenReturn(Optional.of(employee));

        service.cancel(5L, "Wrong account");

        assertThat(p.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        assertThat(p.getRemarks()).contains("Wrong account");
        assertThatThrownBy(() -> service.cancel(5L, "again")).isInstanceOf(BusinessException.class);
    }
}
