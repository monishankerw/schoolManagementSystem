package com.school.controller;

import com.school.entity.Exam;
import com.school.entity.Result;
import com.school.entity.Student;
import com.school.entity.Subject;
import com.school.entity.enums.ResultStatus;
import com.school.repository.ExamRepository;
import com.school.repository.ResultRepository;
import com.school.repository.SchoolClassRepository;
import com.school.repository.StudentRepository;
import com.school.repository.SubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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
class ExamControllerIT {

    private static final int[] SCORES = {90, 90, 80, 70, 60, 30, 50, 40, 85, 75};

    @Autowired MockMvc mvc;
    @Autowired ExamRepository examRepository;
    @Autowired ResultRepository resultRepository;
    @Autowired SchoolClassRepository classRepository;
    @Autowired SubjectRepository subjectRepository;
    @Autowired StudentRepository studentRepository;

    private Exam exam;
    private List<Subject> subjects;
    private List<Student> students;

    @BeforeEach
    void setUp() {
        Long class8 = classRepository.findAll().stream().filter(c -> c.getName().equals("Class 8")).findFirst()
                .orElseThrow().getId();
        exam = examRepository.search(null, class8).stream()
                .filter(e -> e.getName().equals("Half Yearly Examination")).findFirst().orElseThrow();
        subjects = subjectRepository.findByClassId(class8);
        students = studentRepository.findActiveByClass(class8);
        assertThat(subjects).hasSize(5);
        assertThat(students.size()).isBetween(2, SCORES.length);
    }

    private MockHttpServletRequestBuilder marks(Subject subject, int studentsToInclude, Integer override) {
        MockHttpServletRequestBuilder req = post("/exams/" + exam.getId() + "/marks").with(csrf())
                .param("subjectId", subject.getId().toString());
        for (int i = 0; i < studentsToInclude; i++) {
            req.param("rows[" + i + "].studentId", students.get(i).getId().toString())
                    .param("rows[" + i + "].marksObtained", String.valueOf(override != null ? override : SCORES[i]));
        }
        return req;
    }

