package com.school.service;

import com.school.email.EmailEvents;
import com.school.dto.FeeDueView;
import com.school.dto.FeePaymentForm;
import com.school.dto.FeeStructureForm;
import com.school.dto.PendingFeeRow;
import com.school.entity.AcademicYear;
import com.school.entity.FeePayment;
import com.school.entity.FeeReceipt;
import com.school.entity.FeeStructure;
import com.school.entity.Student;
import com.school.entity.enums.PaymentMode;
import com.school.entity.enums.PaymentStatus;
import com.school.entity.enums.StudentStatus;
import com.school.exception.BusinessException;
import com.school.exception.DuplicateResourceException;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.FeePaymentRepository;
import com.school.repository.FeeReceiptRepository;
import com.school.repository.FeeStructureRepository;
import com.school.repository.SchoolClassRepository;
import com.school.repository.StudentRepository;
import com.school.security.CurrentUserService;
import com.school.utility.ReferenceGenerator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Fee structure and fee collection.
 *
 * <p>Duplicate payments are prevented at three levels: (1) every payment form carries a unique idempotency key
 * ({@code paymentReference}) protected by a unique index, so a double-submit returns the original payment;
 * (2) the student row is locked (SELECT ... FOR UPDATE) while the outstanding balance is checked, so two cashiers
 * cannot both collect the last instalment; (3) the external transaction reference is unique per payment mode.</p>
 */
@Service
public class FeeService {

    private final FeeStructureRepository structureRepository;
    private final FeePaymentRepository paymentRepository;
    private final FeeReceiptRepository receiptRepository;
    private final StudentRepository studentRepository;
    private final SchoolClassRepository classRepository;
    private final AcademicYearService academicYearService;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final EmailEvents emailEvents;

