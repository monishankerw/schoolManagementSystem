package com.school.repository;

import com.school.tenancy.CurrentSchool;
import com.school.entity.BaseEntity;
import com.school.entity.Mark;
import com.school.entity.Notification;
import com.school.entity.StudentAttendance;
import com.school.entity.TeacherAttendance;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Saves whole sheets with one round trip. Hibernate cannot batch inserts for AUTO_INCREMENT ids, so a class of 40
 * students would cost 40 trips to the database.
 *
 * <p>New rows (no id) are inserted in a JDBC batch and do <b>not</b> receive their id or become managed. Rows that
 * already have an id must have been loaded in the current transaction: Hibernate writes their changes on commit.</p>
 */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class BulkSaveRepository {

    private static final int BATCH_SIZE = 500;

    private final JdbcTemplate jdbc;
    private final CurrentSchool currentSchool;

    public BulkSaveRepository(JdbcTemplate jdbc, CurrentSchool currentSchool) {
        this.currentSchool = currentSchool;
        this.jdbc = jdbc;
    }

    public void saveStudentAttendance(List<StudentAttendance> rows) {
        insertNew("insert into student_attendance (student_id, attendance_date, status, remarks, marked_by, "
                + "created_at, updated_at, version) values (?, ?, ?, ?, ?, ?, ?, 0)", rows, (ps, a) -> {
            ps.setLong(1, a.getStudent().getId());
            ps.setDate(2, Date.valueOf(a.getAttendanceDate()));
            ps.setString(3, a.getStatus().name());
            ps.setString(4, a.getRemarks());
            ps.setObject(5, id(a.getMarkedBy()));
            ps.setTimestamp(6, now());
            ps.setTimestamp(7, now());
        });
    }

    public void saveTeacherAttendance(List<TeacherAttendance> rows) {
        insertNew("insert into teacher_attendance (teacher_id, attendance_date, status, check_in, check_out, remarks, "
                + "marked_by, created_at, updated_at, version) values (?, ?, ?, ?, ?, ?, ?, ?, ?, 0)", rows, (ps, a) -> {
            ps.setLong(1, a.getTeacher().getId());
            ps.setDate(2, Date.valueOf(a.getAttendanceDate()));
            ps.setString(3, a.getStatus().name());
            ps.setTime(4, time(a.getCheckIn()));
            ps.setTime(5, time(a.getCheckOut()));
            ps.setString(6, a.getRemarks());
            ps.setObject(7, id(a.getMarkedBy()));
            ps.setTimestamp(8, now());
            ps.setTimestamp(9, now());
        });
    }

    public void saveMarks(List<Mark> rows) {
        insertNew("insert into marks (exam_id, student_id, subject_id, marks_obtained, max_marks, absent, grade, "
                + "remarks, created_at, updated_at, version) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)", rows, (ps, m) -> {
            ps.setLong(1, m.getExam().getId());
            ps.setLong(2, m.getStudent().getId());
            ps.setLong(3, m.getSubject().getId());
            ps.setBigDecimal(4, m.getMarksObtained());
            ps.setBigDecimal(5, m.getMaxMarks());
            ps.setBoolean(6, m.isAbsent());
            ps.setString(7, m.getGrade());
            ps.setString(8, m.getRemarks());
            ps.setTimestamp(9, now());
            ps.setTimestamp(10, now());
        });
    }

    public void saveNotifications(List<Notification> rows) {
        insertNew("insert into notifications (user_id, title, message, link, seen, created_at, updated_at, version) "
                + "values (?, ?, ?, ?, ?, ?, ?, 0)", rows, (ps, n) -> {
            ps.setLong(1, n.getUser().getId());
            ps.setString(2, n.getTitle());
            ps.setString(3, n.getMessage());
            ps.setString(4, n.getLink());
            ps.setBoolean(5, n.isSeen());
            ps.setTimestamp(6, now());
            ps.setTimestamp(7, now());
        });
    }

    private <T extends BaseEntity> void insertNew(String sql, List<T> rows, ParameterizedPreparedStatementSetter<T> setter) {
        List<T> added = rows.stream().filter(BaseEntity::isNew).toList();
        if (!added.isEmpty()) {
            // Hibernate does not see these inserts, so the school (a number, not user input) is added here.
            String withSchool = sql.replaceFirst("\\(", "(school_id, ")
                    .replace("values (", "values (" + currentSchool.resolveCurrentTenantIdentifier() + ", ");
            jdbc.batchUpdate(withSchool, added, BATCH_SIZE, setter);
        }
    }

    private static Long id(BaseEntity e) {
        return e == null ? null : e.getId();
    }

    private static Time time(LocalTime t) {
        return t == null ? null : Time.valueOf(t);
    }

    private static Timestamp now() {
        return Timestamp.valueOf(LocalDateTime.now());
    }
}
