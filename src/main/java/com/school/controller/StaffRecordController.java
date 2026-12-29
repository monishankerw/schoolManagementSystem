package com.school.controller;

import com.school.security.SecurityUser;
import com.school.service.NoticeService;
import com.school.service.SalarySlipPdfService;
import com.school.service.StaffRecordService;
import com.school.service.PermissionService;
import com.school.entity.enums.Permission;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

/** "My record" of every staff member; the dashboard of employees without a special role. */
@Controller
@RequestMapping("/my")
public class StaffRecordController {

    private final StaffRecordService records;
    private final NoticeService noticeService;
    private final SalarySlipPdfService slips;
    private final PermissionService permissions;

    public StaffRecordController(StaffRecordService records, NoticeService noticeService, SalarySlipPdfService slips,
                                 PermissionService permissions) {
        this.records = records;
        this.noticeService = noticeService;
        this.slips = slips;
        this.permissions = permissions;
    }

    @Transactional(readOnly = true)
    @GetMapping("/record")
    public String record(@AuthenticationPrincipal SecurityUser user, Model model) {
        records.of(user).ifPresent(e -> {
            model.addAttribute("employee", e);
            if (permissions.isAllowed(user, Permission.SALARY) || !user.hasRole("EMPLOYEE")) {
                model.addAttribute("salaries", records.salaries(e));
            }
            if (permissions.isAllowed(user, Permission.LIBRARY) || !user.hasRole("EMPLOYEE")) {
                model.addAttribute("books", records.books(e));
            }
        });
        model.addAttribute("notices", noticeService.latestFor(user, 5));
        return "staff/record";
    }

    /** Not under /my/salary: roles without the Salary area may still open their own slip. */
    @GetMapping("/record/slip/{id}")
    public ResponseEntity<byte[]> slip(@PathVariable Long id, @AuthenticationPrincipal SecurityUser user) {
        records.requireOwnSlip(user, id);
        if (user.hasRole("EMPLOYEE") && !permissions.isAllowed(user, Permission.SALARY)) {
            throw new org.springframework.security.access.AccessDeniedException("Salary: switched off for your role.");
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"salary-slip-" + id + ".pdf\"")
                .body(slips.generate(id));
    }
}
