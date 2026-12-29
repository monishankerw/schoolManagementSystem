# SmartSchool ERP – School Management System

A complete, secure and responsive school ERP for small and medium-sized Indian schools, built with
**Java 17, Spring Boot 3.5, Spring MVC, Spring Security 6, Spring Data JPA/Hibernate, MySQL 8, Flyway, JSP/JSTL,
Bootstrap 5, Chart.js, OpenPDF and Apache POI**, packaged as an executable **WAR**.

## Features

| Module | What it does |
|--------|--------------|
| Login & roles | Password or email code, account locking, forced change of temporary passwords, JWT REST API, 9 roles, permissions per role, one sign-in address per school |
| Students | Admission with auto admission/roll numbers, sibling detection by parent mobile, section capacity checks, search / filter / sort / pagination, profile, Excel export, portal-login creation |
| Teachers & employees | Staff records, teacher profiles, class-teacher sections, timetable per teacher, login creation |
| Classes, sections, subjects | Class levels, sections with class teacher and capacity, subjects per class with max/pass marks |
| Attendance | Daily student attendance sheet per section (mark-all, absent alerts to parents), staff attendance with check-in/out, monthly reports + Excel |
| Fees | Fee structure per class/year, collection with **duplicate-payment protection** (idempotency key + unique constraints + row lock), receipts (HTML + PDF, amount in words), cancellation with audit, pending-fee report + Excel |
| Examinations | Exams, marks entry per subject, CBSE-style grading, publish results with ranks, PDF report cards, Excel results |
| Timetable | Weekly grid per section, clash detection for section and teacher slots |
| Library | Books catalogue, issue/return with loan limits, overdue fines, lost books |
| Transport | Vehicles (insurance/fitness expiry alerts), routes, student assignment with capacity checks |
| Salary | Salary structure (earnings/deductions), monthly payroll with attendance-based proration, one payment per employee per month, PDF payslips |
| Notices & notifications | Audience-targeted notice board, in-app notifications (bell) |
| Parent & student portals | Attendance, results & report cards, fees & receipts, timetable, library – with strict ownership checks |
| Help PDFs | *How it works (PDF)* in the menu: flow diagram and step-by-step guide for the signed-in user's roles (`/guide/how-it-works.pdf`); public sign-in guide on the login page (`/guide/getting-started.pdf`) and product overview, who uses it and how (`/guide/about.pdf`). Edit the steps in `GuidePdfService` |
| Homework | Per section and subject with an attachment; teachers only in sections they teach; shown in the portal, families are notified |
| Leave | Staff, students and parents ask; owner, principal or class teacher decides; approved student leave is filled in on the attendance sheet |
| Documents | PDF and picture files of students and staff, readable by the office and the person (or parents) only |
| Subscription | Free trial of 10 logins per school, then MONTHLY/YEARLY plans activated with vendor-signed (Ed25519) license keys — see [docs/SUBSCRIPTION.md](docs/SUBSCRIPTION.md) |
| Email notifications | Gmail / Brevo / Amazon SES SMTP; admission, absence, fee receipt (PDF), fee reminders, exam, report card (PDF), salary slip (PDF), announcements, forgot password, OTP; transactional outbox with retries, history dashboard, templates — see [docs/EMAIL.md](docs/EMAIL.md) |
| Branding & images | Six colours with live preview and footer text per school; Upload/replace every image (login & dashboard backgrounds, logo, favicon, student placeholder, student photos) via REST API or Settings page; backgrounds rotate automatically |
| Dashboard | KPI cards, monthly fee collection, attendance trend, class strength, gender ratio, notices |
| Administration | All schools, owners, activity and permissions (administrator); users & roles, school profile, academic years, audit log of every change and login |

UI: collapsible sidebar, dark mode, toasts, confirmation dialogs, printable receipts, mobile-friendly layout.

## Architecture

