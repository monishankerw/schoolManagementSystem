package com.school.controller;

import com.school.dto.RouteForm;
import com.school.dto.StudentTransportForm;
import com.school.dto.VehicleForm;
import com.school.entity.StudentTransport;
import com.school.entity.TransportRoute;
import com.school.entity.Vehicle;
import com.school.entity.enums.VehicleType;
import com.school.service.TransportService;
import com.school.utility.ExcelExporter;
import jakarta.servlet.http.HttpServletResponse;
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

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Transport: routes, vehicles and student assignments. URL rule allows OWNER, PRINCIPAL, ACCOUNTANT; writes OWNER, PRINCIPAL. */
@Controller
@RequestMapping("/transport")
public class TransportController {

    private static final String WRITE = "hasAnyRole('OWNER','PRINCIPAL')";

    private final TransportService transportService;

    public TransportController(TransportService transportService) {
        this.transportService = transportService;
    }

    @GetMapping
    public String index() {
        return "redirect:/transport/routes";
    }

    // ---------------------------------------------------------------- routes

    @GetMapping("/routes")
    public String routes(Model model) {
        List<TransportRoute> routes = transportService.routes();
        List<Vehicle> vehicles = new ArrayList<>();
        routes.forEach(r -> vehicles.add(r.getVehicle()));
        model.addAttribute("routes", routes);
        model.addAttribute("studentCounts", transportService.activeStudentCounts());
        model.addAttribute("expiring", transportService.expiringVehicleIds(vehicles));
        return "transport/routes";
    }

    @GetMapping("/routes/new")
    @PreAuthorize(WRITE)
    public String newRoute(Model model) {
        model.addAttribute("routeForm", new RouteForm());
        return routeFormView(model);
    }

