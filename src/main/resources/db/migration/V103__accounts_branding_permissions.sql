-- Administrator, owner and employee roles, permissions, account locking, activation links, theme colours, profile photos.
-- The first statement can fail (a school already named PLATFORM); then nothing has been changed yet.
UPDATE schools SET code = 'PLATFORM' WHERE platform = TRUE;

-- The platform's role gives its name to the role that runs one school. The order matters: names are unique.
UPDATE roles SET name = 'ROLE_SUPER_ADMIN', description = 'Administrator: adds, blocks and supports schools' WHERE name = 'ROLE_OWNER';
UPDATE roles SET name = 'ROLE_OWNER', description = 'Owner: full access to one school' WHERE name = 'ROLE_ADMIN';
INSERT INTO roles (name, description, created_at, version)
VALUES ('ROLE_EMPLOYEE', 'Employee: own record, salary slips, books and notices', CURRENT_TIMESTAMP, 0);

ALTER TABLE schools ADD COLUMN blocked BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE schools ADD COLUMN status_note VARCHAR(255);

ALTER TABLE users ADD COLUMN failed_logins INT NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN locked_until DATETIME(6);
ALTER TABLE users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
-- API tokens issued before this moment are refused.
ALTER TABLE users ADD COLUMN credentials_changed_at DATETIME(6);
ALTER TABLE users ADD COLUMN photo_url VARCHAR(255);

-- RESET (forgot password) or ACTIVATION (first password of a new account).
ALTER TABLE password_reset_tokens ADD COLUMN purpose VARCHAR(20) NOT NULL DEFAULT 'RESET';

-- Look of one school. No row, or an empty column, means the built-in look.
CREATE TABLE school_settings (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id         BIGINT      NOT NULL,
    primary_color     VARCHAR(7),
    secondary_color   VARCHAR(7),
    background_color  VARCHAR(7),
    sidebar_color     VARCHAR(7),
    header_color      VARCHAR(7),
    button_color      VARCHAR(7),
    footer_text       VARCHAR(300),
    created_at        DATETIME(6) NOT NULL,
    updated_at        DATETIME(6),
    version           BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uk_school_settings_school UNIQUE (school_id),
    CONSTRAINT fk_school_settings_school FOREIGN KEY (school_id) REFERENCES schools (id)
);

-- What the administrator can switch off for a role. The built-in rules decide what a role can have at most.
CREATE TABLE permissions (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(40)  NOT NULL,
    name        VARCHAR(80)  NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6),
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_permission_code UNIQUE (code)
);
CREATE TABLE role_permissions (
    role_id        BIGINT NOT NULL,
    permission_id  BIGINT NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions (id) ON DELETE CASCADE
);
INSERT INTO permissions (code, name, created_at, version) VALUES
 ('STUDENTS', 'Students and admissions', CURRENT_TIMESTAMP, 0),
 ('TEACHERS', 'Teachers', CURRENT_TIMESTAMP, 0),
 ('EMPLOYEES', 'Employees', CURRENT_TIMESTAMP, 0),
 ('ACADEMICS', 'Classes and subjects', CURRENT_TIMESTAMP, 0),
 ('ATTENDANCE', 'Attendance', CURRENT_TIMESTAMP, 0),
 ('TIMETABLE', 'Timetable', CURRENT_TIMESTAMP, 0),
 ('EXAMS', 'Exams and results', CURRENT_TIMESTAMP, 0),
 ('FEES', 'Fees', CURRENT_TIMESTAMP, 0),
 ('SALARY', 'Salary', CURRENT_TIMESTAMP, 0),
 ('LIBRARY', 'Library', CURRENT_TIMESTAMP, 0),
 ('TRANSPORT', 'Transport', CURRENT_TIMESTAMP, 0);

-- Everything each role could do before stays allowed. Same table as com.school.entity.enums.Permission (tested).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON
    (r.name = 'ROLE_PRINCIPAL' AND p.code IN ('STUDENTS', 'TEACHERS', 'EMPLOYEES', 'ACADEMICS', 'ATTENDANCE', 'TIMETABLE', 'EXAMS', 'FEES', 'LIBRARY', 'TRANSPORT'))
 OR (r.name = 'ROLE_TEACHER' AND p.code IN ('STUDENTS', 'TEACHERS', 'ACADEMICS', 'ATTENDANCE', 'TIMETABLE', 'EXAMS'))
 OR (r.name = 'ROLE_ACCOUNTANT' AND p.code IN ('STUDENTS', 'TEACHERS', 'EMPLOYEES', 'ACADEMICS', 'ATTENDANCE', 'TIMETABLE', 'EXAMS', 'FEES', 'SALARY', 'TRANSPORT'))
 OR (r.name = 'ROLE_LIBRARIAN' AND p.code = 'LIBRARY')
 OR (r.name = 'ROLE_EMPLOYEE' AND p.code IN ('SALARY', 'LIBRARY'))
 OR (r.name IN ('ROLE_STUDENT', 'ROLE_PARENT') AND p.code IN ('ATTENDANCE', 'TIMETABLE', 'EXAMS', 'FEES', 'LIBRARY'));
