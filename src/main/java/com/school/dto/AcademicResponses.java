package com.school.dto;

import com.school.entity.SchoolClass;
import com.school.entity.Section;
import com.school.entity.Subject;
import com.school.entity.Teacher;

import java.math.BigDecimal;

/** JSON views for the academics API (records: used only by the API, never by JSP). */
public final class AcademicResponses {

    private AcademicResponses() {
    }

    public record ClassResponse(Long id, String name, Integer numericLevel, String description) {
        public static ClassResponse of(SchoolClass c) {
            return new ClassResponse(c.getId(), c.getName(), c.getNumericLevel(), c.getDescription());
        }
    }

    public record SectionResponse(Long id, String name, Long classId, String className, String displayName,
                                  Long classTeacherId, String classTeacherName, Integer capacity, String roomNo) {
        public static SectionResponse of(Section s) {
            Teacher t = s.getClassTeacher();
            return new SectionResponse(s.getId(), s.getName(), s.getSchoolClass().getId(), s.getSchoolClass().getName(),
                    s.getDisplayName(), t == null ? null : t.getId(), t == null ? null : t.getFullName(),
                    s.getCapacity(), s.getRoomNo());
        }
    }

    public record SubjectResponse(Long id, String name, String code, Long classId, String className,
                                  BigDecimal maxMarks, BigDecimal passMarks) {
        public static SubjectResponse of(Subject s) {
            return new SubjectResponse(s.getId(), s.getName(), s.getCode(), s.getSchoolClass().getId(),
                    s.getSchoolClass().getName(), s.getMaxMarks(), s.getPassMarks());
        }
    }

    public record TeacherOption(Long id, String name) {
        public static TeacherOption of(Teacher t) {
            return new TeacherOption(t.getId(), t.getFullName());
        }
    }
}