```
Browser (JSP + Bootstrap + JS)
   │
Spring Security (form login, roles, CSRF, CSP)
   │
Controllers (Spring MVC)  ── DTOs / Bean Validation / Mappers
   │
Services (business rules, @Transactional, audit)
   │
Repositories (Spring Data JPA, fetch joins, pessimistic locks)
   │
MySQL 8 (Flyway migrations: db/migration, demo data: db/demo)
```

```
src/main/java/com/school/
├── SchoolApplication.java
├── config/       AppProperties, WebMvcConfig, GlobalModelAttributes, DataInitializer
├── security/     SecurityConfig, SecurityUser, CustomUserDetailsService, LoginSuccessHandler, CurrentUserService
├── controller/   one controller per module
├── service/      business logic, PDF generators
├── repository/   Spring Data repositories
├── entity/       JPA entities (+ enums)
├── dto/          form objects and view models
├── mapper/       entity <-> form mapping
├── exception/    BusinessException, ResourceNotFoundException, GlobalExceptionHandler
└── utility/      paging, Excel, PDF, grading, amount in words, JSON
src/main/resources/
├── application.properties, application-demo.properties, application-dev.yml, application-prod.yml
├── db/migration/ V1 to V104, applied in order at startup
├── db/demo/      V100__demo_data.sql (sample school data)
└── static/       css, js, images
src/main/webapp/WEB-INF/
├── views/        JSP pages per module (+ common layout)
└── tags/         reusable JSP tag files (field, pagination, sortLink, statusBadge)
deploy/           nginx, systemd, install / backup / restore scripts
docs/DEPLOYMENT.md AWS EC2 guide
```

## Database

Normalised MySQL schema with primary keys, foreign keys, unique constraints, check constraints, indexes and an
optimistic-locking `version` column on every table. Tables: `users, roles, user_roles, students, parents, admissions,
teachers, employees, classes, sections, subjects, student_attendance, teacher_attendance, fee_structure,
fee_payments, fee_receipts, exams, marks, results, timetables, books, book_issues, vehicles, routes,
student_transport, salary_structure, salary_payments, notices, notifications, schools, academic_years, audit_logs, school_settings, permissions,
role_permissions, otp_codes, password_reset_tokens, homework, leave_requests, documents, document_contents`.

Flyway applies the scripts on startup; Hibernate runs with `ddl-auto=validate` so entity/schema drift fails fast.

## Run locally

### Prerequisites
* JDK 17 (newer JDKs also work for running), Maven 3.9+
* MySQL 8 (or Docker)

### Option A – Docker Compose (app + MySQL)
```bash
cp .env.example .env        # edit the passwords
docker compose up -d --build
open http://localhost:8080
```
Add `SPRING_PROFILES_ACTIVE=demo`, `APP_DEMO_USERS=true` and `APP_DEMO_PASSWORD=...` to `.env` to load sample data.

### Option B – Maven + local MySQL
```sql
CREATE DATABASE school_management CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'school_app'@'localhost' IDENTIFIED BY 'a-strong-password';
GRANT ALL PRIVILEGES ON school_management.* TO 'school_app'@'localhost';
```
```bash
export DB_USERNAME=school_app
export DB_PASSWORD='a-strong-password'
export APP_ADMIN_PASSWORD='Admin@12345'      # owner of the first school (username: admin)
# optional sample data + demo logins:
export SPRING_PROFILES_ACTIVE=demo APP_DEMO_PASSWORD='Demo@12345'

mvn clean package
java -jar target/school-management-system.war
```
Open http://localhost:8080 and sign in as `admin`. With the demo profile you can also sign in as
`principal`, `teacher`, `accountant`, `librarian`, `employee`, `student` and `parent` (password = `APP_DEMO_PASSWORD`).

### Option C – no MySQL (UI development)
Runs on in-memory H2 with demo data at http://localhost:8090 (admin / Admin@12345, demo users / Demo@12345):
```bash
mvn spring-boot:test-run -Dspring-boot.run.main-class=com.school.LocalDevApplication
```

## Authentication: web login, JWT API and registration

The application has two independent Spring Security filter chains:

