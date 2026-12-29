-- Many schools in one database. Every row of these tables now belongs to a school; existing rows go to the first one.
-- Numbered after the demo data (V100), so demo rows get their school too. Later migrations continue from 102.
ALTER TABLE schools ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
-- The platform row is not a school: it only holds the owner's login. It has no students, staff or settings.
ALTER TABLE schools ADD COLUMN platform BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE academic_years ADD COLUMN school_id BIGINT;
UPDATE academic_years SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE academic_years MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE academic_years ADD CONSTRAINT fk_academic_years_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE academic_years DROP CONSTRAINT uk_academic_year_name;
ALTER TABLE academic_years ADD CONSTRAINT uk_academic_year_name UNIQUE (school_id, name);

ALTER TABLE users ADD COLUMN school_id BIGINT;
UPDATE users SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE users MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE users ADD CONSTRAINT fk_users_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE users DROP CONSTRAINT uk_user_username;
ALTER TABLE users ADD CONSTRAINT uk_user_username UNIQUE (school_id, username);
ALTER TABLE users DROP CONSTRAINT uk_user_email;
ALTER TABLE users ADD CONSTRAINT uk_user_email UNIQUE (school_id, email);

ALTER TABLE employees ADD COLUMN school_id BIGINT;
UPDATE employees SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE employees MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE employees ADD CONSTRAINT fk_employees_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE employees DROP CONSTRAINT uk_employee_code;
ALTER TABLE employees ADD CONSTRAINT uk_employee_code UNIQUE (school_id, employee_code);
ALTER TABLE employees DROP CONSTRAINT uk_employee_email;
ALTER TABLE employees ADD CONSTRAINT uk_employee_email UNIQUE (school_id, email);

ALTER TABLE teachers ADD COLUMN school_id BIGINT;
UPDATE teachers SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE teachers MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE teachers ADD CONSTRAINT fk_teachers_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE classes ADD COLUMN school_id BIGINT;
UPDATE classes SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE classes MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE classes ADD CONSTRAINT fk_classes_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE classes DROP CONSTRAINT uk_class_name;
ALTER TABLE classes ADD CONSTRAINT uk_class_name UNIQUE (school_id, name);

ALTER TABLE sections ADD COLUMN school_id BIGINT;
UPDATE sections SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE sections MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE sections ADD CONSTRAINT fk_sections_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE subjects ADD COLUMN school_id BIGINT;
UPDATE subjects SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE subjects MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE subjects ADD CONSTRAINT fk_subjects_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE parents ADD COLUMN school_id BIGINT;
UPDATE parents SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE parents MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE parents ADD CONSTRAINT fk_parents_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE students ADD COLUMN school_id BIGINT;
UPDATE students SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE students MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE students ADD CONSTRAINT fk_students_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE students DROP CONSTRAINT uk_student_admission_no;
ALTER TABLE students ADD CONSTRAINT uk_student_admission_no UNIQUE (school_id, admission_no);

ALTER TABLE admissions ADD COLUMN school_id BIGINT;
UPDATE admissions SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE admissions MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE admissions ADD CONSTRAINT fk_admissions_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE admissions DROP CONSTRAINT uk_admission_application;
ALTER TABLE admissions ADD CONSTRAINT uk_admission_application UNIQUE (school_id, application_no);

ALTER TABLE student_attendance ADD COLUMN school_id BIGINT;
UPDATE student_attendance SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE student_attendance MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE student_attendance ADD CONSTRAINT fk_student_attendance_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE teacher_attendance ADD COLUMN school_id BIGINT;
UPDATE teacher_attendance SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE teacher_attendance MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE teacher_attendance ADD CONSTRAINT fk_teacher_attendance_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE fee_structure ADD COLUMN school_id BIGINT;
UPDATE fee_structure SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE fee_structure MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE fee_structure ADD CONSTRAINT fk_fee_structure_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE fee_payments ADD COLUMN school_id BIGINT;
UPDATE fee_payments SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE fee_payments MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE fee_payments ADD CONSTRAINT fk_fee_payments_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE fee_payments DROP CONSTRAINT uk_fee_payment_reference;
ALTER TABLE fee_payments ADD CONSTRAINT uk_fee_payment_reference UNIQUE (school_id, payment_reference);
ALTER TABLE fee_payments DROP CONSTRAINT uk_fee_payment_txn;
ALTER TABLE fee_payments ADD CONSTRAINT uk_fee_payment_txn UNIQUE (school_id, payment_mode, transaction_ref);

ALTER TABLE fee_receipts ADD COLUMN school_id BIGINT;
UPDATE fee_receipts SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE fee_receipts MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE fee_receipts ADD CONSTRAINT fk_fee_receipts_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE fee_receipts DROP CONSTRAINT uk_fee_receipt_no;
ALTER TABLE fee_receipts ADD CONSTRAINT uk_fee_receipt_no UNIQUE (school_id, receipt_no);

