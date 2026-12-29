package com.school.repository;

import com.school.entity.TeacherAttendance;
import com.school.entity.enums.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface TeacherAttendanceRepository extends JpaRepository<TeacherAttendance, Long> {

    List<TeacherAttendance> findByAttendanceDate(LocalDate date);

    @Query("select a from TeacherAttendance a join fetch a.teacher t join fetch t.employee "
            + "where a.attendanceDate between :from and :to order by a.attendanceDate")
    List<TeacherAttendance> findByRange(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select count(a) from TeacherAttendance a where a.teacher.employee.id = :employeeId and a.status in :statuses "
            + "and a.attendanceDate between :from and :to")
    long countByEmployeeAndStatuses(@Param("employeeId") Long employeeId,
                                    @Param("statuses") Collection<AttendanceStatus> statuses,
                                    @Param("from") LocalDate from, @Param("to") LocalDate to);

    long countByAttendanceDateAndStatusIn(LocalDate date, Collection<AttendanceStatus> statuses);

    @Query("select a from TeacherAttendance a join fetch a.teacher t where a.attendanceDate = :date")
    List<TeacherAttendance> findByDateWithTeacher(@Param("date") LocalDate date);

    /** Rows of [teacherId, status, count] for the given date range. */
    @Query("select a.teacher.id, a.status, count(a) from TeacherAttendance a "
            + "where a.attendanceDate between :from and :to group by a.teacher.id, a.status")
    List<Object[]> countByTeacherAndStatus(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Rows of [employeeId, status, count] for the given date range. */
    @Query("select a.teacher.employee.id, a.status, count(a) from TeacherAttendance a "
            + "where a.attendanceDate between :from and :to group by a.teacher.employee.id, a.status")
    List<Object[]> countByEmployeeAndStatus(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select count(a) from TeacherAttendance a where a.teacher.employee.id = :employeeId "
            + "and a.attendanceDate between :from and :to")
    long countByEmployeeAndRange(@Param("employeeId") Long employeeId,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to);
}