| | Web application (JSP) | REST API `/api/**` |
|---|---|---|
| Authentication | Form login, HTTP session (cookie) | `Authorization: Bearer <JWT>` |
| State | Session, 30 min idle timeout | Stateless, no session or cookie |
| CSRF | Required on every form | Not needed (no cookies) |
| Errors | Redirect to login / error pages | JSON (`application/problem+json`) |

Tokens are signed with HMAC-SHA256 (`JWT_SECRET`) using Spring Security's OAuth2 resource-server support.
Access tokens last 30 minutes, refresh tokens 7 days (configurable). On every API request the user is reloaded,
so disabling an account or changing its roles takes effect immediately. A refresh token cannot be used as an access
token and vice versa.

### First run: creating the first owner
If `APP_ADMIN_PASSWORD` is not set, the database starts with **no accounts**. The login page then shows
the first-run link. Fill in your details on **/setup** and enter the 6-digit code sent to your email
(while email is not set up, the code is in the server log). Through the API: `POST /api/auth/setup` with `fullName`,
`username`, `email`, `password`, `confirmPassword`, then `POST /api/auth/setup/verify` with the returned `setupId` and the
`code`. The page works on the computer that runs the application; from elsewhere only for the address in
`APP_ADMIN_EMAIL`. Setup closes for good as soon as any account exists.

### Schools, colleges and coaching centres
All three work in the same installation. The administrator picks the **Type** when adding one; its owner can change it under
**Settings** (API: `type` = `SCHOOL`, `COLLEGE` or `COACHING` in `/api/admin/schools` and `/api/settings/school`).

| Type | Starts with | Words on the pages | Colour |
|---|---|---|---|
| School | Nursery to Class 12, section A | Class, Section, Teacher, Principal | violet-blue |
| College | B.A., B.Com, B.Sc and BCA by year, section A | Course, Section, Faculty, Principal | teal |
| Coaching centre | JEE, NEET, CUET and others, Morning and Evening | Course, Batch, Teacher, Director | orange |

Words and starting courses are in `InstitutionType`, colours under `[data-place]` in `app.css`. Migration `V102` adds the
column; existing places stay schools.

### Roles
| Role | Works with | First page |
|---|---|---|
| Administrator (`SUPER_ADMIN`) | All schools: adds, edits, pauses and blocks them, looks after owner accounts, activity, permissions | `/admin/schools` |
| Owner (`OWNER`) | Everything in one school, all its accounts, branding, settings | `/dashboard` |
| Principal, Teacher, Accountant, Librarian | Their areas of one school | `/dashboard` |
| Employee (`EMPLOYEE`) | Own record, salary slips, books, leave, documents | `/my/record` |
| Student, Parent | Own records, or those of their children | `/portal` |

**Roles & permissions** (administrator) switches areas such as Fees or Exams off for a role, in all schools. It only takes
access away; what a role can have at most is fixed in `Permission`. Owners always have everything in their own school.

### Many schools
One installation serves many schools in one database. Each has a unique **code** and its own sign-in address,
`/school/{code}/login`, and sees only its own data. Usernames, admission numbers and so on may repeat between schools.

* **Administrator login**: `/admin/login`. Without `APP_SUPER_ADMIN_PASSWORD` create the account at `/setup/admin` with the
  6-digit code sent to that email (while email is not set up the code is in the server log). The page works on the computer that
  runs the application; from elsewhere only for the address in `APP_SUPER_ADMIN_EMAIL`.
* **Open** lets the administrator work inside one school until **Back to all schools**. The school's audit log shows these
  visits and changes as `superadmin (administrator)`.
* **Pause** closes a school for a while, **Block** closes it with a reason. Its data stays.
* **API for programs**: send the code in the `X-School-Code` header for public calls such as `/api/auth/login`. Tokens are bound to
  their school.
* **How data is kept apart**: entities extend `SchoolEntity`, whose `@TenantId` makes Hibernate add the school to every
  query, lookup, update and delete. Native SQL and JDBC are not covered and must filter by `school_id` themselves.
  `SchoolIsolationIT` checks every table, entity and page.

