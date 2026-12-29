package com.school.service;

import com.school.dto.DashboardStats;
import com.school.entity.enums.Gender;
import com.school.repository.FeePaymentRepository;
import com.school.repository.StudentAttendanceRepository;
import com.school.repository.StudentRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Aggregated figures for the admin dashboard. Every query is a trip to the database, so the single figures are read
 * with one statement and the charts with one grouped query each.
 */
@Service
public class DashboardService {

    /** Works on MySQL and H2. The order matches the reads in {@link #fillTotals}. */
    private static final String TOTALS = """
            select
              (select count(*) from teachers t join employees e on e.id = t.employee_id where e.status = 'ACTIVE' and t.school_id = :schoolId),
              (select count(*) from employees where status = 'ACTIVE' and school_id = :schoolId),
              (select count(*) from classes where school_id = :schoolId),
              (select coalesce(sum(p.amount), 0) from fee_payments p join fee_structure f on f.id = p.fee_structure_id
                where p.status = 'SUCCESS' and p.school_id = :schoolId and f.academic_year_id = :yearId),
              (select coalesce(sum(f.amount), 0) from fee_structure f join sections sec on sec.class_id = f.class_id
                join students s on s.section_id = sec.id where s.status = 'ACTIVE' and s.school_id = :schoolId and f.academic_year_id = :yearId),
              (select count(*) from book_issues where status = 'ISSUED' and school_id = :schoolId),
              (select count(*) from book_issues where status = 'ISSUED' and due_date < :today and school_id = :schoolId),
              (select count(*) from student_transport where active = true and school_id = :schoolId)
            """;

    private final StudentRepository studentRepository;
    private final FeePaymentRepository feePaymentRepository;
    private final StudentAttendanceRepository attendanceRepository;
    private final AcademicYearService academicYearService;
    private final EntityManager em;
    private final SchoolContext schoolContext;

    public DashboardService(StudentRepository studentRepository, FeePaymentRepository feePaymentRepository,
                            StudentAttendanceRepository attendanceRepository, AcademicYearService academicYearService,
                            EntityManager em, SchoolContext schoolContext) {
        this.schoolContext = schoolContext;
        this.studentRepository = studentRepository;
        this.feePaymentRepository = feePaymentRepository;
        this.attendanceRepository = attendanceRepository;
        this.academicYearService = academicYearService;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public DashboardStats stats() {
        DashboardStats s = new DashboardStats();
        LocalDate today = LocalDate.now();
        fillTotals(s, today);
        fillFees(s, today);
        fillStudents(s);
        fillAttendance(s, today);
        return s;
    }

    private void fillTotals(DashboardStats s, LocalDate today) {
        long yearId = academicYearService.findCurrent().map(y -> y.getId()).orElse(-1L);
        Object[] row = (Object[]) em.createNativeQuery(TOTALS)
                .setParameter("schoolId", schoolContext.currentSchoolId()).setParameter("yearId", yearId).setParameter("today", today).getSingleResult();
        s.setTotalTeachers(number(row[0]));
        s.setTotalEmployees(number(row[1]));
        s.setTotalClasses(number(row[2]));
        s.setFeesCollectedYear((BigDecimal) row[3]);
        s.setFeesExpectedYear((BigDecimal) row[4]);
        s.setBooksIssued(number(row[5]));
        s.setBooksOverdue(number(row[6]));
        s.setTransportStudents(number(row[7]));
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    /** Fee collection for the last six months; the last one is the current month. */
    private void fillFees(DashboardStats s, LocalDate today) {
        YearMonth end = YearMonth.from(today);
        YearMonth start = end.minusMonths(5);
        Map<YearMonth, BigDecimal> totals = new LinkedHashMap<>();
        for (YearMonth m = start; !m.isAfter(end); m = m.plusMonths(1)) {
            totals.put(m, BigDecimal.ZERO);
        }
        for (Object[] row : feePaymentRepository.amountsBetween(start.atDay(1), end.atEndOfMonth())) {
            totals.merge(YearMonth.from((LocalDate) row[0]), (BigDecimal) row[1], BigDecimal::add);
        }
        s.setFeesCollectedMonth(totals.get(end));
        List<String> labels = new ArrayList<>();
        totals.keySet().forEach(m -> labels.add(m.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + m.getYear() % 100));
        s.setFeeMonths(labels);
        s.setFeeMonthTotals(totals.values().stream().map(v -> v.setScale(0, RoundingMode.HALF_UP)).toList());
    }

    /** Active students in total, per class and per gender. */
    private void fillStudents(DashboardStats s) {
        long total = 0;
        Map<String, Long> byClass = new LinkedHashMap<>();
        Map<Gender, Long> byGender = new EnumMap<>(Gender.class);
        for (Object[] row : studentRepository.countActiveByClassAndGender()) {
            long count = (Long) row[2];
            total += count;
            byClass.merge((String) row[0], count, Long::sum);
            byGender.merge((Gender) row[1], count, Long::sum);
        }
        s.setTotalStudents(total);
        s.setClassLabels(List.copyOf(byClass.keySet()));
        s.setClassCounts(List.copyOf(byClass.values()));
        s.setGenderLabels(byGender.keySet().stream()
                .map(g -> g.name().charAt(0) + g.name().substring(1).toLowerCase()).toList());
        s.setGenderCounts(List.copyOf(byGender.values()));
    }

    /** Today's attendance and the percentage for the last 14 days on which attendance was taken. */
    private void fillAttendance(DashboardStats s, LocalDate today) {
        List<String> days = new ArrayList<>();
        List<Double> percents = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
        for (Object[] row : attendanceRepository.dailySummary(today.minusDays(20), today)) {
            long total = number(row[1]);
            long present = row[2] == null ? 0 : number(row[2]);
            double percent = total == 0 ? 0 : Math.round(present * 1000.0 / total) / 10.0;
            days.add(((LocalDate) row[0]).format(fmt));
            percents.add(percent);
            if (today.equals(row[0])) {
                s.setAttendanceMarkedToday(total);
                s.setAttendanceTodayPercent(percent);
            }
        }
        int from = Math.max(0, days.size() - 14);
        s.setAttendanceDays(days.subList(from, days.size()));
        s.setAttendancePercents(percents.subList(from, percents.size()));
    }
}
