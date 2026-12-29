package com.school.controller;

import org.springframework.transaction.annotation.Transactional;
import com.school.dto.DashboardStats;
import com.school.security.SecurityUser;
import com.school.service.DashboardService;
import com.school.service.NoticeService;
import com.school.service.StudentService;
import com.school.utility.JsonUtils;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
public class HomeController {

    private final DashboardService dashboardService;
    private final StudentService studentService;
    private final NoticeService noticeService;

    public HomeController(DashboardService dashboardService, StudentService studentService, NoticeService noticeService) {
        this.dashboardService = dashboardService;
        this.studentService = studentService;
        this.noticeService = noticeService;
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal SecurityUser user) {
        if (user == null) {
            return "redirect:/login";
        }
        if (user.hasRole("SUPER_ADMIN")) {
            return "redirect:/admin/schools";
        }
        return user.isPortalUser() ? "redirect:/portal" : "redirect:/dashboard";
    }

    /** One transaction for the whole page: each separate one costs an extra trip to the database. */
    @Transactional(readOnly = true)
    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal SecurityUser user, Model model) {
        if (user != null && user.hasRole("EMPLOYEE") && user.getAuthorities().size() == 1) {
            return "redirect:/my/record";   // no figures of the whole school
        }
        DashboardStats stats = dashboardService.stats();
        model.addAttribute("stats", stats);
        model.addAttribute("recentAdmissions", studentService.recentAdmissions());
        model.addAttribute("notices", noticeService.latestFor(user, 5));
        model.addAttribute("feeChart", JsonUtils.toJson(chart("bar", stats.getFeeMonths(),
                List.of(Map.of("label", "Fees collected (Rs.)", "data", stats.getFeeMonthTotals())))));
        model.addAttribute("classChart", JsonUtils.toJson(chart("bar", stats.getClassLabels(),
                List.of(Map.of("label", "Students", "data", stats.getClassCounts())))));
        model.addAttribute("attendanceChart", JsonUtils.toJson(withMax(chart("line", stats.getAttendanceDays(),
                List.of(Map.of("label", "Attendance %", "data", stats.getAttendancePercents()))), 100)));
        model.addAttribute("genderChart", JsonUtils.toJson(chart("doughnut", stats.getGenderLabels(),
                List.of(Map.of("label", "Students", "data", stats.getGenderCounts())))));
        model.addAttribute("useCharts", true);
        return "dashboard";
    }

    static Map<String, Object> chart(String type, List<?> labels, List<Map<String, Object>> datasets) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("labels", labels);
        m.put("datasets", datasets);
        return m;
    }

    static Map<String, Object> withMax(Map<String, Object> chart, int max) {
        chart.put("max", max);
        return chart;
    }
}
