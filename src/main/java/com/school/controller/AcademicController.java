package com.school.controller;

import com.school.service.AcademicService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Classes, sections and subjects pages. The pages only render the layout and dropdown options; listing, adding,
 * editing and deleting happen in the browser through the REST API (see AcademicApiController and js/academics.js).
 */
@Controller
@RequestMapping("/academics")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
public class AcademicController {

    private final AcademicService academicService;

    public AcademicController(AcademicService academicService) {
        this.academicService = academicService;
    }

    @GetMapping("/classes")
    public String classes(Model model) {
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("teachers", academicService.activeTeachers());
        return "academics/classes";
    }

    @GetMapping("/subjects")
    public String subjects(@RequestParam(required = false) Long classId, Model model) {
        model.addAttribute("classes", academicService.allClasses());
        model.addAttribute("classId", classId);
        return "academics/subjects";
    }
}
