package com.school.entity.enums;

import java.util.Set;

import static com.school.entity.enums.RoleName.ACCOUNTANT;
import static com.school.entity.enums.RoleName.EMPLOYEE;
import static com.school.entity.enums.RoleName.LIBRARIAN;
import static com.school.entity.enums.RoleName.PARENT;
import static com.school.entity.enums.RoleName.PRINCIPAL;
import static com.school.entity.enums.RoleName.STUDENT;
import static com.school.entity.enums.RoleName.TEACHER;

/**
 * Areas of the application the administrator can switch off for a role. The roles listed here are the ones the
 * built-in security rules let in: a permission can take access away from them, never give it to another role.
 */
public enum Permission {
    STUDENTS("Students and admissions", PRINCIPAL, TEACHER, ACCOUNTANT),
    TEACHERS("Teachers", PRINCIPAL, TEACHER, ACCOUNTANT),
    EMPLOYEES("Employees", PRINCIPAL, ACCOUNTANT),
    ACADEMICS("Classes and subjects", PRINCIPAL, TEACHER, ACCOUNTANT),
    ATTENDANCE("Attendance", PRINCIPAL, TEACHER, ACCOUNTANT, STUDENT, PARENT),
    TIMETABLE("Timetable", PRINCIPAL, TEACHER, ACCOUNTANT, STUDENT, PARENT),
    EXAMS("Exams and results", PRINCIPAL, TEACHER, ACCOUNTANT, STUDENT, PARENT),
    FEES("Fees", PRINCIPAL, ACCOUNTANT, STUDENT, PARENT),
    SALARY("Salary", ACCOUNTANT, EMPLOYEE),
    LIBRARY("Library", PRINCIPAL, LIBRARIAN, EMPLOYEE, STUDENT, PARENT),
    TRANSPORT("Transport", PRINCIPAL, ACCOUNTANT),
    HOMEWORK("Homework", PRINCIPAL, TEACHER, STUDENT, PARENT),
    LEAVE("Leave", PRINCIPAL, TEACHER, ACCOUNTANT, LIBRARIAN, EMPLOYEE, STUDENT, PARENT),
    DOCUMENTS("Documents", PRINCIPAL, TEACHER, ACCOUNTANT, LIBRARIAN, EMPLOYEE, STUDENT, PARENT);

    private final String label;
    private final Set<RoleName> roles;

    Permission(String label, RoleName... roles) {
        this.label = label;
        this.roles = Set.of(roles);
    }

    public String getLabel() {
        return label;
    }

    public boolean isAvailableTo(RoleName role) {
        return roles.contains(role);
    }
}