### Signing in
* **No institute code**: `/login` asks for username and password only and finds the school by them. If the same login fits
  several schools, it asks for the school's name. `/school/{code}/login` always means that one school.
* A new school needs no code either: left empty, it is made from the name. New logins are shown with their sign-in address.
* **Password**: five wrong ones lock the account for 15 minutes (`APP_MAX_FAILED_LOGINS`, `APP_LOCK_MINUTES`).
* **Code by email** (`/login/otp`): 6 digits, valid 5 minutes, 5 attempts, a new one after 60 seconds, usable once. Offered when
  email is set up. The page answers the same for unknown addresses.
* A **temporary password**, or one chosen by somebody else, must be changed before anything else opens. New accounts with an
  email address also get a link to set their password (48 hours, usable once).
* At most three sessions per account. Disabling an account, changing its role or its password ends its sessions.

### Who creates accounts
**A new owner** uses **Create owner account** on the sign-in page (`/register/school`): details, then a 6-digit code sent by
email. This always creates a new, separate school and never gives access to an existing one. It needs working email; without
it, only a visitor on the same computer can go on, with the code from the log. `APP_REGISTRATION_OWNERS=false` closes it.

Only the owner (and the administrator for owners). **Users & roles > Register** saves a new student (with parent), parent or
employee and their login in one step. **Users & roles > Create login** lists people without a login. The list of users has
buttons to reset a password, send the set-password link, disable and delete a login. Logins that collected fees or paid
salaries cannot be deleted, only disabled, so the books keep their names.

There is no public Register page. With `APP_REGISTRATION_REQUESTS=true` anyone can ask for an account on
**/register/request** (linked from the sign-in page). Nothing works until the
owner approves it under **Users & roles > Requests**. Student and parent requests must match the school's records
(date of birth or registered mobile).

Parents and students cannot get an account without approval unless `APP_REGISTRATION_ENABLED=true` is set. Then **/register** and
the API below let them create their own login after verifying the admission number plus the registered mobile number
(parent) or date of birth (student).

### API endpoints

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| POST | `/api/auth/setup` | public, first run only | Create the first owner: sends a code to the email, confirmed with `/api/auth/setup/verify` |
| POST | `/api/auth/register` | public | Create a parent/student account → `201` user (off by default) |
| POST | `/api/auth/login` | public | Username + password → access + refresh token |
| POST | `/api/auth/session` | sign-in page | Username + password → browser session cookie + page to open (CSRF header required) |
| POST | `/api/auth/refresh` | public (refresh token) | New token pair |
| GET | `/api/auth/me` | Bearer | Current user |

```bash
# Register a parent account
curl -X POST http://localhost:8080/api/auth/register -H 'Content-Type: application/json' -H 'X-School-Code: YOUR-CODE' -d '{
  "accountType": "PARENT", "admissionNo": "ADM202600003", "parentPhone": "9876500003",
  "username": "harpreet", "password": "Family2026", "confirmPassword": "Family2026"}'

# Log in
curl -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' -H 'X-School-Code: YOUR-CODE' \
     -d '{"username":"harpreet","password":"Family2026"}'
# -> {"accessToken":"eyJ...","refreshToken":"eyJ...","tokenType":"Bearer","expiresIn":1800,"username":"harpreet","roles":["ROLE_PARENT"]}

# Call a protected endpoint
curl http://localhost:8080/api/auth/me -H "Authorization: Bearer $ACCESS_TOKEN"

# Refresh
curl -X POST http://localhost:8080/api/auth/refresh -H 'Content-Type: application/json' -H 'X-School-Code: YOUR-CODE' \
     -d "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
```

All calls: [docs/API.md](docs/API.md).

New API controllers go in `com.school.api` and are protected automatically; use `@PreAuthorize("hasRole('...')")`
for role rules. `@AuthenticationPrincipal SecurityUser` works the same as in the web controllers.

## Images, branding and rotating backgrounds

Every image the UI shows is replaceable without redeploying. Uploads are stored in the database (included in
backups, no shared disk needed) and served from `/media/{random-key}/{name}`.

