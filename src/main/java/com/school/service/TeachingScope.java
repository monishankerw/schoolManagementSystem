package com.school.service;

import com.school.entity.Section;
import com.school.entity.Teacher;
import com.school.repository.SectionRepository;
import com.school.repository.TimetableRepository;
import com.school.security.SecurityUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Which sections a member of staff works with: all of them for the office, the own ones for a teacher. */
@Service
public class TeachingScope {

    private final SectionRepository sections;
    private final TimetableRepository timetable;
    private final TimetableService timetableService;

    public TeachingScope(SectionRepository sections, TimetableRepository timetable, TimetableService timetableService) {
        this.sections = sections;
        this.timetable = timetable;
        this.timetableService = timetableService;
    }

    public static boolean isOffice(SecurityUser user) {
        return user != null && (user.hasRole("OWNER") || user.hasRole("PRINCIPAL"));
    }

    /** As class teacher or by the timetable. */
    @Transactional(readOnly = true)
    public List<Section> sectionsOf(SecurityUser user) {
        List<Section> all = sections.findAllWithDetails();
        if (isOffice(user)) {
            return all;
        }
        Teacher teacher = teacher(user);
        if (teacher == null) {
            return List.of();
        }
        Set<Long> own = new LinkedHashSet<>(classTeacherOf(user));
        timetable.findByTeacher(teacher.getId()).forEach(t -> own.add(t.getSection().getId()));
        return all.stream().filter(s -> own.contains(s.getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<Long> classTeacherOf(SecurityUser user) {
        Teacher teacher = teacher(user);
        return teacher == null ? List.of() : sections.findByClassTeacherId(teacher.getId()).stream().map(Section::getId).toList();
    }

    private Teacher teacher(SecurityUser user) {
        return user == null || !user.hasRole("TEACHER") ? null : timetableService.teacherOfUser(user.getId()).orElse(null);
    }
}
