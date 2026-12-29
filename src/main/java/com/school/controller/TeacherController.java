package com.school.controller;

import com.school.entity.Teacher;
import com.school.entity.Timetable;
import com.school.service.EmployeeService;
import com.school.utility.PageUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Read-only teacher directory (URL rules: OWNER, PRINCIPAL, TEACHER, ACCOUNTANT). */
@Controller
@RequestMapping("/teachers")
public class TeacherController {

    private static final Set<String> SORTABLE = Set.of("employee.employeeCode", "employee.firstName",
            "specialization", "experienceYears");
    private static final Sort DEFAULT_SORT = Sort.by("employee.firstName").and(Sort.by("employee.lastName"));
    private static final List<DayOfWeek> SCHOOL_DAYS = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY);

    private final EmployeeService employeeService;

    public TeacherController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @RequestParam(required = false) String sort,
                       Model model) {
        Page<Teacher> teachers = employeeService.searchTeachers(PageUtils.normalize(q),
                PageUtils.pageable(page, size, sort, SORTABLE, DEFAULT_SORT));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("q", q);
        model.addAttribute("teachers", teachers);
        model.addAttribute("filterQuery", PageUtils.queryString(filters));
        filters.put("sort", sort);
        model.addAttribute("pageQuery", PageUtils.queryString(filters));
        model.addAttribute("sort", sort);
        model.addAttribute("q", q);
        return "teacher/list";
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        Teacher teacher = employeeService.getTeacher(id);
        List<Timetable> slots = employeeService.timetableOf(id);
        // Grid: period number -> day -> slot
        TreeSet<Integer> periods = new TreeSet<>();
        Map<String, Timetable> grid = new LinkedHashMap<>();
        for (Timetable t : slots) {
            periods.add(t.getPeriodNumber());
            grid.put(t.getDayOfWeek().name() + "-" + t.getPeriodNumber(), t);
        }
        model.addAttribute("teacher", teacher);
        model.addAttribute("sections", employeeService.classTeacherSections(id));
        model.addAttribute("slots", slots);
        model.addAttribute("grid", grid);
        model.addAttribute("periods", new ArrayList<>(periods));
        model.addAttribute("days", SCHOOL_DAYS);
        model.addAttribute("weeklyPeriods", slots.size());
        return "teacher/view";
    }
}