| Slot | Used for | Images | Default |
|------|----------|--------|---------|
| `LOGIN_BACKGROUND` | Login and registration page | several, rotate | `/images/campus-photo.webp` |
| `DASHBOARD_BACKGROUND` | Dashboard and portal banner | several, rotate | `/images/campus-photo.webp` |
| `LOGO` | Sidebar, login, receipts | one | `/images/logo.svg` |
| `FAVICON` | Browser tab | one | `/images/favicon.svg` |
| `STUDENT_PLACEHOLDER` | Students without a photo | one | `/images/student-placeholder.svg` |
| `STUDENT_PHOTO` | Individual student photos (sign-in required to view) | one per student | – |

**Settings > Branding & images > Use 3D background** uploads the built-in 3D pictures of the type (`/images/school-3d-*.webp`,
`college-3d-*`, `coaching-3d-*`) to the two background slots through `POST /api/media`.

When a background slot has more than one active image the page cross-fades to the next one every
*N* seconds (default 8, `0` = off), preloading the next image first and pausing while the tab is hidden.
Uploading a new logo/favicon/placeholder replaces the current one; older uploads stay as hidden history and can be
re-activated. Hiding every upload of a slot falls back to the built-in default.

Uploads are checked by their actual content (PNG, JPEG, WebP only; SVG is refused because it can carry
scripts), size (backgrounds 5 MB, logo 500 KB, placeholder and photos 1 MB, favicon 512 KB) and dimensions
(backgrounds at least 800 px wide). Served images carry `nosniff` and a sandbox CSP.

**Web UI:** Settings → *Branding & images* (owners). Student photos: *Photo* button on the student profile.

**API** (Bearer token):

| Method | Path | Role | Purpose |
|--------|------|------|---------|
| GET | `/api/branding` | public | Images currently used by each page + rotation interval |
| GET | `/api/media/slots` | OWNER | Slots, defaults, single/multiple |
| GET | `/api/media?slot=` | OWNER | Uploaded branding images |
| POST | `/api/media` | OWNER | Upload (multipart `file`, `slot`, optional `altText`) |
| PATCH | `/api/media/{id}` | OWNER | `{"active": true, "sortOrder": 10, "altText": "..."}` |
| DELETE | `/api/media/{id}` | OWNER | Delete an image |
| PUT | `/api/branding/rotation` | OWNER | `{"seconds": 8}` (0 = off, 3–3600) |
| POST | `/api/students/{id}/photo` | OWNER, PRINCIPAL | Upload/replace a student photo (multipart `file`) |
| DELETE | `/api/students/{id}/photo` | OWNER, PRINCIPAL | Remove a student photo |

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' \
        -d '{"username":"admin","password":"..."}' | jq -r .accessToken)

# Add another login background (they rotate)
curl -X POST http://localhost:8080/api/media -H "Authorization: Bearer $TOKEN" \
     -F slot=LOGIN_BACKGROUND -F file=@sports-day.jpg -F altText="Sports day"

# Replace the logo
curl -X POST http://localhost:8080/api/media -H "Authorization: Bearer $TOKEN" -F slot=LOGO -F file=@logo.png

# Change backgrounds every 10 seconds
curl -X PUT http://localhost:8080/api/branding/rotation -H "Authorization: Bearer $TOKEN" \
     -H 'Content-Type: application/json' -d '{"seconds":10}'