    public FeeService(FeeStructureRepository structureRepository, FeePaymentRepository paymentRepository,
                      FeeReceiptRepository receiptRepository, StudentRepository studentRepository,
                      SchoolClassRepository classRepository, AcademicYearService academicYearService,
                      CurrentUserService currentUserService, NotificationService notificationService,
                      AuditService auditService, EmailEvents emailEvents) {
        this.emailEvents = emailEvents;
        this.structureRepository = structureRepository;
        this.paymentRepository = paymentRepository;
        this.receiptRepository = receiptRepository;
        this.studentRepository = studentRepository;
        this.classRepository = classRepository;
        this.academicYearService = academicYearService;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    // ---------- Fee structure ----------

    @Transactional(readOnly = true)
    public List<FeeStructure> structures(Long yearId, Long classId) {
        return structureRepository.search(yearId, classId);
    }

    @Transactional(readOnly = true)
    public FeeStructure getStructure(Long id) {
        return structureRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fee structure", id));
    }

    @Transactional
    public FeeStructure saveStructure(FeeStructureForm form) {
        boolean dup = form.getId() == null
                ? structureRepository.existsBySchoolClassIdAndAcademicYearIdAndFeeType(
                        form.getClassId(), form.getAcademicYearId(), form.getFeeType())
                : structureRepository.existsBySchoolClassIdAndAcademicYearIdAndFeeTypeAndIdNot(
                        form.getClassId(), form.getAcademicYearId(), form.getFeeType(), form.getId());
        if (dup) {
            throw new DuplicateResourceException("A " + form.getFeeType() + " fee already exists for this class and year.");
        }
        FeeStructure fs = form.getId() == null ? new FeeStructure() : getStructure(form.getId());
        if (!fs.isNew() && paymentRepository.existsByFeeStructureId(fs.getId())
                && form.getAmount().compareTo(fs.getAmount()) < 0) {
            throw new BusinessException("Payments exist for this fee; the amount can only be increased.");
        }
        fs.setSchoolClass(classRepository.findById(form.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class", form.getClassId())));
        fs.setAcademicYear(academicYearService.get(form.getAcademicYearId()));
        fs.setFeeType(form.getFeeType());
        fs.setAmount(form.getAmount());
        fs.setDueDate(form.getDueDate());
        fs.setDescription(form.getDescription());
        FeeStructure saved = structureRepository.save(fs);
        auditService.log(form.getId() == null ? "CREATE" : "UPDATE", "FeeStructure", saved.getId(),
                saved.getFeeType() + " " + saved.getAmount() + " for class " + saved.getSchoolClass().getName());
        return saved;
    }

    @Transactional
    public void deleteStructure(Long id) {
        FeeStructure fs = getStructure(id);
        if (paymentRepository.existsByFeeStructureId(id)) {
            throw new BusinessException("Payments have been collected against this fee; it cannot be deleted.");
        }
        structureRepository.delete(fs);
        auditService.log("DELETE", "FeeStructure", id, fs.getFeeType() + " " + fs.getSchoolClass().getName());
    }

    // ---------- Student dues ----------

    /** Fee heads of the student's class for the current academic year with paid and pending amounts. */
    @Transactional(readOnly = true)
    public List<FeeDueView> duesForStudent(Student student) {
        AcademicYear year = academicYearService.findCurrent().orElse(null);
        if (year == null) {
            return List.of();
        }
        List<FeeStructure> heads = structureRepository.findByClassAndYear(
                student.getSection().getSchoolClass().getId(), year.getId());
        Map<Long, BigDecimal> paid = new HashMap<>();
        for (Object[] row : paymentRepository.totalPaidPerStructure(student.getId())) {
            paid.put((Long) row[0], (BigDecimal) row[1]);
        }
        return heads.stream().map(h -> new FeeDueView(h, paid.get(h.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public List<FeePayment> paymentsOf(Long studentId) {
        return paymentRepository.findByStudentId(studentId);
    }

    // ---------- Collection ----------

    @Transactional
    public FeeReceipt collect(FeePaymentForm form) {
        // (1) Idempotency: the same form submitted twice returns the first receipt.
        FeePayment existing = paymentRepository.findByPaymentReference(form.getPaymentReference()).orElse(null);
        if (existing != null) {
            if (!existing.getStudent().getId().equals(form.getStudentId())) {
                throw new DuplicateResourceException("Payment reference already used.");
            }
            return receiptRepository.findByPaymentId(existing.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Receipt for payment", existing.getId()));
        }

        // (2) Serialise concurrent collections for the same student.
        Student student = studentRepository.findByIdForUpdate(form.getStudentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student", form.getStudentId()));
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw new BusinessException("Fees can only be collected for active students.");
        }
        FeeStructure fs = getStructure(form.getFeeStructureId());
        Long studentClassId = studentRepository.findWithDetailsById(student.getId())
                .map(s -> s.getSection().getSchoolClass().getId()).orElseThrow();
        if (!fs.getSchoolClass().getId().equals(studentClassId)) {
            throw new BusinessException("This fee does not apply to the student's class.");
        }
        BigDecimal alreadyPaid = paymentRepository.totalPaid(student.getId(), fs.getId());
        BigDecimal balance = fs.getAmount().subtract(alreadyPaid);
        if (balance.signum() <= 0) {
            throw new BusinessException("This fee is already fully paid.");
        }
        if (form.getAmount().compareTo(balance) > 0) {
            throw new BusinessException("Amount exceeds the pending balance of Rs. " + balance.toPlainString() + ".");
        }

        FeePayment payment = new FeePayment();
        payment.setStudent(student);
        payment.setFeeStructure(fs);
        payment.setAmount(form.getAmount());
        payment.setPaymentDate(form.getPaymentDate());
        payment.setPaymentMode(form.getPaymentMode());
        payment.setPaymentReference(form.getPaymentReference());
        payment.setTransactionRef(form.getPaymentMode() == PaymentMode.CASH || !StringUtils.hasText(form.getTransactionRef())
                ? null : form.getTransactionRef().trim().toUpperCase());
        payment.setRemarks(form.getRemarks());
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setCollectedBy(currentUserService.currentUserReference());
        try {
            // (3) Unique constraints are checked here, inside the transaction.
            payment = paymentRepository.saveAndFlush(payment);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("A payment with this reference or transaction id already exists.");
        }

        FeeReceipt receipt = new FeeReceipt();
        receipt.setPayment(payment);
        receipt.setReceiptNo(ReferenceGenerator.receiptNo(payment.getPaymentDate(), payment.getId()));
        receipt.setIssuedAt(LocalDateTime.now());
        receipt.setIssuedBy(payment.getCollectedBy());
        receipt = receiptRepository.save(receipt);

        auditService.log("FEE_PAYMENT", "FeePayment", payment.getId(), "Collected " + payment.getAmount() + " "
                + payment.getPaymentMode() + " from " + student.getAdmissionNo() + " receipt " + receipt.getReceiptNo());
        Student detailed = studentRepository.findWithDetailsById(student.getId()).orElse(student);
        emailEvents.feePaymentReceived(detailed, receipt);
        if (detailed.getParent() != null && detailed.getParent().getUser() != null) {
            notificationService.notify(detailed.getParent().getUser(), "Fee payment received",
                    "Rs. " + payment.getAmount().toPlainString() + " received for " + detailed.getFullName()
                            + " (" + fs.getFeeType() + "). Receipt " + receipt.getReceiptNo(), "/portal/fees");
        }
        return receipt;
    }

    @Transactional
    public void cancelPayment(Long paymentId, String reason) {
        FeePayment payment = paymentRepository.findWithDetailsById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        if (payment.getStatus() == PaymentStatus.CANCELLED) {
            throw new BusinessException("Payment is already cancelled.");
        }
        if (!StringUtils.hasText(reason)) {
            throw new BusinessException("A reason is required to cancel a payment.");
        }
        payment.setStatus(PaymentStatus.CANCELLED);
        String note = "Cancelled: " + reason.trim() + (payment.getRemarks() != null ? " | " + payment.getRemarks() : "");
        payment.setRemarks(note.length() > 255 ? note.substring(0, 255) : note);
        auditService.log("FEE_CANCEL", "FeePayment", paymentId, "Cancelled payment of " + payment.getAmount()
                + " reason: " + reason);
    }

    @Transactional(readOnly = true)
    public Page<FeePayment> searchPayments(String q, LocalDate from, LocalDate to, Pageable pageable) {
        return paymentRepository.search(q, from, to, pageable);
    }

    @Transactional(readOnly = true)
    public FeePayment getPayment(Long id) {
        return paymentRepository.findWithDetailsById(id).orElseThrow(() -> new ResourceNotFoundException("Payment", id));
    }

    @Transactional(readOnly = true)
    public FeeReceipt getReceipt(Long id) {
        return receiptRepository.findWithDetailsById(id).orElseThrow(() -> new ResourceNotFoundException("Receipt", id));
    }

    @Transactional(readOnly = true)
    public FeeReceipt receiptForPayment(Long paymentId) {
        FeeReceipt r = receiptRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Receipt for payment", paymentId));
        return getReceipt(r.getId());
    }

    // ---------- Pending fees ----------

    /** Active students (optionally of one class) whose current-year fees are not fully paid, largest balance first. */
    @Transactional(readOnly = true)
    public List<PendingFeeRow> pendingFees(Long classId) {
        AcademicYear year = academicYearService.findCurrent().orElse(null);
        if (year == null) {
            return List.of();
        }
        Map<Long, List<FeeStructure>> headsByClass = structureRepository.search(year.getId(), classId).stream()
                .collect(Collectors.groupingBy(f -> f.getSchoolClass().getId()));
        Map<Long, Map<Long, BigDecimal>> paid = new HashMap<>();
        for (Object[] row : paymentRepository.paidPerStudentAndStructure(year.getId())) {
            paid.computeIfAbsent((Long) row[0], k -> new HashMap<>()).put((Long) row[1], (BigDecimal) row[2]);
        }
        List<PendingFeeRow> rows = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (Map.Entry<Long, List<FeeStructure>> entry : headsByClass.entrySet()) {
            for (Student s : studentRepository.findActiveByClass(entry.getKey())) {
                Map<Long, BigDecimal> paidByHead = paid.getOrDefault(s.getId(), Map.of());
                BigDecimal due = BigDecimal.ZERO;
                BigDecimal paidTotal = BigDecimal.ZERO;
                long overdue = 0;
                for (FeeStructure h : entry.getValue()) {
                    BigDecimal p = paidByHead.getOrDefault(h.getId(), BigDecimal.ZERO);
                    due = due.add(h.getAmount());
                    paidTotal = paidTotal.add(p.min(h.getAmount()));
                    if (p.compareTo(h.getAmount()) < 0 && h.getDueDate().isBefore(today)) {
                        overdue++;
                    }
                }
                if (paidTotal.compareTo(due) < 0) {
                    rows.add(new PendingFeeRow(s, due, paidTotal, overdue));
                }
            }
        }
        rows.sort(Comparator.comparing(PendingFeeRow::getBalance).reversed());
        return rows;
    }
}
