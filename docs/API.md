# REST API

Every feature of the web pages is also available as JSON under `/api`. The API uses the same services as the pages, so the
rules, roles and the separation of schools are the same.

## Signing in

```bash
curl -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' -H 'X-School-Code: YOUR-CODE' \
  -d '{"username":"admin","password":"..."}'
```

The answer has an `accessToken`. Send it with every other call: `Authorization: Bearer <accessToken>`. The token belongs to
one school; `X-School-Code` is only needed for calls without a token. The administrator signs in with the code `PLATFORM`.

## Rules

* Dates are `2026-12-31`, months `2026-12`, times `08:40`.
* Lists with pages take `page` (from 0) and `size` (up to 100) and answer `items`, `page`, `size`, `totalItems`, `totalPages`.
* `201` created, `204` done without an answer, `400` invalid (`errors` names each field), `401` sign in, `403` not allowed,
  `404` not found (also for another school's records), `409` already exists.
* `temporaryPassword` is shown once and is `null` when you chose the password.
* Field names and checks of each body are in the class named in the last column (`src/main/java/com/school/dto`).

## Calls

### Sign in

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| POST | `/api/auth/register` | Anybody | `RegistrationForm` |
| POST | `/api/auth/setup` | Anybody on the server itself, or with the `APP_ADMIN_EMAIL` address, while no school has an account; returns `setupId` and sends a code | `FirstAccountForm` |
| POST | `/api/auth/setup/admin` | Anybody on the server itself, or with the `APP_SUPER_ADMIN_EMAIL` address, while there is no administrator; returns `setupId` and sends a code | `FirstAccountForm` |
| POST | `/api/auth/setup/verify` | Whoever has the `setupId` and the code; creates the first owner | `SetupCode` |
| POST | `/api/auth/setup/admin/verify` | Whoever has the `setupId` and the code; creates the administrator | `SetupCode` |
| POST | `/api/auth/forgot-password` | Anybody | `ForgotPasswordRequest` |
| POST | `/api/auth/reset-password` | Anybody | `ResetPasswordRequest` |
| POST | `/api/auth/otp/send` | Signed in |  |
| POST | `/api/auth/otp/verify` | Signed in | `OtpVerifyRequest` |
| POST | `/api/auth/login` | Anybody | `LoginRequest` |
| POST | `/api/auth/session` | The sign-in page (needs its CSRF header); starts a browser session and returns `redirect` | `LoginRequest` |
| POST | `/api/auth/refresh` | Anybody | `RefreshRequest` |
| GET | `/api/auth/me` | Signed in |  |

### Administrator

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/admin/schools` | SUPER_ADMIN |  |
| POST | `/api/admin/schools` | SUPER_ADMIN | `SchoolRegistrationForm` |
| POST | `/api/admin/schools/{id}/pause` | SUPER_ADMIN |  |
| POST | `/api/admin/schools/{id}/resume` | SUPER_ADMIN |  |
| POST | `/api/admin/schools/{id}/block` | SUPER_ADMIN | `{"reason"}` |
| GET | `/api/admin/schools/{id}/clean` | SUPER_ADMIN | what cleaning would delete; changes nothing |
| POST | `/api/admin/schools/{id}/clean` | SUPER_ADMIN | `{"code","password"}`; **deletes the school's records for good** (students, staff, other logins, fees, exams, ...). The school, its owners, settings, classes, subjects, fee structure and audit trail stay |
| PUT | `/api/admin/schools/{id}` | SUPER_ADMIN | `SchoolForm` |
| GET, POST | `/api/admin/schools/{id}/owners` | SUPER_ADMIN | `OwnerForm` |
| POST | `/api/admin/schools/{id}/owners/{userId}/reset-password` | SUPER_ADMIN | returns `temporaryPassword` |

### Logins by role

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/users` | OWNER | ?q, page, size, sort |
| GET | `/api/users/{id}` | OWNER |  |
| PUT | `/api/users/{id}` | OWNER | `UserForm` |
| POST | `/api/users/{id}/toggle` | OWNER |  |
| POST | `/api/users/register/student` | OWNER | `RegisterStudentForm` |
| POST | `/api/users/register/parent` | OWNER | `RegisterParentForm` |
| POST | `/api/users/register/teacher` | OWNER | `RegisterEmployeeForm` |
| POST | `/api/users/register/employee` | OWNER | `RegisterEmployeeForm` |
| POST | `/api/users/register/principal` | OWNER | `RegisterOfficeForm` |
| POST | `/api/users/register/admin` | OWNER | `RegisterOfficeForm` |
| GET | `/api/users/without-login` | OWNER | ?type, q, page, size |
| POST | `/api/users/without-login/{type}/{id}` | OWNER | ?role |

### Registration requests

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| POST | `/api/registration-requests` | Anybody, off by default | `AccountRequestForm` |
| GET | `/api/registration-requests` | OWNER | ?page, size |
| POST | `/api/registration-requests/{id}/approve` | OWNER | ?role |
| POST | `/api/registration-requests/{id}/reject` | OWNER |  |

### Students

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/students` | OWNER, PRINCIPAL, TEACHER, ACCOUNTANT | ?q, classId, sectionId, status, page, size, sort |
| GET | `/api/students/{id}` | OWNER, PRINCIPAL, TEACHER, ACCOUNTANT |  |
| GET | `/api/students/{id}/fees` | OWNER, PRINCIPAL, TEACHER, ACCOUNTANT |  |
| POST | `/api/students` | OWNER, PRINCIPAL | `StudentForm` |
| PUT | `/api/students/{id}` | OWNER, PRINCIPAL | `StudentForm` |
| DELETE | `/api/students/{id}` | OWNER |  |
| POST | `/api/students/{id}/logins` | OWNER |  |

### Employees and teachers

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/employees` | OWNER, PRINCIPAL, ACCOUNTANT | ?q, type, status, page, size, sort |
| GET | `/api/employees/{id}` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| POST | `/api/employees` | OWNER, PRINCIPAL | `EmployeeForm` |
| PUT | `/api/employees/{id}` | OWNER, PRINCIPAL | `EmployeeForm` |
| DELETE | `/api/employees/{id}` | OWNER |  |
| GET | `/api/teachers` | OWNER, PRINCIPAL, TEACHER, ACCOUNTANT | ?q, page, size |
| GET | `/api/teachers/{id}` | OWNER, PRINCIPAL, TEACHER, ACCOUNTANT |  |

### Classes, sections, subjects

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/academics/classes` | OWNER, PRINCIPAL, TEACHER |  |
| GET | `/api/academics/classes/{id}` | OWNER, PRINCIPAL, TEACHER |  |
| POST | `/api/academics/classes` | OWNER, PRINCIPAL | `SchoolClassForm` |
| PUT | `/api/academics/classes/{id}` | OWNER, PRINCIPAL | `SchoolClassForm` |
| DELETE | `/api/academics/classes/{id}` | OWNER, PRINCIPAL |  |
| GET | `/api/academics/sections` | OWNER, PRINCIPAL, TEACHER | ?classId |
| GET | `/api/academics/sections/{id}` | OWNER, PRINCIPAL, TEACHER |  |
| POST | `/api/academics/sections` | OWNER, PRINCIPAL | `SectionForm` |
| PUT | `/api/academics/sections/{id}` | OWNER, PRINCIPAL | `SectionForm` |
| DELETE | `/api/academics/sections/{id}` | OWNER, PRINCIPAL |  |
| GET | `/api/academics/subjects` | OWNER, PRINCIPAL, TEACHER | ?classId |
| GET | `/api/academics/subjects/{id}` | OWNER, PRINCIPAL, TEACHER |  |
| POST | `/api/academics/subjects` | OWNER, PRINCIPAL | `SubjectForm` |
| PUT | `/api/academics/subjects/{id}` | OWNER, PRINCIPAL | `SubjectForm` |
| DELETE | `/api/academics/subjects/{id}` | OWNER, PRINCIPAL |  |
| GET | `/api/academics/teachers` | OWNER, PRINCIPAL, TEACHER |  |

### Attendance

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/attendance/students` | OWNER, PRINCIPAL, TEACHER | ?sectionId, date |
| PUT | `/api/attendance/students` | OWNER, PRINCIPAL, TEACHER | `AttendanceSheetForm` |
| GET | `/api/attendance/students/report` | OWNER, PRINCIPAL, TEACHER | ?sectionId, month |
| GET | `/api/attendance/teachers` | OWNER, PRINCIPAL | ?date |
| PUT | `/api/attendance/teachers` | OWNER, PRINCIPAL | `TeacherAttendanceSheetForm` |
| GET | `/api/attendance/teachers/report` | OWNER, PRINCIPAL | ?month |

### Exams

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/exams` | OWNER, PRINCIPAL, TEACHER | ?yearId, classId |
| GET | `/api/exams/{id}` | OWNER, PRINCIPAL, TEACHER |  |
| POST | `/api/exams` | OWNER, PRINCIPAL | `ExamForm` |
| PUT | `/api/exams/{id}` | OWNER, PRINCIPAL | `ExamForm` |
| DELETE | `/api/exams/{id}` | OWNER, PRINCIPAL |  |
| GET | `/api/exams/{id}/marks-status` | OWNER, PRINCIPAL, TEACHER |  |
| GET | `/api/exams/{id}/marks` | OWNER, PRINCIPAL, TEACHER | ?subjectId |
| PUT | `/api/exams/{id}/marks` | OWNER, PRINCIPAL, TEACHER | `MarksEntryForm` |
| POST | `/api/exams/{id}/publish` | OWNER, PRINCIPAL |  |
| POST | `/api/exams/{id}/unpublish` | OWNER |  |
| GET | `/api/exams/{id}/results` | OWNER, PRINCIPAL, TEACHER |  |
| GET | `/api/exams/{id}/report-card/{studentId}` | OWNER, PRINCIPAL, TEACHER |  |

### Timetable

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/timetable` | OWNER, PRINCIPAL, TEACHER | ?sectionId |
| GET | `/api/timetable/teacher/{teacherId}` | OWNER, PRINCIPAL, TEACHER |  |
| GET | `/api/timetable/my` | TEACHER |  |
| GET | `/api/timetable/{id}` | OWNER, PRINCIPAL, TEACHER |  |
| POST | `/api/timetable` | OWNER, PRINCIPAL | `TimetableForm` |
| PUT | `/api/timetable/{id}` | OWNER, PRINCIPAL | `TimetableForm` |
| DELETE | `/api/timetable/{id}` | OWNER, PRINCIPAL |  |

### Fees

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/fees/structure` | OWNER, PRINCIPAL, ACCOUNTANT | ?yearId, classId |
| GET | `/api/fees/structure/{id}` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| POST | `/api/fees/structure` | OWNER, ACCOUNTANT | `FeeStructureForm` |
| PUT | `/api/fees/structure/{id}` | OWNER, ACCOUNTANT | `FeeStructureForm` |
| DELETE | `/api/fees/structure/{id}` | OWNER, ACCOUNTANT |  |
| GET | `/api/fees/payments` | OWNER, PRINCIPAL, ACCOUNTANT | ?q, from, to, page, size |
| POST | `/api/fees/payments` | OWNER, ACCOUNTANT | `FeePaymentForm` |
| POST | `/api/fees/payments/{id}/cancel` | OWNER | ?reason |
| GET | `/api/fees/payments/{id}/receipt` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| GET | `/api/fees/receipts/{id}/pdf` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| GET | `/api/fees/pending` | OWNER, PRINCIPAL, ACCOUNTANT | ?classId |
| POST | `/api/fees/pending/remind` | OWNER, ACCOUNTANT | ?classId |

### Salary

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/salary` | OWNER, ACCOUNTANT | ?month |
| GET | `/api/salary/structures` | OWNER, ACCOUNTANT |  |
| PUT | `/api/salary/structures` | OWNER, ACCOUNTANT | `SalaryStructureForm` |
| POST | `/api/salary/payments` | OWNER, ACCOUNTANT | `SalaryPaymentForm` |
| POST | `/api/salary/payments/{id}/cancel` | OWNER | ?reason |
| GET | `/api/salary/payments/{id}` | OWNER, ACCOUNTANT |  |
| GET | `/api/salary/payments/{id}/slip` | OWNER, ACCOUNTANT |  |

### Library

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/library/books` | OWNER, PRINCIPAL, LIBRARIAN | ?q, category, page, size, sort |
| GET | `/api/library/books/{id}` | OWNER, PRINCIPAL, LIBRARIAN |  |
| POST | `/api/library/books` | OWNER, LIBRARIAN | `BookForm` |
| PUT | `/api/library/books/{id}` | OWNER, LIBRARIAN | `BookForm` |
| DELETE | `/api/library/books/{id}` | OWNER, LIBRARIAN |  |
| GET | `/api/library/issues` | OWNER, PRINCIPAL, LIBRARIAN | ?q, status, overdue, page, size |
| GET | `/api/library/issues/{id}` | OWNER, PRINCIPAL, LIBRARIAN |  |
| POST | `/api/library/issues` | OWNER, LIBRARIAN | `BookIssueForm` |
| POST | `/api/library/issues/{id}/return` | OWNER, LIBRARIAN |  |
| POST | `/api/library/issues/{id}/lost` | OWNER, LIBRARIAN |  |
| POST | `/api/library/issues/{id}/fine-paid` | OWNER, LIBRARIAN |  |

### Transport

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/transport/vehicles` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| GET | `/api/transport/vehicles/{id}` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| POST | `/api/transport/vehicles` | OWNER, PRINCIPAL | `VehicleForm` |
| PUT | `/api/transport/vehicles/{id}` | OWNER, PRINCIPAL | `VehicleForm` |
| DELETE | `/api/transport/vehicles/{id}` | OWNER, PRINCIPAL |  |
| GET | `/api/transport/routes` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| GET | `/api/transport/routes/{id}` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| POST | `/api/transport/routes` | OWNER, PRINCIPAL | `RouteForm` |
| PUT | `/api/transport/routes/{id}` | OWNER, PRINCIPAL | `RouteForm` |
| DELETE | `/api/transport/routes/{id}` | OWNER, PRINCIPAL |  |
| GET | `/api/transport/students` | OWNER, PRINCIPAL, ACCOUNTANT | ?routeId |
| GET | `/api/transport/students/{id}` | OWNER, PRINCIPAL, ACCOUNTANT |  |
| POST | `/api/transport/students` | OWNER, PRINCIPAL | `StudentTransportForm` |
| PUT | `/api/transport/students/{id}` | OWNER, PRINCIPAL | `StudentTransportForm` |
| POST | `/api/transport/students/{id}/deactivate` | OWNER, PRINCIPAL |  |

### Notices

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/notices` | Signed in | ?q, page, size |
| GET | `/api/notices/{id}` | Signed in |  |
| POST | `/api/notices` | OWNER, PRINCIPAL | `NoticeForm` |
| PUT | `/api/notices/{id}` | OWNER, PRINCIPAL | `NoticeForm` |
| DELETE | `/api/notices/{id}` | OWNER, PRINCIPAL |  |

### Own notifications and password

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/profile/notifications` | Signed in | ?page, size |
| POST | `/api/profile/notifications/{id}/read` | Signed in |  |
| POST | `/api/profile/notifications/read-all` | Signed in |  |
| PUT | `/api/profile/password` | Signed in | `PasswordChangeForm` |

### Student and parent portal

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/portal/children` | STUDENT, PARENT |  |
| GET | `/api/portal/children/{studentId}/attendance` | STUDENT, PARENT | ?month |
| GET | `/api/portal/children/{studentId}/results` | STUDENT, PARENT |  |
| GET | `/api/portal/children/{studentId}/results/{examId}/report-card` | STUDENT, PARENT |  |
| GET | `/api/portal/children/{studentId}/fees` | STUDENT, PARENT |  |
| GET | `/api/portal/children/{studentId}/payments` | STUDENT, PARENT |  |
| GET | `/api/portal/children/payments/{paymentId}/receipt` | STUDENT, PARENT |  |
| GET | `/api/portal/children/{studentId}/timetable` | STUDENT, PARENT |  |
| GET | `/api/portal/children/{studentId}/library` | STUDENT, PARENT |  |

### Dashboard, settings, audit

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/dashboard` | OWNER, PRINCIPAL, TEACHER, ACCOUNTANT, LIBRARIAN |  |
| GET | `/api/settings/school` | OWNER |  |
| PUT | `/api/settings/school` | OWNER | `SchoolForm` |
| GET | `/api/settings/years` | OWNER, PRINCIPAL, TEACHER, ACCOUNTANT |  |
| POST | `/api/settings/years` | OWNER | `AcademicYearForm` |
| PUT | `/api/settings/years/{id}` | OWNER | `AcademicYearForm` |
| POST | `/api/settings/years/{id}/current` | OWNER |  |
| GET | `/api/audit` | OWNER | ?q, page, size |

### Images

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/branding` | Anybody |  |
| GET | `/api/media/slots` | OWNER |  |
| GET | `/api/media` | OWNER | ?slot |
| POST | `/api/media` | OWNER | ?slot |
| PATCH | `/api/media/{id}` | OWNER | `MediaUpdateRequest` |
| DELETE | `/api/media/{id}` | OWNER |  |
| PUT | `/api/branding/rotation` | OWNER | `RotationRequest` |
| POST | `/api/students/{id}/photo` | OWNER, PRINCIPAL |  |
| DELETE | `/api/students/{id}/photo` | OWNER, PRINCIPAL |  |

### Email

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/email/stats` | OWNER |  |
| GET | `/api/email/notifications` | OWNER | ?status |
| GET | `/api/email/notifications/{id}` | OWNER |  |
| POST | `/api/email/notifications/{id}/retry` | OWNER |  |
| POST | `/api/email/notifications/{id}/cancel` | OWNER |  |
| POST | `/api/email/retry-failed` | OWNER |  |
| POST | `/api/email/send` | OWNER | `SimpleEmailRequest` |
| POST | `/api/email/test` | OWNER | `TestEmailRequest` |
| GET | `/api/email/settings` | OWNER |  |
| PUT | `/api/email/settings` | OWNER | `SettingsRequest` |
| GET | `/api/email/templates` | OWNER |  |
| PUT | `/api/email/templates/{key}` | OWNER |  |
| DELETE | `/api/email/templates/{key}` | OWNER |  |
| POST | `/api/email/fee-reminders` | OWNER, ACCOUNTANT | ?classId |

### Subscription

| Method | Path | Who | Body and parameters |
|---|---|---|---|
| GET | `/api/subscription` | OWNER |  |
| POST | `/api/subscription/activate` | OWNER | `ActivateRequest` |
| POST | `/api/vendor/licenses` | Anybody |  |

### Sign-in code, profile, branding

A `403` with `"code":"PASSWORD_CHANGE_REQUIRED"` means that the account has a temporary password: call
`PUT /api/profile/password`, then sign in again (older tokens stop working).

| Method | Path | Who | Body |
|---|---|---|---|
| POST | `/api/auth/login/otp` | public | `{"email"}`; always `202` |
| POST | `/api/auth/login/otp/verify` | public | `{"email","code"}`; returns tokens |
| PUT | `/api/profile` | signed in | `{"email","phone","currentPassword"}` |
| POST, DELETE | `/api/profile/photo` | signed in | multipart `file` |
| GET, PUT | `/api/branding/theme` | OWNER | `ThemeForm` |
| GET | `/api/branding/preview` | OWNER | colours as parameters; returns `css`, saves nothing |
| POST | `/api/users/{id}/reset-password` | OWNER | returns `temporaryPassword` |
| DELETE | `/api/users/{id}` | OWNER | |

### Homework, leave, documents

| Method | Path | Who | Body |
|---|---|---|---|
| GET, POST | `/api/homework` | OWNER, PRINCIPAL, TEACHER | `HomeworkForm` |
| PUT, DELETE | `/api/homework/{id}` | office, or the teacher who gave it | `HomeworkForm` |
| GET | `/api/homework/{id}/file` | staff of the section and its families | |
| GET | `/api/portal/children/{studentId}/homework` | STUDENT, PARENT | |
| GET, POST | `/api/leave` | everybody, own requests | `LeaveForm` |
| POST | `/api/leave/{id}/cancel` | who asked | |
| GET | `/api/leave/requests?status=` | OWNER, PRINCIPAL, class teacher | |
| POST | `/api/leave/{id}/decide` | OWNER, PRINCIPAL, class teacher | `{"approve","note"}` |
| GET | `/api/documents` | office all, others own | |
| POST | `/api/documents` | OWNER, PRINCIPAL | multipart `file`, `title`, `studentId` or `employeeId` |
| GET | `/api/documents/{id}/file` | office and the person | |
| DELETE | `/api/documents/{id}` | OWNER, PRINCIPAL | |
