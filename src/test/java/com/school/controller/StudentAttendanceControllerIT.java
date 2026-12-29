package com.school.controller;

import com.school.entity.Section;
import com.school.entity.Student;
import com.school.entity.StudentAttendance;
import com.school.entity.User;
import com.school.entity.enums.AttendanceStatus;
import com.school.repository.NotificationRepository;
import com.school.repository.SectionRepository;
import com.school.repository.StudentAttendanceRepository;
import com.school.repository.StudentRepository;
import com.school.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudentAttendanceControllerIT {

    @Autowired MockMvc mvc;
    @Autowired SectionRepository sectionRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired StudentAttendanceRepository attendanceRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired UserRepository userRepository;

    private Section section8A;
    private List<Student> students;

    @BeforeEach
    void setUp() {
        section8A = sectionRepository.findAllWithDetails().stream()
                .filter(s -> s.getSchoolClass().getName().equals("Class 8") && s.getName().equals("A"))
                .findFirst().orElseThrow();
        students = studentRepository.findActiveBySection(section8A.getId());
        assertThat(students).isNotEmpty();
    }

    private MockHttpServletRequestBuilder sheet(LocalDate date, AttendanceStatus first, Long extraStudentId) {
        MockHttpServletRequestBuilder req = post("/attendance/students").with(csrf())
                .param("sectionId", section8A.getId().toString())
                .param("date", date.toString());
        for (int i = 0; i < students.size(); i++) {
            req.param("rows[" + i + "].studentId", students.get(i).getId().toString())
                    .param("rows[" + i + "].status", (i == 0 ? first : AttendanceStatus.PRESENT).name())
                    .param("rows[" + i + "].remarks", i == 0 ? "note" : "");
        }
        if (extraStudentId != null) {
            int i = students.size();
            req.param("rows[" + i + "].studentId", extraStudentId.toString()).param("rows[" + i + "].status", "PRESENT");
        }
        return req;
    }

    private List<StudentAttendance> today() {
        return attendanceRepository.findByDateAndStudentIds(LocalDate.now(), students.stream().map(Student::getId).toList());
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void showsSheetPrefilledWithPresent() throws Exception {
        mvc.perform(get("/attendance/students").param("sectionId", section8A.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("attendance/student-sheet"))
                .andExpect(model().attributeExists("attendanceSheetForm", "classes", "sections", "statuses"));
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void savesSheetAndResaveUpdatesInsteadOfDuplicating() throws Exception {
        mvc.perform(sheet(LocalDate.now(), AttendanceStatus.PRESENT, null))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/attendance/students?sectionId=*"));
        assertThat(today()).hasSize(students.size());

        mvc.perform(sheet(LocalDate.now(), AttendanceStatus.LATE, null)).andExpect(status().is3xxRedirection());
        List<StudentAttendance> rows = today();
        assertThat(rows).hasSize(students.size());
        StudentAttendance first = rows.stream().filter(a -> a.getStudent().getId().equals(students.get(0).getId()))
                .findFirst().orElseThrow();
        assertThat(first.getStatus()).isEqualTo(AttendanceStatus.LATE);
        assertThat(first.getRemarks()).isEqualTo("note");
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void absenceNotifiesParentUser() throws Exception {
        Student first = studentRepository.findWithDetailsById(students.get(0).getId()).orElseThrow();
        User parentUser = first.getParent() != null ? first.getParent().getUser() : null;
        long before = parentUser == null ? 0 : notificationRepository.countByUserIdAndSeenFalse(parentUser.getId());

        mvc.perform(sheet(LocalDate.now(), AttendanceStatus.ABSENT, null)).andExpect(status().is3xxRedirection());

        if (parentUser != null) {
            assertThat(notificationRepository.countByUserIdAndSeenFalse(parentUser.getId())).isEqualTo(before + 1);
        }
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void rejectsStudentFromAnotherSection() throws Exception {
        Long otherStudent = studentRepository.findAll().stream()
                .filter(s -> !s.getSection().getId().equals(section8A.getId())).findFirst().orElseThrow().getId();
        mvc.perform(sheet(LocalDate.now(), AttendanceStatus.PRESENT, otherStudent))
                .andExpect(status().isUnprocessableEntity());
        assertThat(today()).isEmpty();
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void rejectsFutureDate() throws Exception {
        mvc.perform(sheet(LocalDate.now().plusDays(2), AttendanceStatus.PRESENT, null))
                .andExpect(status().isOk())
                .andExpect(view().name("attendance/student-sheet"))
                .andExpect(model().attributeHasFieldErrors("attendanceSheetForm", "date"));
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void monthlyReport() throws Exception {
        mvc.perform(get("/attendance/students/report").param("sectionId", section8A.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("attendance/student-report"))
                .andExpect(model().attributeExists("report"));
        mvc.perform(get("/attendance/students/report/export").param("sectionId", section8A.getId().toString()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void accountantForbidden() throws Exception {
        mvc.perform(get("/attendance/students")).andExpect(status().isForbidden());
        mvc.perform(sheet(LocalDate.now(), AttendanceStatus.PRESENT, null)).andExpect(status().isForbidden());
        assertThat(today()).isEmpty();
    }
}
