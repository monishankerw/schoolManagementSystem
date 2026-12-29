package com.school.controller;

import com.school.dto.TimetableForm;
import com.school.dto.TimetableGrid;
import com.school.entity.Section;
import com.school.entity.Teacher;
import com.school.entity.Timetable;
import com.school.security.CurrentUserService;
import com.school.security.SecurityUser;
import com.school.service.AcademicService;
import com.school.service.TimetableService;
import jakarta.validation.Valid;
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

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/timetable")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
public class TimetableController {

    private static final String MANAGE = "hasAnyRole('OWNER','PRINCIPAL')";

    private final TimetableService timetableService;
    private final AcademicService academicService;
    private final CurrentUserService currentUserService;

    public TimetableController(TimetableService timetableService, AcademicService academicService,
                               CurrentUserService currentUserService) {
        this.timetableService = timetableService;
        this.academicService = academicService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public String grid(@RequestParam(required = false) Long sectionId, Model model) {
        List<Section> sections = academicService.allSections();
        Long selected = sectionId;
        if (selected == null && !sections.isEmpty()) {
            selected = sections.get(0).getId();
        }
        if (selected != null) {
            model.addAttribute("section", academicService.getSection(selected));
            model.addAttribute("grid", timetableService.sectionGrid(selected));
        }
        model.addAttribute("mode", "section");
        model.addAttribute("sectionId", selected);
        return gridView(model, sections);
    }

    @GetMapping("/teacher/{teacherId}")
    public String teacherGrid(@PathVariable Long teacherId, Model model) {
        Teacher teacher = timetableService.getTeacher(teacherId);
        model.addAttribute("teacher", teacher);
        model.addAttribute("grid", timetableService.teacherGrid(teacherId));
        model.addAttribute("mode", "teacher");
        return gridView(model, academicService.allSections());
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('TEACHER')")
    public String myTimetable(Model model, RedirectAttributes redirect) {
        Long userId = currentUserService.principal().map(SecurityUser::getId).orElse(null);
        Optional<Teacher> teacher = timetableService.teacherOfUser(userId);
        if (teacher.isEmpty()) {
            redirect.addFlashAttribute("errorMessage", "No teacher profile is linked to your login.");
            return "redirect:/timetable";
        }
        model.addAttribute("teacher", teacher.get());
        model.addAttribute("grid", timetableService.teacherGrid(teacher.get().getId()));
        model.addAttribute("mode", "my");
        return gridView(model, academicService.allSections());
    }

    @GetMapping("/new")
    @PreAuthorize(MANAGE)
    public String newForm(@RequestParam(required = false) Long sectionId,
                          @RequestParam(required = false) DayOfWeek day,
                          @RequestParam(required = false) Integer period, Model model) {
        TimetableForm form = new TimetableForm();
        form.setSectionId(sectionId);
        form.setDayOfWeek(day);
        form.setPeriodNumber(period);
        form.setStartTime(LocalTime.of(8, 0));
        form.setEndTime(LocalTime.of(8, 40));
        if (sectionId != null) {
            form.setRoomNo(academicService.getSection(sectionId).getRoomNo());
        }
        model.addAttribute("timetableForm", form);
        return formView(model);
    }

    @PostMapping
    @PreAuthorize(MANAGE)
    public String create(@Valid @ModelAttribute("timetableForm") TimetableForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        rejectBadTimes(form, result);
        if (result.hasErrors()) {
            return formView(model);
        }
        Timetable saved = timetableService.create(form);
        redirect.addFlashAttribute("successMessage", "Period added to the timetable.");
        return "redirect:/timetable?sectionId=" + saved.getSection().getId();
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(MANAGE)
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("timetableForm", timetableService.formFor(id));
        return formView(model);
    }

    @PostMapping("/{id}")
    @PreAuthorize(MANAGE)
    public String update(@PathVariable Long id, @Valid @ModelAttribute("timetableForm") TimetableForm form,
                         BindingResult result, Model model, RedirectAttributes redirect) {
        form.setId(id);
        rejectBadTimes(form, result);
        if (result.hasErrors()) {
            return formView(model);
        }
        Timetable saved = timetableService.update(id, form);
        redirect.addFlashAttribute("successMessage", "Timetable entry updated.");
        return "redirect:/timetable?sectionId=" + saved.getSection().getId();
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize(MANAGE)
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        Long sectionId = timetableService.get(id).getSection().getId();
        timetableService.delete(id);
        redirect.addFlashAttribute("successMessage", "Timetable entry removed.");
        return "redirect:/timetable?sectionId=" + sectionId;
    }

    private void rejectBadTimes(TimetableForm form, BindingResult result) {
        if (form.getStartTime() != null && form.getEndTime() != null && !form.getEndTime().isAfter(form.getStartTime())) {
            result.rejectValue("endTime", "endTime.beforeStart", "End time must be after the start time");
        }
    }

    private String gridView(Model model, List<Section> sections) {
        model.addAttribute("sections", sections);
        model.addAttribute("teachers", timetableService.activeTeachers());
        model.addAttribute("days", TimetableGrid.DAYS);
        return "timetable/grid";
    }

    private String formView(Model model) {
        model.addAttribute("sections", academicService.allSections());
        model.addAttribute("subjects", academicService.allSubjects());
        model.addAttribute("teachers", timetableService.activeTeachers());
        model.addAttribute("days", TimetableGrid.DAYS);
        return "timetable/form";
    }
}
