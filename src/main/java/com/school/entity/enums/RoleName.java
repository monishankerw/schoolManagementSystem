package com.school.entity.enums;

/** Application roles. Stored in the roles table with the ROLE_ prefix used by Spring Security. */
public enum RoleName {
    OWNER, PRINCIPAL, TEACHER, STUDENT, PARENT, ACCOUNTANT, LIBRARIAN,
    /** Staff without a specialised role: sees only their own record. */
    EMPLOYEE,
    /** Runs the platform: adds and pauses schools. Never available inside a school. */
    SUPER_ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }
}
