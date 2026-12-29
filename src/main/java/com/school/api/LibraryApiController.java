package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.service.*;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/** Books and loans. */
@RestController
@RequestMapping("/api/library")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','LIBRARIAN')")
public class LibraryApiController {

    private final LibraryService library;

    public LibraryApiController(LibraryService library) {
        this.library = library;
    }

    @GetMapping("/books")
    @Transactional(readOnly = true)
    public PageView<BookView> books(@RequestParam(required = false) String q, @RequestParam(required = false) String category, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String sort) {
        return PageView.of(library.searchBooks(PageUtils.normalize(q), PageUtils.normalize(category), PageUtils.pageable(page, size, sort,
                Set.of("title", "author", "isbn", "category", "availableCopies", "totalCopies"), Sort.by("title"))), BookView::of);
    }

    @GetMapping("/books/{id}")
    @Transactional(readOnly = true)
    public BookView book(@PathVariable Long id) {
        return BookView.of(library.getBook(id));
    }

    @PostMapping("/books")
    @PreAuthorize("hasAnyRole('OWNER','LIBRARIAN')")
    @ResponseStatus(HttpStatus.CREATED)
    public BookView create(@Valid @RequestBody BookForm form) {
        form.setId(null);
        return BookView.of(library.createBook(form));
    }

    @PutMapping("/books/{id}")
    @PreAuthorize("hasAnyRole('OWNER','LIBRARIAN')")
    public BookView update(@PathVariable Long id, @Valid @RequestBody BookForm form) {
        form.setId(id);
        library.updateBook(id, form);
        return BookView.of(library.getBook(id));
    }

    @DeleteMapping("/books/{id}")
    @PreAuthorize("hasAnyRole('OWNER','LIBRARIAN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        library.deleteBook(id);
    }

    @GetMapping("/issues")
    @Transactional(readOnly = true)
    public PageView<BookIssueView> issues(@RequestParam(required = false) String q, @RequestParam(required = false) BookIssueStatus status, @RequestParam(defaultValue = "false") boolean overdue, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageView.of(library.searchIssues(PageUtils.normalize(q), status, overdue, PageUtils.pageable(page, size, null, Set.of(),
                Sort.by(Sort.Direction.DESC, "issueDate", "id"))), BookIssueView::of);
    }

    @GetMapping("/issues/{id}")
    @Transactional(readOnly = true)
    public BookIssueView getIssue(@PathVariable Long id) {
        return BookIssueView.of(library.getIssue(id));
    }

    @PostMapping("/issues")
    @PreAuthorize("hasAnyRole('OWNER','LIBRARIAN')")
    @ResponseStatus(HttpStatus.CREATED)
    public BookIssueView issue(@Valid @RequestBody BookIssueForm form) {
        return BookIssueView.of(library.getIssue(library.issue(form).getId()));
    }

    @PostMapping("/issues/{id}/return")
    @PreAuthorize("hasAnyRole('OWNER','LIBRARIAN')")
    public BookIssueView returnBook(@PathVariable Long id) {
        library.returnBook(id);
        return BookIssueView.of(library.getIssue(id));
    }

    @PostMapping("/issues/{id}/lost")
    @PreAuthorize("hasAnyRole('OWNER','LIBRARIAN')")
    public BookIssueView lost(@PathVariable Long id) {
        library.markLost(id);
        return BookIssueView.of(library.getIssue(id));
    }

    @PostMapping("/issues/{id}/fine-paid")
    @PreAuthorize("hasAnyRole('OWNER','LIBRARIAN')")
    public BookIssueView finePaid(@PathVariable Long id) {
        library.markFinePaid(id);
        return BookIssueView.of(library.getIssue(id));
    }
}
