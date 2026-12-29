package com.school.controller;

import com.school.dto.TimetableGrid;
import com.school.entity.Section;
import com.school.entity.Subject;
import com.school.entity.Teacher;
import com.school.entity.Timetable;
import com.school.repository.SectionRepository;
import com.school.repository.SubjectRepository;
import com.school.repository.TeacherRepository;
import com.school.repository.TimetableRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TimetableControllerIT {

    @Autowired MockMvc mvc;
    @Autowired SectionRepository sectionRepository;
    @Autowired SubjectRepository subjectRepository;
    @Autowired TeacherRepository teacherRepository;
    @Autowired TimetableRepository timetableRepository;

    private Section s8A;
    private Section s8B;
    private Section s6A;
    private Subject math8;
    private Teacher anita;

    @BeforeEach
    void setUp() {
        List<Section> sections = sectionRepository.findAllWithDetails();
        s8A = find(sections, "Class 8", "A");
        s8B = find(sections, "Class 8", "B");
        s6A = find(sections, "Class 6", "A");
        math8 = subjectRepository.findByClassId(s8A.getSchoolClass().getId()).stream()
                .filter(s -> s.getCode().equals("MAT")).findFirst().orElseThrow();
        anita = teacherRepository.findAllActive().stream()
                .filter(t -> t.getEmployee().getEmployeeCode().equals("EMP-0001")).findFirst().orElseThrow();
    }

    private static Section find(List<Section> sections, String cls, String name) {
        return sections.stream().filter(s -> s.getSchoolClass().getName().equals(cls) && s.getName().equals(name))
                .findFirst().orElseThrow();
    }

    private MockHttpServletRequestBuilder entry(Section section, DayOfWeek day, int period, Long subjectId, Long teacherId) {
        return entry(section, day, period, subjectId, teacherId, "08:40");
    }

    private MockHttpServletRequestBuilder entry(Section section, DayOfWeek day, int period, Long subjectId, Long teacherId,
                                                String endTime) {
        MockHttpServletRequestBuilder req = post("/timetable").with(csrf())
                .param("sectionId", section.getId().toString())
                .param("dayOfWeek", day.name())
                .param("periodNumber", String.valueOf(period))
                .param("startTime", "08:00").param("endTime", endTime)
                .param("subjectId", subjectId.toString())
                .param("roomNo", "201");
        if (teacherId != null) {
            req.param("teacherId", teacherId.toString());
        }
        return req;
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherSeesSectionGrid() throws Exception {
        mvc.perform(get("/timetable").param("sectionId", s8A.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("timetable/grid"))
                .andExpect(model().attributeExists("grid", "sections", "teachers"))
                .andExpect(result -> {
                    TimetableGrid grid = (TimetableGrid) result.getModelAndView().getModel().get("grid");
                    assertThat(grid.get(DayOfWeek.MONDAY, 1)).isNotNull();
                    assertThat(grid.get(DayOfWeek.MONDAY, 1).getSubject().getCode()).isEqualTo("MAT");
                });
        mvc.perform(get("/timetable/teacher/" + anita.getId())).andExpect(status().isOk())
                .andExpect(model().attribute("mode", "teacher"));
    }

    @Test
    @WithUserDetails("teacher")
    void myTimetableForLinkedTeacher() throws Exception {
        mvc.perform(get("/timetable/my"))
                .andExpect(status().isOk())
                .andExpect(view().name("timetable/grid"))
                .andExpect(model().attribute("mode", "my"))
                .andExpect(result -> {
                    TimetableGrid grid = (TimetableGrid) result.getModelAndView().getModel().get("grid");
                    assertThat(grid.getEntryCount()).isGreaterThanOrEqualTo(1);
                });
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void createEditDeleteEntry() throws Exception {
        mvc.perform(entry(s8A, DayOfWeek.TUESDAY, 1, math8.getId(), anita.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/timetable?sectionId=" + s8A.getId()));
        Timetable created = timetableRepository.findBySection(s8A.getId()).stream()
                .filter(t -> t.getDayOfWeek() == DayOfWeek.TUESDAY && t.getPeriodNumber() == 1).findFirst().orElseThrow();

        mvc.perform(get("/timetable/" + created.getId() + "/edit")).andExpect(status().isOk())
                .andExpect(view().name("timetable/form"));

        mvc.perform(post("/timetable/" + created.getId()).with(csrf())
                        .param("sectionId", s8A.getId().toString()).param("dayOfWeek", "TUESDAY")
                        .param("periodNumber", "1").param("startTime", "08:00").param("endTime", "08:45")
                        .param("subjectId", math8.getId().toString()).param("teacherId", anita.getId().toString()))
                .andExpect(status().is3xxRedirection());
        assertThat(timetableRepository.findById(created.getId()).orElseThrow().getEndTime().toString()).isEqualTo("08:45");

        mvc.perform(post("/timetable/" + created.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(timetableRepository.findById(created.getId())).isEmpty();
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void clashesAndMismatchesRejected() throws Exception {
        long before = timetableRepository.count();
        // section slot taken (demo: Class 8 A Monday period 1)
        mvc.perform(entry(s8A, DayOfWeek.MONDAY, 1, math8.getId(), null)).andExpect(status().isUnprocessableEntity());
        // teacher busy (Anita teaches 8 A on Monday period 1)
        mvc.perform(entry(s8B, DayOfWeek.MONDAY, 1, math8.getId(), anita.getId())).andExpect(status().isUnprocessableEntity());
        // Class 8 subject in a Class 6 section
        mvc.perform(entry(s6A, DayOfWeek.MONDAY, 1, math8.getId(), null)).andExpect(status().isUnprocessableEntity());
        // end time not after start: field error on the form
        mvc.perform(entry(s8B, DayOfWeek.MONDAY, 2, math8.getId(), null, "07:30"))
                .andExpect(status().isOk()).andExpect(view().name("timetable/form"))
                .andExpect(model().attributeHasFieldErrors("timetableForm", "endTime"));
        assertThat(timetableRepository.count()).isEqualTo(before);
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherCannotModify() throws Exception {
        mvc.perform(get("/timetable/new")).andExpect(status().isForbidden());
        mvc.perform(entry(s8A, DayOfWeek.TUESDAY, 1, math8.getId(), null)).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void accountantForbidden() throws Exception {
        mvc.perform(get("/timetable")).andExpect(status().isForbidden());
    }
}