```

## Configuration (environment variables)

| Variable | Default | Purpose |
|----------|---------|---------|
| `DB_URL` | see `application.properties` | JDBC URL; with TLS use `sslMode=VERIFY_IDENTITY` |
| `DB_USERNAME` / `DB_PASSWORD` | – | Database credentials. Never in the code: environment or git-ignored `.env` |
| `DB_POOL_SIZE` | 5 | Open database connections per app server (keep the total under the server's `max_connections`) |
| `APP_ADMIN_USERNAME` / `APP_ADMIN_PASSWORD` / `APP_ADMIN_EMAIL` | `admin` / – / – | Owner of the first school, created only if no users exist |
| `SPRING_PROFILES_ACTIVE` | – | `dev` (local MySQL, sample data), `prod` (refuses to start without its settings), `demo` (sample data) |
| `APP_DEMO_USERS` / `APP_DEMO_PASSWORD` | `false` / – | Demo logins for each role |
| `JWT_SECRET` | random per start (warning logged) | API token signing key, ≥ 32 bytes; **required in production** |
| `JWT_ACCESS_MINUTES` / `JWT_REFRESH_DAYS` | 30 / 7 | Token lifetimes |
| `APP_SUPER_ADMIN_USERNAME` / `_PASSWORD` / `_EMAIL` | `superadmin` / – / – | Administrator, created only if there is none (the older `APP_OWNER_*` names still work) |
| `APP_PRODUCT_NAME` | `SmartSchool ERP` | Name on administrator pages; schools show their own |
| `APP_MAX_FAILED_LOGINS` / `APP_LOCK_MINUTES` | 5 / 15 | Locking after wrong passwords |
| `APP_REGISTRATION_ENABLED` | `false` | Let parents and students register themselves without approval |
| `APP_REGISTRATION_OWNERS` | `true` | New owners register a new school themselves, confirmed by email |
| `APP_REGISTRATION_REQUESTS` | `false` | Let anyone ask for an account; the owner approves |
| `APP_BASE_URL` | `http://localhost:8080` | Public URL used in email links |
| `MAIL_PROVIDER` + provider credentials | `LOG` | Email delivery; see [docs/EMAIL.md](docs/EMAIL.md) |
| `SUBSCRIPTION_LICENSE_PUBLIC_KEY` | – | Vendor public key; needed to activate a subscription ([docs/SUBSCRIPTION.md](docs/SUBSCRIPTION.md)) |
| `SUBSCRIPTION_ENFORCE` | `true` | Block new logins after the 10-login trial |
| `COOKIE_SECURE` | `false` | Set `true` behind HTTPS |
| `JPA_DDL_AUTO` | `validate` | Schema validation mode |
| `LIBRARY_LOAN_DAYS`, `LIBRARY_FINE_PER_DAY`, `LIBRARY_MAX_BOOKS` | 14, 2.00, 3 | Library rules |
| `SERVER_PORT` | 8080 | HTTP port |

## Tests

```bash
mvn clean verify
```
* Unit tests (JUnit 5 + Mockito): services and utilities (`*Test`, Surefire)
* Integration tests (`*IT`, Failsafe): full Spring context on H2 with Flyway + demo data, MockMvc with Spring Security
  (role checks, CSRF, validation, duplicate payments, concurrent fee collection, PDF/Excel generation)

## Security notes

* Passwords: BCrypt(12); minimum 8 characters with letters and digits; no password is hard-coded.
* Authorization: URL rules in `SecurityConfig` + `@PreAuthorize` per endpoint + ownership checks in the portal.
* CSRF tokens on every form; logout is POST-only.
* XSS: all user data rendered with `<c:out>` / Spring form tags; strict CSP (no inline scripts); chart data is JSON
  with `<`, `>`, `&` escaped; Excel cells are protected against formula injection.
* SQL injection: only parameterised JPQL; sort fields are whitelisted.
* Fee integrity: idempotency key per form (unique), pessimistic lock on the student row, unique transaction
  reference per payment mode, DB check constraints, cancellations instead of deletes, full audit trail.
* Sessions: HttpOnly + SameSite cookies, session-fixation protection, 30 min timeout.
* JWT: HS256 with a ≥ 32-byte key, issuer/expiry/token-type validation, user re-checked on every request,
  failed API logins audited. Logout is client-side (discard tokens); refresh tokens are rotated but not stored, so a
  stolen refresh token stays valid until it expires unless the account is disabled.
* Static assets use content-hashed URLs, so long browser caching never serves stale JavaScript after an upgrade.

## Deployment

See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) for AWS EC2 (Docker, Nginx, Let's Encrypt, systemd, backups,
CloudWatch, GitHub Actions, RDS option and cost estimate).
