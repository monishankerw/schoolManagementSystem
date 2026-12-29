package com.school.controller;

import com.school.entity.Book;
import com.school.entity.BookIssue;
import com.school.entity.enums.BookIssueStatus;
import com.school.repository.BookIssueRepository;
import com.school.repository.BookRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasProperty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LibraryControllerIT {

    @Autowired MockMvc mvc;
    @Autowired BookRepository bookRepository;
    @Autowired BookIssueRepository issueRepository;
    @Autowired EntityManager em;

    private Long studentId(String admissionNo) {
        return em.createQuery("select s.id from Student s where s.admissionNo = :no", Long.class)
                .setParameter("no", admissionNo).getSingleResult();
    }

    @Test
    @WithMockUser(roles = "LIBRARIAN")
    void librarianIssuesAndReturnsBook() throws Exception {
        Book book = bookRepository.findByIsbn("9780143031031").orElseThrow(); // Malgudi Days, 4 available
        Long student = studentId("ADM202600002");

        mvc.perform(get("/library/issue"))
                .andExpect(status().isOk())
                .andExpect(view().name("library/issue-form"))
                .andExpect(model().attributeExists("bookIssueForm", "books", "students", "employees"));

        mvc.perform(post("/library/issue").with(csrf())
                        .param("bookId", book.getId().toString())
                        .param("borrowerType", "STUDENT")
                        .param("studentId", student.toString())
                        .param("issueDate", LocalDate.now().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/library/issues"))
                .andExpect(flash().attributeExists("successMessage"));

        em.flush();
        em.clear();
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getAvailableCopies()).isEqualTo(3);
        List<BookIssue> issues = issueRepository.findByStudentId(student);
        BookIssue issue = issues.stream().filter(i -> i.getBook().getId().equals(book.getId())).findFirst().orElseThrow();
        assertThat(issue.getStatus()).isEqualTo(BookIssueStatus.ISSUED);
        assertThat(issue.getDueDate()).isEqualTo(LocalDate.now().plusDays(14));

        mvc.perform(post("/library/issues/" + issue.getId() + "/return").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/library/issues"));

        em.flush();
        em.clear();
        BookIssue returned = issueRepository.findById(issue.getId()).orElseThrow();
        assertThat(returned.getStatus()).isEqualTo(BookIssueStatus.RETURNED);
        assertThat(returned.getFineAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(bookRepository.findById(book.getId()).orElseThrow().getAvailableCopies()).isEqualTo(4);
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void overdueDemoIssueReturnedWithFine() throws Exception {
        Long student = studentId("ADM202600001");
        BookIssue overdue = issueRepository.findByStudentId(student).stream()
                .filter(i -> i.getStatus() == BookIssueStatus.ISSUED).findFirst().orElseThrow();

        mvc.perform(get("/library/issues").param("overdue", "true"))
                .andExpect(status().isOk())
                .andExpect(view().name("library/issues"))
                .andExpect(model().attribute("issues", hasProperty("totalElements", equalTo(1L))));

        mvc.perform(post("/library/issues/" + overdue.getId() + "/return").with(csrf()))
                .andExpect(status().is3xxRedirection());
        em.flush();
        em.clear();
        BookIssue returned = issueRepository.findById(overdue.getId()).orElseThrow();
        assertThat(returned.getFineAmount()).isEqualByComparingTo("12.00"); // 6 days x Rs 2
        assertThat(returned.isFinePaid()).isFalse();

        mvc.perform(post("/library/issues/" + overdue.getId() + "/fine-paid").with(csrf()))
                .andExpect(status().is3xxRedirection());
        em.flush();
        em.clear();
        assertThat(issueRepository.findById(overdue.getId()).orElseThrow().isFinePaid()).isTrue();
    }

    @Test
    @WithMockUser(roles = "LIBRARIAN")
    void duplicateHoldingIsRejected() throws Exception {
        Book book = bookRepository.findByIsbn("9788174504937").orElseThrow(); // already held by ADM202600001
        mvc.perform(post("/library/issue").with(csrf())
                        .header("Referer", "http://localhost/library/issue")
                        .param("bookId", book.getId().toString())
                        .param("borrowerType", "STUDENT")
                        .param("studentId", studentId("ADM202600001").toString())
                        .param("issueDate", LocalDate.now().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "http://localhost/library/issue"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    @WithMockUser(roles = "LIBRARIAN")
    void librarianListsAndAddsBooks() throws Exception {
        mvc.perform(get("/library/books").param("q", "malgudi"))
                .andExpect(status().isOk())
                .andExpect(view().name("library/books"))
                .andExpect(model().attribute("books", hasProperty("totalElements", equalTo(1L))));

        mvc.perform(post("/library/books").with(csrf())
                        .param("isbn", "978-0-14-303103-1x")
                        .param("title", "Bad").param("author", "X").param("totalCopies", "0"))
                .andExpect(status().isOk())
                .andExpect(view().name("library/book-form"))
                .andExpect(model().attributeHasFieldErrors("bookForm", "isbn", "totalCopies"));

        mvc.perform(post("/library/books").with(csrf())
                        .param("isbn", "978-93-5260-185-1")
                        .param("title", "English Reader").param("author", "NCERT").param("totalCopies", "3"))
                .andExpect(status().is3xxRedirection());
        Book created = bookRepository.findByIsbn("9789352601851").orElseThrow();
        assertThat(created.getAvailableCopies()).isEqualTo(3);
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void principalCanReadButNotIssue() throws Exception {
        mvc.perform(get("/library/issues")).andExpect(status().isOk());
        mvc.perform(get("/library/issue")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherIsForbidden() throws Exception {
        mvc.perform(get("/library/books")).andExpect(status().isForbidden());
        mvc.perform(post("/library/issue").with(csrf()).param("bookId", "1")).andExpect(status().isForbidden());
    }
}
