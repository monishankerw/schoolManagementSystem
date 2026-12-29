package com.school.controller;

import com.school.dto.BookForm;
import com.school.dto.BookIssueForm;
import com.school.entity.Book;
import com.school.entity.BookIssue;
import com.school.entity.enums.BookIssueStatus;
import com.school.service.LibraryService;
import com.school.utility.ExcelExporter;
import com.school.utility.PageUtils;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Library: catalogue and circulation. URL rule allows OWNER, PRINCIPAL, LIBRARIAN; writes are OWNER, LIBRARIAN. */
@Controller
@RequestMapping("/library")
public class LibraryController {

    private static final String WRITE = "hasAnyRole('OWNER','LIBRARIAN')";
    private static final Set<String> BOOK_SORTABLE = Set.of("title", "author", "isbn", "category", "availableCopies", "totalCopies");
    private static final Sort BOOK_DEFAULT_SORT = Sort.by("title");
    private static final Set<String> ISSUE_SORTABLE = Set.of("issueDate", "dueDate", "returnDate", "status", "fineAmount");
    private static final Sort ISSUE_DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "issueDate").and(Sort.by(Sort.Direction.DESC, "id"));

    private final LibraryService libraryService;

    public LibraryController(LibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping
    public String index() {
        return "redirect:/library/books";
    }

    // ---------------------------------------------------------------- books

    @GetMapping("/books")
    public String books(@RequestParam(required = false) String q,
                        @RequestParam(required = false) String category,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "10") int size,
                        @RequestParam(required = false) String sort,
                        Model model) {
        Page<Book> books = libraryService.searchBooks(PageUtils.normalize(q), PageUtils.normalize(category),
                PageUtils.pageable(page, size, sort, BOOK_SORTABLE, BOOK_DEFAULT_SORT));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("q", q);
        filters.put("category", category);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        model.addAttribute("books", books);
        model.addAttribute("q", q);
        model.addAttribute("category", category);
        model.addAttribute("sort", sort);
        model.addAttribute("categories", libraryService.categories());
        model.addAttribute("overdueCount", libraryService.overdue().size());
        model.addAttribute("activeMenu", "library");
        return "library/books";
    }

    @GetMapping("/books/export")
    public void exportBooks(@RequestParam(required = false) String q,
                            @RequestParam(required = false) String category,
                            HttpServletResponse response) throws IOException {
        Page<Book> all = libraryService.searchBooks(PageUtils.normalize(q), PageUtils.normalize(category),
                PageRequest.of(0, 5000, BOOK_DEFAULT_SORT));
        List<List<Object>> rows = new ArrayList<>();
        for (Book b : all) {
            rows.add(List.of(b.getIsbn(), b.getTitle(), b.getAuthor(), nvl(b.getPublisher()), nvl(b.getCategory()),
                    nvl(b.getEdition()), b.getPublishedYear() == null ? "" : b.getPublishedYear(), nvl(b.getRackNumber()),
                    b.getTotalCopies(), b.getAvailableCopies(), b.getPrice() == null ? "" : b.getPrice()));
        }
        ExcelExporter.writeToResponse(response, "library-books-" + LocalDate.now() + ".xlsx", "Books",
                List.of("ISBN", "Title", "Author", "Publisher", "Category", "Edition", "Year", "Rack", "Total copies",
                        "Available", "Price"), rows);
    }

    @GetMapping("/books/new")
    @PreAuthorize(WRITE)
    public String newBook(Model model) {
        model.addAttribute("bookForm", new BookForm());
        return bookFormView(model);
    }

    @PostMapping("/books")
    @PreAuthorize(WRITE)
    public String createBook(@Valid @ModelAttribute("bookForm") BookForm form, BindingResult result,
                             Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return bookFormView(model);
        }
        Book saved = libraryService.createBook(form);
        redirect.addFlashAttribute("successMessage", "Book \"" + saved.getTitle() + "\" added.");
        return "redirect:/library/books";
    }

    @GetMapping("/books/{id}/edit")
    @PreAuthorize(WRITE)
    public String editBook(@PathVariable Long id, Model model) {
        model.addAttribute("bookForm", libraryService.bookFormFor(id));
        return bookFormView(model);
    }

    @PostMapping("/books/{id}")
    @PreAuthorize(WRITE)
    public String updateBook(@PathVariable Long id, @Valid @ModelAttribute("bookForm") BookForm form,
                             BindingResult result, Model model, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            return bookFormView(model);
        }
        libraryService.updateBook(id, form);
        redirect.addFlashAttribute("successMessage", "Book details updated.");
        return "redirect:/library/books";
    }

    @PostMapping("/books/{id}/delete")
    @PreAuthorize(WRITE)
    public String deleteBook(@PathVariable Long id, RedirectAttributes redirect) {
        libraryService.deleteBook(id);
        redirect.addFlashAttribute("successMessage", "Book deleted.");
        return "redirect:/library/books";
    }

    private String bookFormView(Model model) {
        model.addAttribute("categories", libraryService.categories());
        model.addAttribute("activeMenu", "library");
        return "library/book-form";
    }

    // ---------------------------------------------------------------- circulation

    @GetMapping("/issues")
    public String issues(@RequestParam(required = false) String q,
                         @RequestParam(required = false) BookIssueStatus status,
                         @RequestParam(defaultValue = "false") boolean overdue,
                         @RequestParam(defaultValue = "0") int page,
                         @RequestParam(defaultValue = "10") int size,
                         @RequestParam(required = false) String sort,
                         Model model) {
        Page<BookIssue> issues = libraryService.searchIssues(PageUtils.normalize(q), status, overdue,
                PageUtils.pageable(page, size, sort, ISSUE_SORTABLE, ISSUE_DEFAULT_SORT));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("q", q);
        filters.put("status", status);
        filters.put("overdue", overdue ? "true" : null);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        model.addAttribute("issues", issues);
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("overdue", overdue);
        model.addAttribute("sort", sort);
        model.addAttribute("statuses", BookIssueStatus.values());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("activeMenu", "library");
        return "library/issues";
    }

    @GetMapping("/issue")
    @PreAuthorize(WRITE)
    public String issueForm(@RequestParam(required = false) Long bookId, Model model) {
        BookIssueForm form = new BookIssueForm();
        form.setBookId(bookId);
        form.setIssueDate(LocalDate.now());
        form.setDueDate(LocalDate.now().plusDays(libraryService.loanDays()));
        model.addAttribute("bookIssueForm", form);
        return issueFormView(model);
    }

    @PostMapping("/issue")
    @PreAuthorize(WRITE)
    public String issue(@Valid @ModelAttribute("bookIssueForm") BookIssueForm form, BindingResult result,
                        Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return issueFormView(model);
        }
        BookIssue issue = libraryService.issue(form);
        redirect.addFlashAttribute("successMessage", "Book issued. Due on " + issue.getDueDate() + ".");
        return "redirect:/library/issues";
    }

    @PostMapping("/issues/{id}/return")
    @PreAuthorize(WRITE)
    public String returnBook(@PathVariable Long id, RedirectAttributes redirect) {
        BookIssue issue = libraryService.returnBook(id);
        redirect.addFlashAttribute("successMessage", issue.getFineAmount().signum() > 0
                ? "Book returned late. Fine due: Rs. " + issue.getFineAmount() + "."
                : "Book returned.");
        return "redirect:/library/issues";
    }

    @PostMapping("/issues/{id}/lost")
    @PreAuthorize(WRITE)
    public String markLost(@PathVariable Long id, RedirectAttributes redirect) {
        BookIssue issue = libraryService.markLost(id);
        redirect.addFlashAttribute("successMessage", "Book marked as lost. Fine due: Rs. " + issue.getFineAmount() + ".");
        return "redirect:/library/issues";
    }

    @PostMapping("/issues/{id}/fine-paid")
    @PreAuthorize(WRITE)
    public String finePaid(@PathVariable Long id, RedirectAttributes redirect) {
        libraryService.markFinePaid(id);
        redirect.addFlashAttribute("successMessage", "Fine marked as paid.");
        return "redirect:/library/issues";
    }

    private String issueFormView(Model model) {
        model.addAttribute("books", libraryService.availableBooks());
        model.addAttribute("students", libraryService.activeStudents());
        model.addAttribute("employees", libraryService.activeEmployees());
        model.addAttribute("loanDays", libraryService.loanDays());
        model.addAttribute("activeMenu", "library");
        return "library/issue-form";
    }

    private static Object nvl(String s) {
        return s == null ? "" : s;
    }
}
