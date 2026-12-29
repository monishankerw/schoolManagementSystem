package com.school.controller;

import com.school.entity.enums.Permission;
import com.school.entity.enums.RoleName;
import com.school.service.PermissionService;
import com.school.tenancy.PlatformService;
import com.school.utility.PageUtils;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The administrator's view of what happens in all schools, and what each role may use. */
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminController {

    private final PlatformService platformService;
    private final PermissionService permissions;

    public AdminController(PlatformService platformService, PermissionService permissions) {
        this.platformService = platformService;
        this.permissions = permissions;
    }

    @GetMapping("/activity")
    public String activity(@RequestParam(required = false) Long school, @RequestParam(required = false) String q,
                           @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size, Model model) {
        model.addAttribute("logs", platformService.activity(school, PageUtils.normalize(q),
                PageUtils.pageable(page, size, null, Set.of(), Sort.unsorted())));
        model.addAttribute("schools", platformService.list());
        model.addAttribute("schoolId", school);
        model.addAttribute("q", q);
        model.addAttribute("pageQuery", PageUtils.queryString(Map.of("q", q == null ? "" : q, "school", school == null ? "" : school.toString())));
        return "admin/activity";
    }

    /** One cell of the table. A class with getters because JSP pages read it. */
    public static class Cell {
        private final String key;
        private final boolean available;
        private final boolean allowed;

        Cell(String key, boolean available, boolean allowed) {
            this.key = key;
            this.available = available;
            this.allowed = allowed;
        }

        public String getKey() { return key; }
        public boolean isAvailable() { return available; }
        public boolean isAllowed() { return allowed; }
    }

    @GetMapping("/permissions")
    public String permissions(Model model) {
        List<RoleName> roles = PermissionService.adjustableRoles();
        Map<Permission, List<Cell>> rows = new EnumMap<>(Permission.class);
        for (Permission p : Permission.values()) {
            rows.put(p, roles.stream().map(r -> new Cell(r + ":" + p, p.isAvailableTo(r), permissions.of(r).contains(p))).toList());
        }
        model.addAttribute("roles", roles);
        model.addAttribute("rows", rows);
        return "admin/permissions";
    }

    /** Checked boxes arrive as ROLE:AREA; unknown ones are ignored. */
    @PostMapping("/permissions")
    public String save(@RequestParam(name = "allow", required = false) List<String> allow, RedirectAttributes redirect) {
        Map<RoleName, Set<Permission>> wanted = new EnumMap<>(RoleName.class);
        List<String> checked = allow == null ? List.of() : allow;
        for (RoleName role : PermissionService.adjustableRoles()) {
            Set<Permission> set = EnumSet.noneOf(Permission.class);
            Arrays.stream(Permission.values()).filter(p -> checked.contains(role + ":" + p)).forEach(set::add);
            wanted.put(role, set);
        }
        permissions.update(wanted);
        redirect.addFlashAttribute("successMessage", "Permissions saved.");
        return "redirect:/admin/permissions";
    }
}
