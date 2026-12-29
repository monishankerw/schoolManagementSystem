package com.school.controller;

import com.school.entity.Teacher;
import com.school.entity.TeacherAttendance;
import com.school.entity.enums.AttendanceStatus;
import com.school.repository.TeacherAttendanceRepository;
import com.school.repository.TeacherRepository;
import org.hamcrest.Matchers;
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
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TeacherAttendanceControllerIT {

    @Autowired MockMvc mvc;
    @Autowired TeacherRepository teacherRepository;
    @Autowired TeacherAttendanceRepository attendanceRepository;

    private MockHttpServletRequestBuilder sheet(LocalDate date, AttendanceStatus first) {
        List<Teacher> teachers = teacherRepository.findAllActive();
        MockHttpServletRequestBuilder req = post("/attendance/teachers").with(csrf()).param("date", date.toString());
        for (int i = 0; i < teachers.size(); i++) {
            req.param("rows[" + i + "].teacherId", teachers.get(i).getId().toString())
                    .param("rows[" + i + "].status", i == 0 ? first.name() : "PRESENT")
                    .param("rows[" + i + "].checkIn", "07:50")
                    .param("rows[" + i + "].checkOut", "14:30")
                    .param("rows[" + i + "].remarks", "");
        }
        return req;
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void sheetListsActiveTeachersWithExistingEntries() throws Exception {
        int teachers = teacherRepository.findAllActive().size();
        // Demo data marks everyone PRESENT yesterday
        mvc.perform(get("/attendance/teachers").param("date", LocalDate.now().minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("attendance/teacher-sheet"))
                .andExpect(model().attribute("alreadyMarked", true))
                .andExpect(model().attribute("sheetForm", Matchers.hasProperty("rows", Matchers.hasSize(teachers))));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void saveSheetInsertsThenUpdates() throws Exception {
        LocalDate today = LocalDate.now();
        int teachers = teacherRepository.findAllActive().size();
        mvc.perform(sheet(today, AttendanceStatus.LATE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/attendance/teachers?date=" + today));
        assertThat(attendanceRepository.findByAttendanceDate(today)).hasSize(teachers);

        mvc.perform(sheet(today, AttendanceStatus.ABSENT)).andExpect(status().is3xxRedirection());
        List<TeacherAttendance> rows = attendanceRepository.findByAttendanceDate(today);
        assertThat(rows).hasSize(teachers);
        assertThat(rows.stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count()).isEqualTo(1);
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void futureDateRejected() throws Exception {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        mvc.perform(sheet(tomorrow, AttendanceStatus.PRESENT))
                .andExpect(status().isOk())
                .andExpect(view().name("attendance/teacher-sheet"))
                .andExpect(model().attributeHasFieldErrors("sheetForm", "date"));
        assertThat(attendanceRepository.findByAttendanceDate(tomorrow)).isEmpty();
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void missingStatusFailsValidation() throws Exception {
        Teacher t = teacherRepository.findAllActive().get(0);
        mvc.perform(post("/attendance/teachers").with(csrf()).param("date", LocalDate.now().toString())
                        .param("rows[0].teacherId", t.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("attendance/teacher-sheet"))
                .andExpect(model().attributeHasFieldErrors("sheetForm", "rows[0].status"));
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void monthlyReportAndExport() throws Exception {
        String month = YearMonth.from(LocalDate.now().minusDays(1)).toString();
        mvc.perform(get("/attendance/teachers/report").param("month", month))
                .andExpect(status().isOk())
                .andExpect(view().name("attendance/teacher-report"))
                .andExpect(model().attribute("rows", Matchers.hasItem(Matchers.hasProperty("present", Matchers.greaterThanOrEqualTo(1L)))));
        mvc.perform(get("/attendance/teachers/report/export").param("month", month))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherForbidden() throws Exception {
        mvc.perform(get("/attendance/teachers")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void accountantForbidden() throws Exception {
        mvc.perform(get("/attendance/teachers/report")).andExpect(status().isForbidden());
        mvc.perform(sheet(LocalDate.now(), AttendanceStatus.PRESENT)).andExpect(status().isForbidden());
    }
}
