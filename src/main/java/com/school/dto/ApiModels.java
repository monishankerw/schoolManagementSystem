package com.school.dto;

import com.school.entity.*;
import com.school.entity.enums.*;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** JSON answers of the REST API. Entities are never returned, so nothing internal (password hashes) can slip out. */
public final class ApiModels {

    private ApiModels() {
    }

    public record PageView<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
        public static <E, T> PageView<T> of(Page<E> p, Function<E, T> map) {
            return new PageView<>(p.getContent().stream().map(map).toList(), p.getNumber(), p.getSize(),
                    p.getTotalElements(), p.getTotalPages());
        }
    }

    /** The password is null when the caller chose it; otherwise it is shown this one time only. */
    public record LoginView(String schoolCode, String username, String temporaryPassword) { }

    public record Created(Long id, String reference) { }

    public record Count(int count) { }

    public record StudentView(Long id, String admissionNo, String name, String firstName, String lastName, Gender gender,
                              LocalDate dateOfBirth, Long sectionId, String className, Integer rollNumber, String phone,
                              String email, LocalDate admissionDate, StudentStatus status, String photoUrl,
                              String parentName, String parentPhone) {
        public static StudentView of(Student s) {
            Parent p = s.getParent();
            return new StudentView(s.getId(), s.getAdmissionNo(), s.getFullName(), s.getFirstName(), s.getLastName(),
                    s.getGender(), s.getDateOfBirth(), s.getSection().getId(), s.getSection().getDisplayName(),
                    s.getRollNumber(), s.getPhone(), s.getEmail(), s.getAdmissionDate(), s.getStatus(), s.getPhotoUrl(),
                    p == null ? null : p.getDisplayName(), p == null ? null : p.getPrimaryPhone());
        }
    }

    public record EmployeeView(Long id, String employeeCode, String name, String firstName, String lastName, Gender gender,
                               String designation, String department, EmployeeType employeeType, String phone, String email,
                               LocalDate joiningDate, EmployeeStatus status) {
        public static EmployeeView of(Employee e) {
            return new EmployeeView(e.getId(), e.getEmployeeCode(), e.getFullName(), e.getFirstName(), e.getLastName(),
                    e.getGender(), e.getDesignation(), e.getDepartment(), e.getEmployeeType(), e.getPhone(), e.getEmail(),
                    e.getJoiningDate(), e.getStatus());
        }
    }

    public record TeacherView(Long id, Long employeeId, String employeeCode, String name, String qualification,
                              String specialization, Integer experienceYears) {
        public static TeacherView of(Teacher t) {
            return new TeacherView(t.getId(), t.getEmployee().getId(), t.getEmployee().getEmployeeCode(), t.getFullName(),
                    t.getQualification(), t.getSpecialization(), t.getExperienceYears());
        }
    }

    public record UserView(Long id, String username, String fullName, String email, String phone, boolean enabled,
                           List<String> roles, LocalDateTime lastLoginAt) {
        public static UserView of(User u) {
            return new UserView(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.getPhone(), u.isEnabled(),
                    u.getRoles().stream().map(Role::getName).sorted().toList(), u.getLastLoginAt());
        }
    }

    public record RequestView(Long id, String type, String name, String phone, String email, String admissionNo,
                              String username, LocalDateTime requestedAt, String match, boolean canApprove, boolean chooseRole) { }

    public record AttendanceView(LocalDate date, AttendanceStatus status, String remarks) {
        public static AttendanceView of(StudentAttendance a) {
            return new AttendanceView(a.getAttendanceDate(), a.getStatus(), a.getRemarks());
        }
    }

    public record AttendanceReportView(Long studentId, String admissionNo, String name, AttendanceSummary summary) {
        public static AttendanceReportView of(AttendanceReportRow r) {
            return new AttendanceReportView(r.getStudent().getId(), r.getStudent().getAdmissionNo(),
                    r.getStudent().getFullName(), r.getSummary());
        }
    }

    public record ExamView(Long id, String name, ExamType examType, Long academicYearId, Long classId, String className,
                           LocalDate startDate, LocalDate endDate, boolean published) {
        public static ExamView of(Exam e) {
            return new ExamView(e.getId(), e.getName(), e.getExamType(), e.getAcademicYear().getId(),
                    e.getSchoolClass().getId(), e.getSchoolClass().getName(), e.getStartDate(), e.getEndDate(), e.isPublished());
        }
    }

    public record MarksStatusView(Long subjectId, String subject, long entered, long total, boolean complete) {
        public static MarksStatusView of(SubjectMarksStatus s) {
            return new MarksStatusView(s.getSubject().getId(), s.getSubject().getName(), s.getEntered(), s.getTotal(), s.isComplete());
        }
    }

    public record ResultView(Long examId, String exam, Long studentId, String admissionNo, String student,
                             BigDecimal totalObtained, BigDecimal totalMax, BigDecimal percentage, String grade,
                             Integer classRank, ResultStatus status) {
        public static ResultView of(Result r) {
            return new ResultView(r.getExam().getId(), r.getExam().getName(), r.getStudent().getId(),
                    r.getStudent().getAdmissionNo(), r.getStudent().getFullName(), r.getTotalObtained(), r.getTotalMax(),
                    r.getPercentage(), r.getGrade(), r.getClassRank(), r.getStatus());
        }
    }

    public record FeeStructureView(Long id, Long classId, String className, Long academicYearId, FeeType feeType,
                                   BigDecimal amount, LocalDate dueDate, String description) {
        public static FeeStructureView of(FeeStructure f) {
            return new FeeStructureView(f.getId(), f.getSchoolClass().getId(), f.getSchoolClass().getName(),
                    f.getAcademicYear().getId(), f.getFeeType(), f.getAmount(), f.getDueDate(), f.getDescription());
        }
    }

    public record DueView(Long feeStructureId, FeeType feeType, LocalDate dueDate, BigDecimal amount, BigDecimal paid,
                          BigDecimal balance, boolean overdue) {
        public static DueView of(FeeDueView d) {
            return new DueView(d.getFeeStructure().getId(), d.getFeeStructure().getFeeType(), d.getFeeStructure().getDueDate(),
                    d.getAmount(), d.getPaid(), d.getBalance(), d.isOverdue());
        }
    }

    public record PaymentView(Long id, Long studentId, String student, FeeType feeType, BigDecimal amount,
                              LocalDate paymentDate, PaymentMode paymentMode, String transactionRef, PaymentStatus status) {
        public static PaymentView of(FeePayment p) {
            return new PaymentView(p.getId(), p.getStudent().getId(), p.getStudent().getFullName(),
                    p.getFeeStructure().getFeeType(), p.getAmount(), p.getPaymentDate(), p.getPaymentMode(),
                    p.getTransactionRef(), p.getStatus());
        }
    }

    public record ReceiptView(Long id, String receiptNo, LocalDateTime issuedAt, PaymentView payment) {
        public static ReceiptView of(FeeReceipt r) {
            return new ReceiptView(r.getId(), r.getReceiptNo(), r.getIssuedAt(), PaymentView.of(r.getPayment()));
        }
    }

    public record PendingFeeView(Long studentId, String admissionNo, String student, String className, BigDecimal totalDue,
                                 BigDecimal totalPaid, BigDecimal balance, long overdueHeads) {
        public static PendingFeeView of(PendingFeeRow r) {
            Student s = r.getStudent();
            return new PendingFeeView(s.getId(), s.getAdmissionNo(), s.getFullName(), s.getSection().getDisplayName(),
                    r.getTotalDue(), r.getTotalPaid(), r.getBalance(), r.getOverdueHeads());
        }
    }

    public record SalaryStructureView(Long employeeId, String employeeCode, String name, BigDecimal basicPay, BigDecimal hra,
                                      BigDecimal da, BigDecimal conveyance, BigDecimal otherAllowances, BigDecimal pfDeduction,
                                      BigDecimal professionalTax, BigDecimal tds, BigDecimal otherDeductions, LocalDate effectiveFrom) {
        public static SalaryStructureView of(SalaryStructure s) {
            Employee e = s.getEmployee();
            return new SalaryStructureView(e.getId(), e.getEmployeeCode(), e.getFullName(), s.getBasicPay(), s.getHra(), s.getDa(),
                    s.getConveyance(), s.getOtherAllowances(), s.getPfDeduction(), s.getProfessionalTax(), s.getTds(),
                    s.getOtherDeductions(), s.getEffectiveFrom());
        }
    }

    public record SalaryPaymentView(Long id, Long employeeId, String name, String salaryMonth, Integer workingDays,
                                    Integer paidDays, BigDecimal gross, BigDecimal deductions, BigDecimal net,
                                    LocalDate paymentDate, PaymentMode paymentMode, PaymentStatus status) {
        public static SalaryPaymentView of(SalaryPayment p) {
            return new SalaryPaymentView(p.getId(), p.getEmployee().getId(), p.getEmployee().getFullName(), p.getSalaryMonth(),
                    p.getWorkingDays(), p.getPaidDays(), p.getGrossAmount(), p.getDeductions(), p.getNetAmount(),
                    p.getPaymentDate(), p.getPaymentMode(), p.getStatus());
        }
    }

    public record PayrollView(Long employeeId, String employeeCode, String name, boolean paid, boolean cancelled,
                              SalaryComputation computation, SalaryPaymentView payment) {
        public static PayrollView of(PayrollRow r) {
            return new PayrollView(r.getEmployee().getId(), r.getEmployee().getEmployeeCode(), r.getEmployee().getFullName(),
                    r.isPaid(), r.isCancelled(), r.getComputation(),
                    r.getPayment() == null ? null : SalaryPaymentView.of(r.getPayment()));
        }
    }

    public record BookView(Long id, String isbn, String title, String author, String publisher, String category, String edition,
                           Integer publishedYear, Integer totalCopies, Integer availableCopies, String rackNumber, BigDecimal price) {
        public static BookView of(Book b) {
            return new BookView(b.getId(), b.getIsbn(), b.getTitle(), b.getAuthor(), b.getPublisher(), b.getCategory(), b.getEdition(),
                    b.getPublishedYear(), b.getTotalCopies(), b.getAvailableCopies(), b.getRackNumber(), b.getPrice());
        }
    }

    public record BookIssueView(Long id, Long bookId, String book, Long studentId, Long employeeId, String borrower,
                                LocalDate issueDate, LocalDate dueDate, LocalDate returnDate, BigDecimal fineAmount,
                                boolean finePaid, BookIssueStatus status) {
        public static BookIssueView of(BookIssue i) {
            Student s = i.getStudent();
            Employee e = i.getEmployee();
            return new BookIssueView(i.getId(), i.getBook().getId(), i.getBook().getTitle(), s == null ? null : s.getId(),
                    e == null ? null : e.getId(), s != null ? s.getFullName() : e == null ? null : e.getFullName(),
                    i.getIssueDate(), i.getDueDate(), i.getReturnDate(), i.getFineAmount(), i.isFinePaid(), i.getStatus());
        }
    }

    public record VehicleView(Long id, String registrationNumber, VehicleType vehicleType, String model, Integer capacity,
                              String driverName, String driverPhone, String driverLicenseNo, LocalDate insuranceExpiry,
                              LocalDate fitnessExpiry, boolean active) {
        public static VehicleView of(Vehicle v) {
            return new VehicleView(v.getId(), v.getRegistrationNumber(), v.getVehicleType(), v.getModel(), v.getCapacity(),
                    v.getDriverName(), v.getDriverPhone(), v.getDriverLicenseNo(), v.getInsuranceExpiry(), v.getFitnessExpiry(), v.isActive());
        }
    }

    public record RouteView(Long id, String routeCode, String name, String startPoint, String endPoint, String stops,
                            BigDecimal distanceKm, BigDecimal monthlyFee, Long vehicleId) {
        public static RouteView of(TransportRoute r) {
            return new RouteView(r.getId(), r.getRouteCode(), r.getName(), r.getStartPoint(), r.getEndPoint(), r.getStops(),
                    r.getDistanceKm(), r.getMonthlyFee(), r.getVehicle() == null ? null : r.getVehicle().getId());
        }
    }

    public record AssignmentView(Long id, Long studentId, String student, Long routeId, String route, String pickupPoint,
                                 LocalDate startDate, LocalDate endDate, boolean active) {
        public static AssignmentView of(StudentTransport t) {
            return new AssignmentView(t.getId(), t.getStudent().getId(), t.getStudent().getFullName(), t.getRoute().getId(),
                    t.getRoute().getName(), t.getPickupPoint(), t.getStartDate(), t.getEndDate(), t.isActive());
        }
    }

    public record SlotView(Long id, Long sectionId, DayOfWeek day, Integer period, LocalTime startTime, LocalTime endTime,
                           Long subjectId, String subject, Long teacherId, String teacher, String roomNo) {
        public static SlotView of(Timetable t) {
            return new SlotView(t.getId(), t.getSection().getId(), t.getDayOfWeek(), t.getPeriodNumber(), t.getStartTime(),
                    t.getEndTime(), t.getSubject().getId(), t.getSubject().getName(),
                    t.getTeacher() == null ? null : t.getTeacher().getId(),
                    t.getTeacher() == null ? null : t.getTeacher().getFullName(), t.getRoomNo());
        }

        public static List<SlotView> of(TimetableGrid grid) {
            return grid.getRows().stream().flatMap(r -> r.getCells().stream()).filter(Objects::nonNull).map(SlotView::of).toList();
        }
    }

    public record NoticeView(Long id, String title, String content, NoticeAudience audience, LocalDate publishDate,
                             LocalDate expiryDate, boolean pinned) {
        public static NoticeView of(Notice n) {
            return new NoticeView(n.getId(), n.getTitle(), n.getContent(), n.getAudience(), n.getPublishDate(),
                    n.getExpiryDate(), n.isPinned());
        }
    }

    public record NotificationView(Long id, String title, String message, String link, boolean seen, LocalDateTime createdAt) {
        public static NotificationView of(Notification n) {
            return new NotificationView(n.getId(), n.getTitle(), n.getMessage(), n.getLink(), n.isSeen(), n.getCreatedAt());
        }
    }

    public record YearView(Long id, String name, LocalDate startDate, LocalDate endDate, boolean current) {
        public static YearView of(AcademicYear y) {
            return new YearView(y.getId(), y.getName(), y.getStartDate(), y.getEndDate(), y.isCurrent());
        }
    }

    public record SchoolView(InstitutionType type, String code, String name, String board, String affiliationNo, String address, String city,
                             String state, String pincode, String phone, String email, String website, String principalName) {
        public static SchoolView of(School s) {
            return new SchoolView(s.getType(), s.getCode(), s.getName(), s.getBoard(), s.getAffiliationNo(), s.getAddress(), s.getCity(),
                    s.getState(), s.getPincode(), s.getPhone(), s.getEmail(), s.getWebsite(), s.getPrincipalName());
        }
    }

    public record AuditView(Long id, LocalDateTime at, String username, String action, String entity, Long entityId, String details) {
        public static AuditView of(AuditLog a) {
            return new AuditView(a.getId(), a.getCreatedAt(), a.getUsername(), a.getAction(), a.getEntityName(), a.getEntityId(), a.getDetails());
        }
    }
}
