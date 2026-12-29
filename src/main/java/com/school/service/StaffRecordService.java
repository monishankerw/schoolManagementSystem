package com.school.service;

import com.school.entity.BookIssue;
import com.school.entity.Employee;
import com.school.entity.SalaryPayment;
import com.school.exception.ResourceNotFoundException;
import com.school.repository.BookIssueRepository;
import com.school.repository.EmployeeRepository;
import com.school.repository.SalaryPaymentRepository;
import com.school.security.SecurityUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A staff member's own record. Everything is found through the signed-in account, never through an id from the page. */
@Service
public class StaffRecordService {

    private final EmployeeRepository employees;
    private final SalaryPaymentRepository salaries;
    private final BookIssueRepository books;

    public StaffRecordService(EmployeeRepository employees, SalaryPaymentRepository salaries, BookIssueRepository books) {
        this.employees = employees;
        this.salaries = salaries;
        this.books = books;
    }

    /** Empty for office accounts that belong to nobody on record. */
    @Transactional(readOnly = true)
    public Optional<Employee> of(SecurityUser user) {
        return employees.findByUserId(user.getId());
    }

    @Transactional(readOnly = true)
    public List<SalaryPayment> salaries(Employee employee) {
        return salaries.findByEmployeeId(employee.getId());
    }

    @Transactional(readOnly = true)
    public List<BookIssue> books(Employee employee) {
        return books.findByEmployeeId(employee.getId());
    }

    /** The answer for somebody else's slip is the same as for one that does not exist. */
    @Transactional(readOnly = true)
    public void requireOwnSlip(SecurityUser user, Long paymentId) {
        Long own = of(user).map(Employee::getId).orElse(null);
        salaries.findWithDetailsById(paymentId).filter(p -> Objects.equals(p.getEmployee().getId(), own))
                .orElseThrow(() -> new ResourceNotFoundException("Salary slip", paymentId));
    }
}