    @PostMapping("/routes")
    @PreAuthorize(WRITE)
    public String createRoute(@Valid @ModelAttribute("routeForm") RouteForm form, BindingResult result,
                              Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return routeFormView(model);
        }
        TransportRoute saved = transportService.saveRoute(form);
        redirect.addFlashAttribute("successMessage", "Route " + saved.getRouteCode() + " created.");
        return "redirect:/transport/routes";
    }

    @GetMapping("/routes/{id}/edit")
    @PreAuthorize(WRITE)
    public String editRoute(@PathVariable Long id, Model model) {
        model.addAttribute("routeForm", transportService.routeFormFor(id));
        return routeFormView(model);
    }

    @PostMapping("/routes/{id}")
    @PreAuthorize(WRITE)
    public String updateRoute(@PathVariable Long id, @Valid @ModelAttribute("routeForm") RouteForm form,
                              BindingResult result, Model model, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            return routeFormView(model);
        }
        transportService.saveRoute(form);
        redirect.addFlashAttribute("successMessage", "Route updated.");
        return "redirect:/transport/routes";
    }

    @PostMapping("/routes/{id}/delete")
    @PreAuthorize(WRITE)
    public String deleteRoute(@PathVariable Long id, RedirectAttributes redirect) {
        transportService.deleteRoute(id);
        redirect.addFlashAttribute("successMessage", "Route deleted.");
        return "redirect:/transport/routes";
    }

    private String routeFormView(Model model) {
        model.addAttribute("vehicles", transportService.vehicles());
        return "transport/route-form";
    }

    // ---------------------------------------------------------------- vehicles

    @GetMapping("/vehicles")
    public String vehicles(Model model) {
        List<Vehicle> vehicles = transportService.vehicles();
        model.addAttribute("vehicles", vehicles);
        model.addAttribute("expiring", transportService.expiringVehicleIds(vehicles));
        model.addAttribute("warningDays", TransportService.EXPIRY_WARNING_DAYS);
        return "transport/vehicles";
    }

    @GetMapping("/vehicles/new")
    @PreAuthorize(WRITE)
    public String newVehicle(Model model) {
        model.addAttribute("vehicleForm", new VehicleForm());
        return vehicleFormView(model);
    }

    @PostMapping("/vehicles")
    @PreAuthorize(WRITE)
    public String createVehicle(@Valid @ModelAttribute("vehicleForm") VehicleForm form, BindingResult result,
                                Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return vehicleFormView(model);
        }
        Vehicle saved = transportService.saveVehicle(form);
        redirect.addFlashAttribute("successMessage", "Vehicle " + saved.getRegistrationNumber() + " added.");
        return "redirect:/transport/vehicles";
    }

    @GetMapping("/vehicles/{id}/edit")
    @PreAuthorize(WRITE)
    public String editVehicle(@PathVariable Long id, Model model) {
        model.addAttribute("vehicleForm", transportService.vehicleFormFor(id));
        return vehicleFormView(model);
    }

    @PostMapping("/vehicles/{id}")
    @PreAuthorize(WRITE)
    public String updateVehicle(@PathVariable Long id, @Valid @ModelAttribute("vehicleForm") VehicleForm form,
                                BindingResult result, Model model, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            return vehicleFormView(model);
        }
        transportService.saveVehicle(form);
        redirect.addFlashAttribute("successMessage", "Vehicle updated.");
        return "redirect:/transport/vehicles";
    }

    @PostMapping("/vehicles/{id}/delete")
    @PreAuthorize(WRITE)
    public String deleteVehicle(@PathVariable Long id, RedirectAttributes redirect) {
        transportService.deleteVehicle(id);
        redirect.addFlashAttribute("successMessage", "Vehicle deleted.");
        return "redirect:/transport/vehicles";
    }

    private String vehicleFormView(Model model) {
        model.addAttribute("vehicleTypes", VehicleType.values());
        return "transport/vehicle-form";
    }

    // ---------------------------------------------------------------- student assignments

    @GetMapping("/students")
    public String students(@RequestParam(required = false) Long routeId, Model model) {
        model.addAttribute("assignments", transportService.assignments(routeId));
        model.addAttribute("routes", transportService.routes());
        model.addAttribute("routeId", routeId);
        return "transport/students";
    }

    @GetMapping("/students/export")
    public void exportStudents(@RequestParam(required = false) Long routeId, HttpServletResponse response)
            throws IOException {
        List<List<Object>> rows = new ArrayList<>();
        for (StudentTransport st : transportService.assignments(routeId)) {
            rows.add(List.of(st.getStudent().getAdmissionNo(), st.getStudent().getFullName(),
                    st.getStudent().getSection().getDisplayName(), st.getRoute().getRouteCode(), st.getRoute().getName(),
                    st.getPickupPoint(), st.getRoute().getMonthlyFee(), st.getStartDate(),
                    st.getEndDate() == null ? "" : st.getEndDate(), st.isActive() ? "Active" : "Inactive"));
        }
        ExcelExporter.writeToResponse(response, "transport-students-" + LocalDate.now() + ".xlsx", "Transport",
                List.of("Admission No", "Student", "Class/Course", "Route code", "Route", "Pickup point", "Monthly fee",
                        "Start date", "End date", "Status"), rows);
    }

    @GetMapping("/students/assign")
    @PreAuthorize(WRITE)
    public String assignForm(@RequestParam(required = false) Long routeId, Model model) {
        StudentTransportForm form = new StudentTransportForm();
        form.setRouteId(routeId);
        form.setStartDate(LocalDate.now());
        model.addAttribute("studentTransportForm", form);
        return assignFormView(model, form);
    }

    @PostMapping("/students/assign")
    @PreAuthorize(WRITE)
    public String assign(@Valid @ModelAttribute("studentTransportForm") StudentTransportForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        form.setId(null);
        if (result.hasErrors()) {
            return assignFormView(model, form);
        }
        StudentTransport saved = transportService.assign(form);
        redirect.addFlashAttribute("successMessage", "Student assigned to route " + saved.getRoute().getRouteCode() + ".");
        return "redirect:/transport/students";
    }

    @GetMapping("/students/{id}/edit")
    @PreAuthorize(WRITE)
    public String editAssignment(@PathVariable Long id, Model model) {
        StudentTransportForm form = transportService.assignmentFormFor(id);
        model.addAttribute("studentTransportForm", form);
        return assignFormView(model, form);
    }

    @PostMapping("/students/{id}")
    @PreAuthorize(WRITE)
    public String updateAssignment(@PathVariable Long id,
                                   @Valid @ModelAttribute("studentTransportForm") StudentTransportForm form,
                                   BindingResult result, Model model, RedirectAttributes redirect) {
        form.setId(id);
        if (result.hasErrors()) {
            return assignFormView(model, form);
        }
        transportService.assign(form);
        redirect.addFlashAttribute("successMessage", "Transport assignment updated.");
        return "redirect:/transport/students";
    }

    @PostMapping("/students/{id}/deactivate")
    @PreAuthorize(WRITE)
    public String deactivate(@PathVariable Long id, RedirectAttributes redirect) {
        transportService.deactivate(id);
        redirect.addFlashAttribute("successMessage", "Transport stopped for the student.");
        return "redirect:/transport/students";
    }

    private String assignFormView(Model model, StudentTransportForm form) {
        if (form.getId() != null) {
            model.addAttribute("assignment", transportService.getAssignment(form.getId()));
        }
        model.addAttribute("students", transportService.activeStudents());
        model.addAttribute("routes", transportService.routes());
        model.addAttribute("studentCounts", transportService.activeStudentCounts());
        return "transport/assign-form";
    }
}
