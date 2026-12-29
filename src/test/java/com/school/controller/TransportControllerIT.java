package com.school.controller;

import com.school.entity.StudentTransport;
import com.school.entity.TransportRoute;
import com.school.entity.Vehicle;
import com.school.repository.StudentTransportRepository;
import com.school.repository.TransportRouteRepository;
import com.school.repository.VehicleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TransportControllerIT {

    @Autowired MockMvc mvc;
    @Autowired VehicleRepository vehicleRepository;
    @Autowired TransportRouteRepository routeRepository;
    @Autowired StudentTransportRepository assignmentRepository;
    @Autowired EntityManager em;

    private Long studentId(String admissionNo) {
        return em.createQuery("select s.id from Student s where s.admissionNo = :no", Long.class)
                .setParameter("no", admissionNo).getSingleResult();
    }

    private TransportRoute route(String code) {
        return routeRepository.findAllWithVehicle().stream().filter(r -> r.getRouteCode().equals(code))
                .findFirst().orElseThrow();
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void adminCreatesVehicleRouteAndAssignsStudent() throws Exception {
        mvc.perform(post("/transport/vehicles").with(csrf())
                        .param("registrationNumber", "HR26 DK 4321").param("vehicleType", "VAN")
                        .param("capacity", "1").param("driverName", "Mohan").param("driverPhone", "9811100009")
                        .param("insuranceExpiry", LocalDate.now().plusDays(10).toString()).param("active", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transport/vehicles"));
        Vehicle van = vehicleRepository.findAllByOrderByRegistrationNumberAsc().stream()
                .filter(v -> v.getRegistrationNumber().equals("HR26DK4321")).findFirst().orElseThrow();

        mvc.perform(get("/transport/vehicles"))
                .andExpect(status().isOk())
                .andExpect(view().name("transport/vehicles"))
                .andExpect(model().attribute("expiring", org.hamcrest.Matchers.hasItem(van.getId())));

        mvc.perform(post("/transport/routes").with(csrf())
                        .param("routeCode", "r-09").param("name", "Test Route").param("startPoint", "A")
                        .param("endPoint", "School").param("monthlyFee", "1500").param("vehicleId", van.getId().toString()))
                .andExpect(status().is3xxRedirection());
        TransportRoute route = route("R-09");

        mvc.perform(post("/transport/students/assign").with(csrf())
                        .param("studentId", studentId("ADM202600003").toString())
                        .param("routeId", route.getId().toString()).param("pickupPoint", "Gate 2")
                        .param("startDate", LocalDate.now().toString()).param("active", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transport/students"));
        assertThat(assignmentRepository.countByRouteIdAndActiveTrue(route.getId())).isEqualTo(1);

        // capacity 1 reached
        mvc.perform(post("/transport/students/assign").with(csrf())
                        .header("Referer", "http://localhost/transport/students/assign")
                        .param("studentId", studentId("ADM202600005").toString())
                        .param("routeId", route.getId().toString()).param("pickupPoint", "Gate 2")
                        .param("startDate", LocalDate.now().toString()).param("active", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "http://localhost/transport/students/assign"))
                .andExpect(flash().attributeExists("errorMessage"));

        // the vehicle is now in use and cannot be deleted
        mvc.perform(post("/transport/vehicles/" + van.getId() + "/delete").with(csrf())
                        .header("Referer", "http://localhost/transport/vehicles"))
                .andExpect(flash().attributeExists("errorMessage"));
        assertThat(vehicleRepository.existsById(van.getId())).isTrue();
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void duplicateAssignmentRejectedAndDeactivateWorks() throws Exception {
        Long student = studentId("ADM202600001"); // on R-01 in demo data
        mvc.perform(post("/transport/students/assign").with(csrf())
                        .header("Referer", "http://localhost/transport/students/assign")
                        .param("studentId", student.toString())
                        .param("routeId", route("R-02").getId().toString()).param("pickupPoint", "Palam")
                        .param("startDate", LocalDate.now().toString()).param("active", "true"))
                .andExpect(flash().attributeExists("errorMessage"));

        StudentTransport st = assignmentRepository.findByStudentId(student).orElseThrow();
        mvc.perform(post("/transport/students/" + st.getId() + "/deactivate").with(csrf()))
                .andExpect(status().is3xxRedirection());
        em.flush();
        em.clear();
        StudentTransport after = assignmentRepository.findById(st.getId()).orElseThrow();
        assertThat(after.isActive()).isFalse();
        assertThat(after.getEndDate()).isNotNull();
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void routeWithActiveStudentsCannotBeDeleted() throws Exception {
        Long id = route("R-01").getId();
        mvc.perform(post("/transport/routes/" + id + "/delete").with(csrf())
                        .header("Referer", "http://localhost/transport/routes"))
                .andExpect(flash().attributeExists("errorMessage"));
        assertThat(routeRepository.existsById(id)).isTrue();
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void accountantCanReadButNotWrite() throws Exception {
        mvc.perform(get("/transport/routes"))
                .andExpect(status().isOk())
                .andExpect(view().name("transport/routes"))
                .andExpect(model().attributeExists("routes", "studentCounts", "expiring"));
        mvc.perform(get("/transport/students").param("routeId", route("R-01").getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("assignments", org.hamcrest.Matchers.hasSize(2)));
        mvc.perform(get("/transport/students/export")).andExpect(status().isOk());
        mvc.perform(get("/transport/routes/new")).andExpect(status().isForbidden());
        mvc.perform(post("/transport/vehicles").with(csrf()).param("registrationNumber", "DL1AB1234"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherIsForbidden() throws Exception {
        mvc.perform(get("/transport/routes")).andExpect(status().isForbidden());
    }
}