    private void enterAllMarks() throws Exception {
        for (Subject s : subjects) {
            mvc.perform(marks(s, students.size(), null).with(user("teacher1").roles("TEACHER")))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/exams/" + exam.getId() + "/marks?subjectId=" + s.getId()));
        }
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void listDetailAndMarksSheet() throws Exception {
        mvc.perform(get("/exams")).andExpect(status().isOk()).andExpect(view().name("examination/list"))
                .andExpect(model().attributeExists("exams"));
        mvc.perform(get("/exams/" + exam.getId())).andExpect(status().isOk()).andExpect(view().name("examination/view"))
                .andExpect(model().attributeExists("subjectStatus"));
        mvc.perform(get("/exams/" + exam.getId() + "/marks").param("subjectId", subjects.get(0).getId().toString()))
                .andExpect(status().isOk()).andExpect(view().name("examination/marks"))
                .andExpect(model().attributeExists("marksEntryForm"));
    }

    @Test
    void enterMarksPublishAndCheckResults() throws Exception {
        enterAllMarks();

        mvc.perform(post("/exams/" + exam.getId() + "/publish").with(csrf()).with(user("t").roles("TEACHER")))
                .andExpect(status().isForbidden());

        mvc.perform(post("/exams/" + exam.getId() + "/publish").with(csrf()).with(user("p").roles("PRINCIPAL")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/exams/" + exam.getId()));

        assertThat(examRepository.findById(exam.getId()).orElseThrow().isPublished()).isTrue();
        List<Result> results = resultRepository.findByExamWithDetails(exam.getId());
        assertThat(results).hasSize(students.size());
        Map<Long, Result> byStudent = results.stream().collect(Collectors.toMap(r -> r.getStudent().getId(), r -> r));

        Result top1 = byStudent.get(students.get(0).getId());
        Result top2 = byStudent.get(students.get(1).getId());
        assertThat(top1.getClassRank()).isEqualTo(1);
        assertThat(top2.getClassRank()).isEqualTo(1);
        assertThat(top1.getPercentage()).isEqualByComparingTo("90.00");
        assertThat(top1.getGrade()).isEqualTo("A2");
        assertThat(top1.getStatus()).isEqualTo(ResultStatus.PASS);
        if (students.size() > 2) {
            assertThat(byStudent.get(students.get(2).getId()).getClassRank()).isEqualTo(2);
        }
        if (students.size() > 5) {
            Result failed = byStudent.get(students.get(5).getId());
            assertThat(failed.getStatus()).isEqualTo(ResultStatus.FAIL);
            assertThat(failed.getGrade()).isEqualTo("E");
        }

        // marks are locked after publishing
        mvc.perform(marks(subjects.get(0), students.size(), 99).with(user("t").roles("TEACHER")))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(get("/exams/" + exam.getId()).with(user("t").roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("results", "gradeChartJson"));

        mvc.perform(get("/exams/" + exam.getId() + "/report-card/" + students.get(0).getId()).with(user("a").roles("OWNER")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(result -> assertThat(new String(result.getResponse().getContentAsByteArray(), 0, 4)).isEqualTo("%PDF"));

        mvc.perform(get("/exams/" + exam.getId() + "/results/export").with(user("a").roles("OWNER")))
                .andExpect(status().isOk());

        // only OWNER may unpublish
        mvc.perform(post("/exams/" + exam.getId() + "/unpublish").with(csrf()).with(user("p").roles("PRINCIPAL")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/exams/" + exam.getId() + "/unpublish").with(csrf()).with(user("a").roles("OWNER")))
                .andExpect(status().is3xxRedirection());
        assertThat(examRepository.findById(exam.getId()).orElseThrow().isPublished()).isFalse();
        assertThat(resultRepository.findByExamWithDetails(exam.getId())).isEmpty();
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void publishWithIncompleteMarksFails() throws Exception {
        mvc.perform(marks(subjects.get(0), students.size(), null)).andExpect(status().is3xxRedirection());
        mvc.perform(post("/exams/" + exam.getId() + "/publish").with(csrf()))
                .andExpect(status().isUnprocessableEntity());
        assertThat(examRepository.findById(exam.getId()).orElseThrow().isPublished()).isFalse();
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void marksAboveMaximumRejected() throws Exception {
        mvc.perform(marks(subjects.get(0), 1, 101)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void createUpdateDeleteExam() throws Exception {
        Long classId = exam.getSchoolClass().getId();
        Long yearId = exam.getAcademicYear().getId();
        mvc.perform(post("/exams").with(csrf()).param("name", "Unit Test 1").param("examType", "UNIT_TEST")
                        .param("academicYearId", yearId.toString()).param("classId", classId.toString())
                        .param("startDate", "2026-07-10").param("endDate", "2026-07-05"))
                .andExpect(status().isOk()).andExpect(view().name("examination/form"))
                .andExpect(model().attributeHasFieldErrors("examForm", "endDate"));

        mvc.perform(post("/exams").with(csrf()).param("name", "Unit Test 1").param("examType", "UNIT_TEST")
                        .param("academicYearId", yearId.toString()).param("classId", classId.toString())
                        .param("startDate", "2026-07-10").param("endDate", "2026-07-12"))
                .andExpect(status().is3xxRedirection());
        Exam created = examRepository.search(yearId, classId).stream().filter(e -> e.getName().equals("Unit Test 1"))
                .findFirst().orElseThrow();

        mvc.perform(post("/exams").with(csrf()).param("name", "unit test 1").param("examType", "UNIT_TEST")
                        .param("academicYearId", yearId.toString()).param("classId", classId.toString())
                        .param("startDate", "2026-07-10").param("endDate", "2026-07-12"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/exams/" + created.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/exams"));
        assertThat(examRepository.findById(created.getId())).isEmpty();
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherCannotManageExams() throws Exception {
        mvc.perform(get("/exams/new")).andExpect(status().isForbidden());
        mvc.perform(post("/exams/" + exam.getId() + "/delete").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void accountantCannotReadExams() throws Exception {
        mvc.perform(get("/exams")).andExpect(status().isForbidden());
    }
}