ALTER TABLE exams ADD COLUMN school_id BIGINT;
UPDATE exams SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE exams MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE exams ADD CONSTRAINT fk_exams_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE marks ADD COLUMN school_id BIGINT;
UPDATE marks SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE marks MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE marks ADD CONSTRAINT fk_marks_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE results ADD COLUMN school_id BIGINT;
UPDATE results SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE results MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE results ADD CONSTRAINT fk_results_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE timetables ADD COLUMN school_id BIGINT;
UPDATE timetables SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE timetables MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE timetables ADD CONSTRAINT fk_timetables_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE books ADD COLUMN school_id BIGINT;
UPDATE books SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE books MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE books ADD CONSTRAINT fk_books_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE books DROP CONSTRAINT uk_book_isbn;
ALTER TABLE books ADD CONSTRAINT uk_book_isbn UNIQUE (school_id, isbn);

ALTER TABLE book_issues ADD COLUMN school_id BIGINT;
UPDATE book_issues SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE book_issues MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE book_issues ADD CONSTRAINT fk_book_issues_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE vehicles ADD COLUMN school_id BIGINT;
UPDATE vehicles SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE vehicles MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE vehicles ADD CONSTRAINT fk_vehicles_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE vehicles DROP CONSTRAINT uk_vehicle_registration;
ALTER TABLE vehicles ADD CONSTRAINT uk_vehicle_registration UNIQUE (school_id, registration_number);

ALTER TABLE routes ADD COLUMN school_id BIGINT;
UPDATE routes SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE routes MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE routes ADD CONSTRAINT fk_routes_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE routes DROP CONSTRAINT uk_route_code;
ALTER TABLE routes ADD CONSTRAINT uk_route_code UNIQUE (school_id, route_code);

ALTER TABLE student_transport ADD COLUMN school_id BIGINT;
UPDATE student_transport SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE student_transport MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE student_transport ADD CONSTRAINT fk_student_transport_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE salary_structure ADD COLUMN school_id BIGINT;
UPDATE salary_structure SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE salary_structure MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE salary_structure ADD CONSTRAINT fk_salary_structure_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE salary_payments ADD COLUMN school_id BIGINT;
UPDATE salary_payments SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE salary_payments MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE salary_payments ADD CONSTRAINT fk_salary_payments_school FOREIGN KEY (school_id) REFERENCES schools (id);
ALTER TABLE salary_payments DROP CONSTRAINT uk_salary_payment_reference;
ALTER TABLE salary_payments ADD CONSTRAINT uk_salary_payment_reference UNIQUE (school_id, payment_reference);

ALTER TABLE notices ADD COLUMN school_id BIGINT;
UPDATE notices SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE notices MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE notices ADD CONSTRAINT fk_notices_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE notifications ADD COLUMN school_id BIGINT;
UPDATE notifications SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE notifications MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE notifications ADD CONSTRAINT fk_notifications_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE audit_logs ADD COLUMN school_id BIGINT;
UPDATE audit_logs SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE audit_logs MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE audit_logs ADD CONSTRAINT fk_audit_logs_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE media_files ADD COLUMN school_id BIGINT;
UPDATE media_files SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE media_files MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE media_files ADD CONSTRAINT fk_media_files_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE email_attachments ADD COLUMN school_id BIGINT;
UPDATE email_attachments SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE email_attachments MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE email_attachments ADD CONSTRAINT fk_email_attachments_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE password_reset_tokens ADD COLUMN school_id BIGINT;
UPDATE password_reset_tokens SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE password_reset_tokens MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE password_reset_tokens ADD CONSTRAINT fk_password_reset_tokens_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE otp_codes ADD COLUMN school_id BIGINT;
UPDATE otp_codes SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE otp_codes MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE otp_codes ADD CONSTRAINT fk_otp_codes_school FOREIGN KEY (school_id) REFERENCES schools (id);

ALTER TABLE registration_requests ADD COLUMN school_id BIGINT;
UPDATE registration_requests SET school_id = (SELECT MIN(id) FROM schools);
ALTER TABLE registration_requests MODIFY COLUMN school_id BIGINT NOT NULL;
ALTER TABLE registration_requests ADD CONSTRAINT fk_registration_requests_school FOREIGN KEY (school_id) REFERENCES schools (id);

INSERT INTO schools (name, code, platform, created_at, version) VALUES ('SmartSchool ERP', 'OWNER', TRUE, CURRENT_TIMESTAMP, 0);
INSERT INTO roles (name, description, created_at, version)
VALUES ('ROLE_OWNER', 'Owner of the platform: adds and pauses schools', CURRENT_TIMESTAMP, 0);
