package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.service.*;
import jakarta.validation.Valid;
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

import java.util.List;

/** Vehicles, routes and the students assigned to them. */
@RestController
@RequestMapping("/api/transport")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','ACCOUNTANT')")
public class TransportApiController {

    private final TransportService transport;

    public TransportApiController(TransportService transport) {
        this.transport = transport;
    }

    @GetMapping("/vehicles")
    @Transactional(readOnly = true)
    public List<VehicleView> vehicles() {
        return transport.vehicles().stream().map(VehicleView::of).toList();
    }

    @GetMapping("/vehicles/{id}")
    @Transactional(readOnly = true)
    public VehicleView vehicle(@PathVariable Long id) {
        return VehicleView.of(transport.getVehicle(id));
    }

    @PostMapping("/vehicles")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleView createVehicle(@Valid @RequestBody VehicleForm form) {
        form.setId(null);
        return VehicleView.of(transport.getVehicle(transport.saveVehicle(form).getId()));
    }

    @PutMapping("/vehicles/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public VehicleView updateVehicle(@PathVariable Long id, @Valid @RequestBody VehicleForm form) {
        form.setId(id);
        transport.saveVehicle(form);
        return VehicleView.of(transport.getVehicle(id));
    }

    @DeleteMapping("/vehicles/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVehicle(@PathVariable Long id) {
        transport.deleteVehicle(id);
    }

    @GetMapping("/routes")
    @Transactional(readOnly = true)
    public List<RouteView> routes() {
        return transport.routes().stream().map(RouteView::of).toList();
    }

    @GetMapping("/routes/{id}")
    @Transactional(readOnly = true)
    public RouteView route(@PathVariable Long id) {
        return RouteView.of(transport.getRoute(id));
    }

    @PostMapping("/routes")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public RouteView createRoute(@Valid @RequestBody RouteForm form) {
        form.setId(null);
        return RouteView.of(transport.getRoute(transport.saveRoute(form).getId()));
    }

    @PutMapping("/routes/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public RouteView updateRoute(@PathVariable Long id, @Valid @RequestBody RouteForm form) {
        form.setId(id);
        transport.saveRoute(form);
        return RouteView.of(transport.getRoute(id));
    }

    @DeleteMapping("/routes/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRoute(@PathVariable Long id) {
        transport.deleteRoute(id);
    }

    @GetMapping("/students")
    @Transactional(readOnly = true)
    public List<AssignmentView> assignments(@RequestParam(required = false) Long routeId) {
        return transport.assignments(routeId).stream().map(AssignmentView::of).toList();
    }

    @GetMapping("/students/{id}")
    @Transactional(readOnly = true)
    public AssignmentView assignment(@PathVariable Long id) {
        return AssignmentView.of(transport.getAssignment(id));
    }

    @PostMapping("/students")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentView createAssignment(@Valid @RequestBody StudentTransportForm form) {
        form.setId(null);
        return AssignmentView.of(transport.getAssignment(transport.assign(form).getId()));
    }

    @PutMapping("/students/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public AssignmentView updateAssignment(@PathVariable Long id, @Valid @RequestBody StudentTransportForm form) {
        form.setId(id);
        transport.assign(form);
        return AssignmentView.of(transport.getAssignment(id));
    }

    @PostMapping("/students/{id}/deactivate")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public AssignmentView deactivate(@PathVariable Long id) {
        transport.deactivate(id);
        return AssignmentView.of(transport.getAssignment(id));
    }
}
