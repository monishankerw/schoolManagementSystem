package com.school.controller;

import com.school.entity.Employee;
import com.school.entity.SalaryPayment;
import com.school.entity.enums.PaymentStatus;
import com.school.repository.EmployeeRepository;
import com.school.repository.SalaryPaymentRepository;
import com.school.repository.SalaryStructureRepository;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SalaryControllerIT {

    @Autowired MockMvc mvc;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired SalaryPaymentRepository paymentRepository;
    @Autowired SalaryStructureRepository structureRepository;

    private final String lastMonth = YearMonth.now().minusMonths(1).toString();

    private Employee byCode(String code) {
        return employeeRepository.findAll().stream().filter(e -> e.getEmployeeCode().equals(code)).findFirst().orElseThrow();
    }

    private MockHttpServletRequestBuilder payRequest(Long employeeId, String reference) {
        return post("/salary/pay").with(csrf())
                .param("employeeId", employeeId.toString())
                .param("salaryMonth", lastMonth)
                .param("paymentDate", java.time.LocalDate.now().toString())
                .param("paymentMode", "BANK_TRANSFER")
                .param("transactionRef", "NEFT12345")
                .param("paymentReference", reference);
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void payrollPageListsEmployeesWithStructures() throws Exception {
        mvc.perform(get("/salary").param("month", lastMonth))
                .andExpect(status().isOk())
                .andExpect(view().name("salary/payroll"))
                .andExpect(model().attribute("rows", Matchers.hasSize((int) structureRepository.count())))
                .andExpect(model().attribute("month", lastMonth));
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void payFormHasDefaultsAndIdempotencyKey() throws Exception {
        Employee e = byCode("EMP-0007");
        int days = YearMonth.parse(lastMonth).lengthOfMonth();
        mvc.perform(get("/salary/pay").param("employeeId", e.getId().toString()).param("month", lastMonth))
                .andExpect(status().isOk())
                .andExpect(view().name("salary/pay"))
                .andExpect(model().attribute("paymentForm", Matchers.allOf(
                        Matchers.hasProperty("workingDays", Matchers.equalTo(days)),
                        Matchers.hasProperty("paidDays", Matchers.equalTo(days)),
                        Matchers.hasProperty("paymentReference", Matchers.notNullValue()))));
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void payOnceThenSecondPaymentForSameMonthRejected() throws Exception {
        Employee e = byCode("EMP-0002");
        String ref = UUID.randomUUID().toString();
        mvc.perform(payRequest(e.getId(), ref))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/salary?month=" + lastMonth));

        SalaryPayment p = paymentRepository.findByEmployeeIdAndSalaryMonth(e.getId(), lastMonth).orElseThrow();
        // Demo teaching structure: gross 75600, deductions 5400 + 200 + 3500 (full month, no attendance)
        assertThat(p.getGrossAmount()).isEqualByComparingTo("75600.00");
        assertThat(p.getDeductions()).isEqualByComparingTo("9100.00");
        assertThat(p.getNetAmount()).isEqualByComparingTo("66500.00");
        assertThat(p.getRemarks()).contains("NEFT12345");

        // Same idempotency key (double submit): original payment returned, nothing new created
        mvc.perform(payRequest(e.getId(), ref)).andExpect(status().is3xxRedirection());
        assertThat(paymentRepository.findByEmployeeId(e.getId())).hasSize(1);

        // New form (new key) for the same month: rejected
        mvc.perform(payRequest(e.getId(), UUID.randomUUID().toString())
                        .header("Referer", "http://localhost/salary/pay?employeeId=" + e.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/salary/pay?employeeId=" + e.getId()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attribute("errorMessage", Matchers.containsString("already been paid")));
        assertThat(paymentRepository.findByEmployeeId(e.getId())).hasSize(1);
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void paidDaysAboveWorkingDaysFailsValidation() throws Exception {
        Employee e = byCode("EMP-0003");
        mvc.perform(payRequest(e.getId(), UUID.randomUUID().toString()).param("workingDays", "26").param("paidDays", "27"))
                .andExpect(status().isOk())
                .andExpect(view().name("salary/pay"))
                .andExpect(model().attributeHasErrors("paymentForm"));
        assertThat(paymentRepository.existsByEmployeeIdAndSalaryMonth(e.getId(), lastMonth)).isFalse();
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void nonCashWithoutTransactionRefFailsValidation() throws Exception {
        Employee e = byCode("EMP-0003");
        mvc.perform(payRequest(e.getId(), UUID.randomUUID().toString()).param("transactionRef", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("salary/pay"))
                .andExpect(model().attributeHasErrors("paymentForm"));
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void slipPdfAndAdminCancel() throws Exception {
        Employee e = byCode("EMP-0004");
        mvc.perform(payRequest(e.getId(), UUID.randomUUID().toString())).andExpect(status().is3xxRedirection());
        SalaryPayment p = paymentRepository.findByEmployeeIdAndSalaryMonth(e.getId(), lastMonth).orElseThrow();

        mvc.perform(get("/salary/payments/" + p.getId() + "/slip"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));

        mvc.perform(post("/salary/payments/" + p.getId() + "/cancel").with(csrf()).param("reason", "Wrong bank account"))
                .andExpect(status().is3xxRedirection());
        assertThat(paymentRepository.findById(p.getId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.CANCELLED);

        // A cancelled month can be paid again
        mvc.perform(payRequest(e.getId(), UUID.randomUUID().toString())).andExpect(status().is3xxRedirection());
        assertThat(paymentRepository.findById(p.getId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void structureListAndExport() throws Exception {
        mvc.perform(get("/salary/structure"))
                .andExpect(status().isOk())
                .andExpect(view().name("salary/structure"))
                .andExpect(model().attributeExists("structures", "structureForm"));
        mvc.perform(get("/salary/export").param("month", lastMonth))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void updateStructure() throws Exception {
        Employee e = byCode("EMP-0007");
        Long id = structureRepository.findByEmployeeId(e.getId()).orElseThrow().getId();
        mvc.perform(post("/salary/structure").with(csrf())
                        .param("id", id.toString()).param("employeeId", e.getId().toString())
                        .param("basicPay", "32000").param("hra", "12000").param("da", "6000").param("conveyance", "1600")
                        .param("otherAllowances", "2000").param("pfDeduction", "3840").param("professionalTax", "200")
                        .param("tds", "1200").param("otherDeductions", "0").param("effectiveFrom", "2026-04-01"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/salary/structure"));
        assertThat(structureRepository.findByEmployeeId(e.getId()).orElseThrow().getBasicPay()).isEqualByComparingTo("32000");
    }

    @Test
    @WithMockUser(roles = "ACCOUNTANT")
    void accountantCannotCancel() throws Exception {
        mvc.perform(post("/salary/payments/1/cancel").with(csrf()).param("reason", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void teacherForbidden() throws Exception {
        mvc.perform(get("/salary")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "PRINCIPAL")
    void principalForbidden() throws Exception {
        mvc.perform(get("/salary/structure")).andExpect(status().isForbidden());
    }
}
