package com.school.service;

import com.school.dto.FeePaymentForm;
import com.school.entity.AcademicYear;
import com.school.entity.FeePayment;
import com.school.entity.FeeReceipt;
import com.school.entity.FeeStructure;
import com.school.entity.SchoolClass;
import com.school.entity.Section;
import com.school.entity.Student;
import com.school.entity.enums.FeeType;
import com.school.entity.enums.PaymentMode;
import com.school.entity.enums.StudentStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.repository.FeePaymentRepository;
import com.school.repository.FeeReceiptRepository;
import com.school.repository.FeeStructureRepository;
import com.school.repository.SchoolClassRepository;
import com.school.repository.StudentRepository;
import com.school.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeeServiceTest {

    @Mock
    com.school.email.EmailEvents emailEvents;

    @Mock FeeStructureRepository structureRepository;
    @Mock FeePaymentRepository paymentRepository;
    @Mock FeeReceiptRepository receiptRepository;
    @Mock StudentRepository studentRepository;
    @Mock SchoolClassRepository classRepository;
    @Mock AcademicYearService academicYearService;
    @Mock CurrentUserService currentUserService;
    @Mock NotificationService notificationService;
    @Mock AuditService auditService;
    @InjectMocks FeeService feeService;

    private Student student;
    private FeeStructure tuition;

    @BeforeEach
    void setUp() {
        SchoolClass cls = new SchoolClass();
        cls.setId(9L);
        cls.setName("Class 8");
        Section section = new Section();
        section.setId(2L);
        section.setName("A");
        section.setSchoolClass(cls);
        student = new Student();
        student.setId(1L);
        student.setFirstName("Rahul");
        student.setAdmissionNo("ADM1");
        student.setSection(section);
        student.setStatus(StudentStatus.ACTIVE);

        AcademicYear year = new AcademicYear();
        year.setId(1L);
        tuition = new FeeStructure();
        tuition.setId(5L);
        tuition.setSchoolClass(cls);
        tuition.setAcademicYear(year);
        tuition.setFeeType(FeeType.TUITION);
        tuition.setAmount(new BigDecimal("30000"));
        tuition.setDueDate(LocalDate.now().plusDays(10));

        lenient().when(studentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(student));
        lenient().when(studentRepository.findWithDetailsById(1L)).thenReturn(Optional.of(student));
        lenient().when(structureRepository.findWithDetailsById(5L)).thenReturn(Optional.of(tuition));
    }

    private FeePaymentForm form(String amount) {
        FeePaymentForm f = new FeePaymentForm();
        f.setStudentId(1L);
        f.setFeeStructureId(5L);
        f.setAmount(new BigDecimal(amount));
        f.setPaymentDate(LocalDate.now());
        f.setPaymentMode(PaymentMode.CASH);
        f.setPaymentReference("ref-1");
        return f;
    }

    @Test
    void collectCreatesPaymentAndReceipt() {
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        when(paymentRepository.totalPaid(1L, 5L)).thenReturn(new BigDecimal("10000"));
        when(paymentRepository.saveAndFlush(any())).thenAnswer(inv -> {
            FeePayment p = inv.getArgument(0);
            p.setId(77L);
            return p;
        });
        when(receiptRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FeeReceipt receipt = feeService.collect(form("20000"));

        assertThat(receipt.getReceiptNo()).endsWith("-000077");
        assertThat(receipt.getPayment().getAmount()).isEqualByComparingTo("20000");
        verify(auditService).log(any(), any(), any(), any());
    }

    @Test
    void sameReferenceReturnsOriginalReceiptWithoutNewPayment() {
        FeePayment existing = new FeePayment();
        existing.setId(10L);
        existing.setStudent(student);
        FeeReceipt receipt = new FeeReceipt();
        receipt.setReceiptNo("RCP-1");
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.of(existing));
        when(receiptRepository.findByPaymentId(10L)).thenReturn(Optional.of(receipt));

        assertThat(feeService.collect(form("100"))).isSameAs(receipt);
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsAmountAboveBalance() {
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        when(paymentRepository.totalPaid(1L, 5L)).thenReturn(new BigDecimal("25000"));
        assertThatThrownBy(() -> feeService.collect(form("5000.01")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("exceeds");
    }

    @Test
    void rejectsWhenFullyPaid() {
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        when(paymentRepository.totalPaid(1L, 5L)).thenReturn(new BigDecimal("30000"));
        assertThatThrownBy(() -> feeService.collect(form("1"))).hasMessageContaining("fully paid");
    }

    @Test
    void rejectsInactiveStudent() {
        student.setStatus(StudentStatus.TRANSFERRED);
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> feeService.collect(form("1"))).hasMessageContaining("active");
    }

    @Test
    void rejectsFeeOfAnotherClass() {
        SchoolClass other = new SchoolClass();
        other.setId(99L);
        tuition.setSchoolClass(other);
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> feeService.collect(form("1"))).hasMessageContaining("does not apply");
    }

    @Test
    void uniqueConstraintViolationBecomesDuplicateError() {
        when(paymentRepository.findByPaymentReference("ref-1")).thenReturn(Optional.empty());
        when(paymentRepository.totalPaid(1L, 5L)).thenReturn(BigDecimal.ZERO);
        when(paymentRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));
        assertThatThrownBy(() -> feeService.collect(form("100"))).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void cannotDeleteStructureWithPayments() {
        when(paymentRepository.existsByFeeStructureId(5L)).thenReturn(true);
        assertThatThrownBy(() -> feeService.deleteStructure(5L)).isInstanceOf(BusinessException.class);
    }
}
