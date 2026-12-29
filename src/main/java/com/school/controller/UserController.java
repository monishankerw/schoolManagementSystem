package com.school.controller;

import com.school.service.LoginAccountService.PersonType;
import com.school.service.LoginAccountService;
import com.school.entity.enums.RoleName;
import com.school.dto.UserForm;
import com.school.entity.User;
import com.school.mapper.UserMapper;
import com.school.service.UserService;
import com.school.utility.PageUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;
import java.util.Set;

/** User accounts and role assignment (owners only). */
@Controller
@RequestMapping("/users")
@PreAuthorize("hasRole('OWNER')")
public class UserController {

    private static final Set<String> SORTABLE = Set.of("username", "fullName", "lastLoginAt", "enabled");

    private final UserService userService;
    private final UserMapper mapper;
    private final LoginAccountService loginAccounts;
    private final com.school.service.RegistrationRequestService registrationRequests;

    private final com.school.service.LoginMailNotes mailNotes;

    public UserController(UserService userService, UserMapper mapper, LoginAccountService loginAccounts,
                          com.school.service.RegistrationRequestService registrationRequests, com.school.service.LoginMailNotes mailNotes) {
        this.mailNotes = mailNotes;
        this.registrationRequests = registrationRequests;
        this.loginAccounts = loginAccounts;
        this.userService = userService;
        this.mapper = mapper;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "15") int size, @RequestParam(required = false) String sort, Model model) {
        model.addAttribute("users", userService.search(PageUtils.normalize(q),
                PageUtils.pageable(page, size, sort, SORTABLE, Sort.by("username"))));
        model.addAttribute("q", q);
        model.addAttribute("sort", sort);
        model.addAttribute("requestsEnabled", registrationRequests.isEnabled());
        model.addAttribute("pendingRequests", registrationRequests.pendingCount());
        model.addAttribute("filterQuery", PageUtils.queryString(Map.of("q", q == null ? "" : q)));
        model.addAttribute("pageQuery", PageUtils.queryString(Map.of("q", q == null ? "" : q, "sort", sort == null ? "" : sort)));
        return "user/list";
    }

    /** Students, parents and employees without a login; the owner creates one with a click. */
    @GetMapping("/people")
    public String people(@RequestParam(defaultValue = "STUDENT") PersonType type, @RequestParam(required = false) String q,
                         @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "15") int size, Model model) {
        model.addAttribute("people", loginAccounts.withoutLogin(type, PageUtils.normalize(q),
                PageUtils.pageable(page, size, null, Set.of(), Sort.unsorted())));
        model.addAttribute("type", type.name());
        model.addAttribute("q", q);
        model.addAttribute("pageQuery", PageUtils.queryString(Map.of("type", type.name(), "q", q == null ? "" : q)));
        return "user/people";
    }

    @PostMapping("/people/{type}/{id}")
    public String createLogin(@PathVariable PersonType type, @PathVariable Long id,
                              @RequestParam(required = false) RoleName role, RedirectAttributes redirect) {
        LoginAccountService.NewLogin login = loginAccounts.create(type, id, role);
        redirect.addFlashAttribute("createdAccounts", Map.of(login.username(), login.temporaryPassword()));
        redirect.addFlashAttribute("mailNotes", mailNotes.of(java.util.List.of(login.username())));
        redirect.addFlashAttribute("successMessage", "Login created. Share the temporary password securely.");
        return "redirect:/users/people?type=" + type;
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("userForm", new UserForm());
        return formView(null, model);
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("userForm", mapper.toForm(userService.get(id)));
        return formView(id, model);
    }

    @PostMapping
    public String save(@Valid @ModelAttribute("userForm") UserForm form, BindingResult result, Model model,
                       RedirectAttributes redirect) {
        if (form.getId() == null && !StringUtils.hasText(form.getPassword())) {
            result.rejectValue("password", "required", "Password is required for a new user");
        }
        if (result.hasErrors()) {
            return formView(form.getId(), model);
        }
        User saved = userService.save(form);
        redirect.addFlashAttribute("successMessage", "User " + saved.getUsername() + " saved.");
        return "redirect:/users";
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes redirect) {
        userService.toggleEnabled(id);
        redirect.addFlashAttribute("successMessage", "User status updated.");
        return "redirect:/users";
    }

    @PostMapping("/{id}/reset-password")
    public String resetPassword(@PathVariable Long id, RedirectAttributes redirect) {
        String password = userService.resetPassword(id);
        redirect.addFlashAttribute("resetUsername", userService.get(id).getUsername());
        redirect.addFlashAttribute("resetPassword", password);
        return "redirect:/users";
    }

    @PostMapping("/{id}/activation")
    public String activation(@PathVariable Long id, RedirectAttributes redirect) {
        userService.resendActivation(id);
        redirect.addFlashAttribute("successMessage", "Set-password link sent.");
        return "redirect:/users";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        userService.delete(id);
        redirect.addFlashAttribute("successMessage", "Login deleted.");
        return "redirect:/users";
    }

    private String formView(Long userId, Model model) {
        model.addAttribute("roles", userService.assignableRoles(userId));
        return "user/form";
    }
}
