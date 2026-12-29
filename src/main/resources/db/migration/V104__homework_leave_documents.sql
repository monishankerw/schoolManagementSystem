-- Homework, leave requests and documents. Every row belongs to one school.
CREATE TABLE homework (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id    BIGINT        NOT NULL,
    section_id   BIGINT        NOT NULL,
    subject_id   BIGINT        NOT NULL,
    title        VARCHAR(200)  NOT NULL,
    description  VARCHAR(4000) NOT NULL,
    due_date     DATE          NOT NULL,
    assigned_by  BIGINT,
    created_at   DATETIME(6)   NOT NULL,
    updated_at   DATETIME(6),
    version      BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT fk_homework_school FOREIGN KEY (school_id) REFERENCES schools (id),
    CONSTRAINT fk_homework_section FOREIGN KEY (section_id) REFERENCES sections (id),
    CONSTRAINT fk_homework_subject FOREIGN KEY (subject_id) REFERENCES subjects (id),
    CONSTRAINT fk_homework_user FOREIGN KEY (assigned_by) REFERENCES users (id) ON DELETE SET NULL
);
CREATE INDEX idx_homework_section ON homework (school_id, section_id, due_date);

-- Leave of one employee or one student.
CREATE TABLE leave_requests (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id      BIGINT       NOT NULL,
    employee_id    BIGINT,
    student_id     BIGINT,
    leave_type     VARCHAR(20)  NOT NULL,
    from_date      DATE         NOT NULL,
    to_date        DATE         NOT NULL,
    reason         VARCHAR(500) NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    requested_by   BIGINT,
    decided_by     BIGINT,
    decided_at     DATETIME(6),
    decision_note  VARCHAR(300),
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6),
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ck_leave_person CHECK ((employee_id IS NULL) <> (student_id IS NULL)),
    CONSTRAINT ck_leave_dates CHECK (to_date >= from_date),
    CONSTRAINT fk_leave_school FOREIGN KEY (school_id) REFERENCES schools (id),
    CONSTRAINT fk_leave_employee FOREIGN KEY (employee_id) REFERENCES employees (id),
    CONSTRAINT fk_leave_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT fk_leave_requested_by FOREIGN KEY (requested_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_leave_decided_by FOREIGN KEY (decided_by) REFERENCES users (id) ON DELETE SET NULL
);
CREATE INDEX idx_leave_status ON leave_requests (school_id, status, from_date);

-- Files of a student, an employee or a homework. The bytes are in a table of their own, so lists stay fast.
CREATE TABLE documents (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id     BIGINT       NOT NULL,
    student_id    BIGINT,
    employee_id   BIGINT,
    homework_id   BIGINT,
    title         VARCHAR(150) NOT NULL,
    file_name     VARCHAR(150) NOT NULL,
    content_type  VARCHAR(50)  NOT NULL,
    file_size     BIGINT       NOT NULL,
    uploaded_by   BIGINT,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6),
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_document_homework UNIQUE (homework_id),
    CONSTRAINT fk_document_school FOREIGN KEY (school_id) REFERENCES schools (id),
    CONSTRAINT fk_document_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT fk_document_employee FOREIGN KEY (employee_id) REFERENCES employees (id),
    CONSTRAINT fk_document_homework FOREIGN KEY (homework_id) REFERENCES homework (id) ON DELETE CASCADE,
    CONSTRAINT fk_document_user FOREIGN KEY (uploaded_by) REFERENCES users (id) ON DELETE SET NULL
);
CREATE TABLE document_contents (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id    BIGINT      NOT NULL,
    document_id  BIGINT      NOT NULL,
    content      LONGBLOB    NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    updated_at   DATETIME(6),
    version      BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uk_document_content UNIQUE (document_id),
    CONSTRAINT fk_document_content_school FOREIGN KEY (school_id) REFERENCES schools (id),
    CONSTRAINT fk_document_content FOREIGN KEY (document_id) REFERENCES documents (id) ON DELETE CASCADE
);

INSERT INTO permissions (code, name, created_at, version) VALUES
 ('HOMEWORK', 'Homework', CURRENT_TIMESTAMP, 0),
 ('LEAVE', 'Leave', CURRENT_TIMESTAMP, 0),
 ('DOCUMENTS', 'Documents', CURRENT_TIMESTAMP, 0);
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p WHERE
    (p.code = 'HOMEWORK' AND r.name IN ('ROLE_PRINCIPAL', 'ROLE_TEACHER', 'ROLE_STUDENT', 'ROLE_PARENT'))
 OR (p.code IN ('LEAVE', 'DOCUMENTS') AND r.name IN ('ROLE_PRINCIPAL', 'ROLE_TEACHER', 'ROLE_ACCOUNTANT', 'ROLE_LIBRARIAN',
     'ROLE_EMPLOYEE', 'ROLE_STUDENT', 'ROLE_PARENT'));
