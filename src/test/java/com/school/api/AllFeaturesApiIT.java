package com.school.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Every feature through the REST API with real tokens. Own database and no test transaction, as on a server. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:all_api;MODE=MySQL;DATABASE_TO_LOWER=TRUE;"
        + "CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1", "app.schools.fallback-id=0", "app.registration.requests-enabled=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AllFeaturesApiIT {

    private static final String TODAY = LocalDate.now().toString();
    private static final Set<String> PUBLIC = Set.of("POST /api/auth/login", "POST /api/auth/register", "POST /api/auth/refresh",
            "POST /api/auth/setup", "POST /api/auth/setup/admin", "POST /api/auth/setup/verify",
            "POST /api/auth/setup/admin/verify", "POST /api/auth/login/otp", "POST /api/auth/login/otp/verify", "POST /api/auth/forgot-password", "POST /api/auth/reset-password", "GET /api/branding",
            "POST /api/vendor/licenses", "POST /api/registration-requests");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;
    private final Map<String, String> tokens = new HashMap<>();

    // ---------- helpers ----------

    private MockHttpServletResponse send(String user, String method, String path, Object body) throws Exception {
        var r = request(HttpMethod.valueOf(method), path);
        if (user != null) {
            r.header("Authorization", "Bearer " + token(user));
        }
        if (body != null) {
            r.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return mvc.perform(r).andReturn().getResponse();
    }

    private String token(String user) throws Exception {
        if (!tokens.containsKey(user)) {
            String password = user.equals("admin") ? "Admin@12345" : user.equals("superadmin") ? "Owner@12345" : "Demo@12345";
            tokens.put(user, signIn(user.equals("superadmin") ? "PLATFORM" : "SSPS", user, password));
        }
        return tokens.get(user);
    }

    private String signIn(String school, String user, String password) throws Exception {
        MockHttpServletResponse r = mvc.perform(request(HttpMethod.POST, "/api/auth/login").header("X-School-Code", school)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("username", user, "password", password))))
                .andReturn().getResponse();
        assertThat(r.getStatus()).as(user + ": " + r.getContentAsString()).isEqualTo(200);
        return json.readTree(r.getContentAsString()).get("accessToken").asText();
    }

    /** Somebody else chose the password: nothing works until the user has chosen another one. */
    private String firstSignIn(String school, String user, String password) throws Exception {
        String who = "first " + user;
        tokens.put(who, signIn(school, user, password));
        assertThat(ok(403, who, "GET", "/api/notices", null).get("code").asText()).isEqualTo("PASSWORD_CHANGE_REQUIRED");
        ok(204, who, "PUT", "/api/profile/password", map("currentPassword", password, "newPassword", "Own1" + password,
                "confirmPassword", "Own1" + password));
        return signIn(school, user, "Own1" + password);
    }

    private JsonNode ok(int status, String user, String method, String path, Object body) throws Exception {
        MockHttpServletResponse r = send(user, method, path, body);
        assertThat(r.getStatus()).as(method + " " + path + " as " + user + ": " + r.getContentAsString()).isEqualTo(status);
        return r.getContentAsString().isEmpty() || "application/pdf".equals(r.getContentType()) ? null : json.readTree(r.getContentAsString());
    }

    private JsonNode get(String user, String path) throws Exception {
        return ok(200, user, "GET", path, null);
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private long id(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }

    // ---------- access ----------

    @Test
    void nothingButTheListedCallsIsOpenWithoutSigningIn() throws Exception {
        int checked = 0;
        for (var m : mappings.getHandlerMethods().keySet()) {
            for (String pattern : m.getPatternValues()) {
                if (!pattern.startsWith("/api/")) {
                    continue;
                }
                for (RequestMethod method : m.getMethodsCondition().getMethods()) {
                    if (!PUBLIC.contains(method + " " + pattern)) {
                        assertThat(send(null, method.name(), pattern.replaceAll("\\{[^}]+}", "1"), null).getStatus())
                                .as(method + " " + pattern).isEqualTo(401);
                        checked++;
                    }
                }
            }
        }
        assertThat(checked).isGreaterThan(130);
    }

    /** The same people may read the same things as on the pages. */
    @Test
    void eachRoleReadsOnlyItsOwnAreas() throws Exception {
        long section = id("select min(id) from sections");
        Map<String, Set<String>> readers = new LinkedHashMap<>();
        Set<String> academic = Set.of("admin", "principal", "teacher");
        Set<String> office = Set.of("admin", "principal", "accountant");
        readers.put("/api/students", Set.of("admin", "principal", "teacher", "accountant"));
        readers.put("/api/teachers", Set.of("admin", "principal", "teacher", "accountant"));
        readers.put("/api/employees", office);
        readers.put("/api/users", Set.of("admin"));
        readers.put("/api/users/without-login?type=STUDENT", Set.of("admin"));
        readers.put("/api/registration-requests", Set.of("admin"));
        readers.put("/api/attendance/students?sectionId=" + section, academic);
        readers.put("/api/attendance/students/report?sectionId=" + section, academic);
        readers.put("/api/attendance/teachers", Set.of("admin", "principal"));
        readers.put("/api/attendance/teachers/report", Set.of("admin", "principal"));
        readers.put("/api/exams", academic);
        readers.put("/api/timetable?sectionId=" + section, academic);
        readers.put("/api/timetable/my", Set.of("teacher"));
        readers.put("/api/fees/structure", office);
        readers.put("/api/fees/payments", office);
        readers.put("/api/fees/pending", office);
        readers.put("/api/salary", Set.of("admin", "accountant"));
        readers.put("/api/salary/structures", Set.of("admin", "accountant"));
        readers.put("/api/library/books", Set.of("admin", "principal", "librarian"));
        readers.put("/api/library/issues", Set.of("admin", "principal", "librarian"));
        readers.put("/api/transport/vehicles", office);
        readers.put("/api/transport/routes", office);
        readers.put("/api/transport/students", office);
        readers.put("/api/dashboard", Set.of("admin", "principal", "teacher", "accountant", "librarian"));
        readers.put("/api/settings/school", Set.of("admin"));
        readers.put("/api/audit", Set.of("admin"));
        readers.put("/api/portal/children", Set.of("student", "parent"));
        readers.put("/api/admin/schools", Set.of("superadmin"));
        for (var e : readers.entrySet()) {
            for (String user : List.of("admin", "principal", "teacher", "accountant", "librarian", "student", "parent", "superadmin")) {
                assertThat(send(user, "GET", e.getKey(), null).getStatus()).as(user + " " + e.getKey())
                        .isEqualTo(e.getValue().contains(user) ? 200 : 403);
            }
        }
        for (String user : List.of("teacher", "student", "parent")) {
            get(user, "/api/notices");
            get(user, "/api/profile/notifications");
        }
    }

    @Test
    void writesAreRefusedToOtherRoles() throws Exception {
        List<String[]> calls = new ArrayList<>();
        calls.add(new String[]{"principal", "DELETE", "/api/students/1"});
        calls.add(new String[]{"accountant", "DELETE", "/api/employees/1"});
        calls.add(new String[]{"principal", "DELETE", "/api/library/books/1"});
        calls.add(new String[]{"accountant", "DELETE", "/api/transport/routes/1"});
        calls.add(new String[]{"accountant", "POST", "/api/fees/payments/1/cancel?reason=x"});
        calls.add(new String[]{"accountant", "POST", "/api/salary/payments/1/cancel"});
        calls.add(new String[]{"principal", "DELETE", "/api/fees/structure/1"});
        calls.add(new String[]{"principal", "POST", "/api/exams/1/unpublish"});
        calls.add(new String[]{"teacher", "POST", "/api/exams/1/publish"});
        calls.add(new String[]{"teacher", "DELETE", "/api/timetable/1"});
        calls.add(new String[]{"teacher", "DELETE", "/api/notices/1"});
        calls.add(new String[]{"principal", "POST", "/api/users/1/toggle"});
        calls.add(new String[]{"principal", "POST", "/api/settings/years/1/current"});
        calls.add(new String[]{"admin", "POST", "/api/admin/schools/1/pause"});
        for (String[] c : calls) {
            assertThat(send(c[0], c[1], c[2], null).getStatus()).as(String.join(" ", c)).isEqualTo(403);
        }
    }

    // ---------- features ----------

    @Test
    void registerEveryRoleAndSignIn() throws Exception {
        long section = id("select min(id) from sections");
        JsonNode logins = ok(201, "admin", "POST", "/api/users/register/student", map("firstName", "Api", "gender", "MALE",
                "dateOfBirth", "2015-05-05", "sectionId", section, "admissionDate", TODAY, "admissionNo", "API-1",
                "fatherName", "Father", "parentPhone", "9123400091", "parentLogin", false, "username", "api.student", "password", "Api12345"));
        assertThat(logins.get(0).get("schoolCode").asText()).isEqualTo("SSPS");
        assertThat(logins.get(0).get("temporaryPassword").isNull()).isTrue();
        ok(201, "admin", "POST", "/api/users/register/parent", map("childAdmissionNo", "API-1", "parentPhone", "9123400091",
                "fatherName", "Father", "username", "api.parent", "password", "Api12345"));
        Map<String, Object> staff = map("firstName", "Staff", "gender", "FEMALE", "phone", "9123400092", "designation", "Staff",
                "joiningDate", TODAY, "username", "api.teacher", "password", "Api12345");
        ok(201, "admin", "POST", "/api/users/register/teacher", staff);
        staff.putAll(map("employeeType", "NON_TEACHING", "loginRole", "LIBRARIAN", "username", "api.librarian"));
        ok(201, "admin", "POST", "/api/users/register/employee", staff);
        ok(201, "admin", "POST", "/api/users/register/principal", map("fullName", "Head", "username", "api.principal", "password", "Api12345"));
        String temporary = ok(201, "admin", "POST", "/api/users/register/owner", map("fullName", "Boss", "username", "api.admin"))
                .get("temporaryPassword").asText();
        firstSignIn("SSPS", "api.admin", temporary);
        for (String role : List.of("student", "parent", "teacher", "librarian", "principal")) {
            tokens.put("api." + role, firstSignIn("SSPS", "api." + role, "Api12345"));
            assertThat(get("api." + role, "/api/auth/me").get("roles").get(0).asText()).isEqualTo("ROLE_" + role.toUpperCase());
        }
        JsonNode users = get("admin", "/api/users?q=api.");
        assertThat(users.get("totalItems").asInt()).isEqualTo(6);
        assertThat(users.toString()).doesNotContainIgnoringCase("password").doesNotContain("$2a$");

        // A role that only the platform may hold, a weak password and a used name are refused with a clear answer.
        long userId = id("select id from users where username = 'api.principal'");
        assertThat(send("admin", "PUT", "/api/users/" + userId, map("username", "api.principal", "fullName", "X",
                "roles", List.of("ROLE_SUPER_ADMIN"))).getStatus()).isEqualTo(400);
        assertThat(ok(400, "admin", "POST", "/api/users/register/owner", map("fullName", "X", "username", "xyz", "password", "weak"))
                .get("errors").has("passwordAcceptable")).isTrue();
        ok(409, "admin", "POST", "/api/users/register/owner", map("fullName", "X", "username", "admin"));

        // The new parent sees the own child only.
        JsonNode children = get("api.parent", "/api/portal/children");
        assertThat(children).hasSize(1);
        long child = children.get(0).get("id").asLong();
        for (String page : List.of("attendance", "results", "fees", "payments", "timetable", "library")) {
            get("api.parent", "/api/portal/children/" + child + "/" + page);
            assertThat(send("api.parent", "GET", "/api/portal/children/1/" + page, null).getStatus()).as(page).isIn(403, 404);
        }
    }

    @Test
    void peopleRequestsAndProfile() throws Exception {
        long section = id("select min(id) from sections");
        Map<String, Object> s = map("firstName", "Crud", "gender", "FEMALE", "dateOfBirth", "2014-04-04", "sectionId", section,
                "admissionDate", TODAY, "admissionNo", "CRUD-1", "motherName", "Mother", "parentPhone", "9123400093");
        long id = ok(201, "principal", "POST", "/api/students", s).get("id").asLong();
        s.put("lastName", "Changed");
        assertThat(ok(200, "principal", "PUT", "/api/students/" + id, s).get("name").asText()).isEqualTo("Crud Changed");
        assertThat(get("teacher", "/api/students?q=CRUD-1").get("totalItems").asInt()).isEqualTo(1);
        get("accountant", "/api/students/" + id + "/fees");
        assertThat(ok(201, "admin", "POST", "/api/students/" + id + "/logins", null)).isNotEmpty();
        assertThat(ok(400, "principal", "POST", "/api/students", map("firstName", "")).get("errors").has("firstName")).isTrue();
        ok(404, "admin", "GET", "/api/students/999999", null);
        ok(400, "admin", "GET", "/api/students/abc", null);

        Map<String, Object> e = map("firstName", "Emp", "gender", "MALE", "phone", "9123400094", "designation", "Clerk",
                "joiningDate", TODAY, "employeeType", "NON_TEACHING");
        long emp = ok(201, "principal", "POST", "/api/employees", e).get("id").asLong();
        e.put("designation", "Head clerk");
        assertThat(ok(200, "principal", "PUT", "/api/employees/" + emp, e).get("designation").asText()).isEqualTo("Head clerk");
        ok(201, "admin", "POST", "/api/users/without-login/EMPLOYEE/" + emp + "?role=ACCOUNTANT", null);
        get("teacher", "/api/teachers/" + id("select min(id) from teachers"));

        long emp2 = ok(201, "principal", "POST", "/api/employees", map("firstName", "Gone", "gender", "MALE", "phone", "9123400095",
                "designation", "Clerk", "joiningDate", TODAY, "employeeType", "NON_TEACHING")).get("id").asLong();
        ok(204, "admin", "DELETE", "/api/employees/" + emp2, null);

        // Request a login without an account, then the owner decides.
        Map<String, Object> wish = map("personType", "EMPLOYEE", "firstName", "Wish", "phone", "9123400096", "gender", "MALE",
                "designation", "Librarian", "username", "wish.one", "password", "Wish12345", "confirmPassword", "Wish12345");
        MockHttpServletResponse none = mvc.perform(request(HttpMethod.POST, "/api/registration-requests").header("X-School-Code", "PLATFORM")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(wish))).andReturn().getResponse();
        assertThat(none.getStatus()).isEqualTo(400);
        MockHttpServletResponse sent = mvc.perform(request(HttpMethod.POST, "/api/registration-requests").header("X-School-Code", "SSPS")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(wish))).andReturn().getResponse();
        assertThat(sent.getStatus()).as(sent.getContentAsString()).isEqualTo(202);
        JsonNode pending = get("admin", "/api/registration-requests").get("items");
        assertThat(pending).hasSize(1);
        assertThat(pending.toString()).doesNotContainIgnoringCase("password");
        ok(200, "admin", "POST", "/api/registration-requests/" + pending.get(0).get("id").asLong() + "/approve?role=LIBRARIAN", null);
        tokens.put("wish", signIn("SSPS", "wish.one", "Wish12345"));

        ok(400, "wish", "PUT", "/api/profile/password", map("currentPassword", "wrong", "newPassword", "Wish67890", "confirmPassword", "Wish67890"));
        ok(204, "wish", "PUT", "/api/profile/password", map("currentPassword", "Wish12345", "newPassword", "Wish67890", "confirmPassword", "Wish67890"));
        assertThat(send("wish", "GET", "/api/auth/me", null).getStatus()).isIn(200, 401);   // same second: still valid
        tokens.put("wish", signIn("SSPS", "wish.one", "Wish67890"));
        ok(200, "wish", "POST", "/api/profile/notifications/read-all", null);
    }

    @Test
    void attendanceExamsAndTimetable() throws Exception {
        long section = id("select section_id from students where status = 'ACTIVE' group by section_id order by count(*) desc limit 1");
        long schoolClass = id("select class_id from sections where id = " + section);
        long year = id("select min(id) from academic_years where is_current = true");
        LocalDate day = LocalDate.now();
        ObjectNode sheet = (ObjectNode) get("admin", "/api/attendance/students?sectionId=" + section + "&date=" + day);
        assertThat(sheet.get("rows")).isNotEmpty();
        sheet.get("rows").forEach(r -> ((ObjectNode) r).put("status", "PRESENT"));
        assertThat(ok(200, "admin", "PUT", "/api/attendance/students", sheet).get("count").asInt()).isEqualTo(sheet.get("rows").size());
        assertThat(get("admin", "/api/attendance/students/report?sectionId=" + section).get(0).get("summary").get("present").asInt()).isPositive();
        ObjectNode staff = (ObjectNode) get("principal", "/api/attendance/teachers?date=" + day);
        staff.get("rows").forEach(r -> ((ObjectNode) r).put("status", "PRESENT"));
        ok(200, "principal", "PUT", "/api/attendance/teachers", staff);

        long subject = ok(201, "principal", "POST", "/api/academics/subjects", map("name", "Api Subject", "code", "APIS",
                "classId", schoolClass, "maxMarks", 100, "passMarks", 33)).get("id").asLong();
        Map<String, Object> exam = map("name", "Api Test", "examType", json.valueToTree(com.school.entity.enums.ExamType.values()[0]).asText(),
                "academicYearId", year, "classId", schoolClass, "startDate", TODAY, "endDate", TODAY);
        long examId = ok(201, "principal", "POST", "/api/exams", exam).get("id").asLong();
        exam.put("name", "Api Test 2");
        assertThat(ok(200, "principal", "PUT", "/api/exams/" + examId, exam).get("name").asText()).isEqualTo("Api Test 2");
        exam.put("endDate", LocalDate.now().minusDays(1).toString());
        ok(400, "principal", "PUT", "/api/exams/" + examId, exam);
        long student = 0;
        for (JsonNode s : get("admin", "/api/exams/" + examId + "/marks-status")) {
            ObjectNode marks = (ObjectNode) get("admin", "/api/exams/" + examId + "/marks?subjectId=" + s.get("subjectId").asLong());
            marks.get("rows").forEach(r -> ((ObjectNode) r).put("marksObtained", 20));
            student = marks.get("rows").get(0).get("studentId").asLong();
            ok(200, "admin", "PUT", "/api/exams/" + examId + "/marks", marks);
        }
        assertThat(ok(200, "principal", "POST", "/api/exams/" + examId + "/publish", null).get("count").asInt()).isPositive();
        assertThat(get("teacher", "/api/exams/" + examId + "/results").get(0).get("student").asText()).isNotBlank();
        assertThat(send("principal", "GET", "/api/exams/" + examId + "/report-card/" + student, null).getContentType()).isEqualTo("application/pdf");
        ok(200, "admin", "POST", "/api/exams/" + examId + "/unpublish", null);
        ok(200, "principal", "GET", "/api/exams/" + examId, null);

        Map<String, Object> slot = map("sectionId", section, "dayOfWeek", "SATURDAY", "periodNumber", 8, "startTime", "17:00",
                "endTime", "17:40", "subjectId", subject);
        MockHttpServletResponse made = send("principal", "POST", "/api/timetable", slot);
        if (made.getStatus() == 400) {   // a teacher is required for a slot
            slot.put("teacherId", id("select min(id) from teachers"));
            made = send("principal", "POST", "/api/timetable", slot);
        }
        assertThat(made.getStatus()).as(made.getContentAsString()).isEqualTo(201);
        long slotId = json.readTree(made.getContentAsString()).get("id").asLong();
        slot.put("roomNo", "R9");
        assertThat(ok(200, "principal", "PUT", "/api/timetable/" + slotId, slot).get("roomNo").asText()).isEqualTo("R9");
        assertThat(get("teacher", "/api/timetable?sectionId=" + section).toString()).contains("Api Subject");
        get("teacher", "/api/timetable/teacher/" + id("select min(id) from teachers"));
        slot.put("endTime", "16:00");
        ok(400, "principal", "PUT", "/api/timetable/" + slotId, slot);
        ok(204, "principal", "DELETE", "/api/timetable/" + slotId, null);
    }

    @Test
    void feesAndSalary() throws Exception {
        long year = id("select min(id) from academic_years where is_current = true");
        long student = id("select min(id) from students where status = 'ACTIVE'");
        long schoolClass = id("select s.class_id from students x join sections s on s.id = x.section_id where x.id = " + student);
        Map<String, Object> head = map("classId", schoolClass, "academicYearId", year, "feeType", "OTHER", "amount", 500, "dueDate", TODAY);
        List<String> types = new ArrayList<>();
        for (var t : com.school.entity.enums.FeeType.values()) {
            if (id("select count(*) from fee_structure where class_id = " + schoolClass + " and fee_type = '" + t + "'") == 0) {
                types.add(t.name());
            }
        }
        head.put("feeType", types.get(0));
        long headId = ok(201, "accountant", "POST", "/api/fees/structure", head).get("id").asLong();
        head.put("amount", 600);
        assertThat(ok(200, "accountant", "PUT", "/api/fees/structure/" + headId, head).get("amount").asInt()).isEqualTo(600);
        get("principal", "/api/fees/structure/" + headId);
        Map<String, Object> pay = map("studentId", student, "feeStructureId", headId, "amount", 200, "paymentDate", TODAY,
                "paymentMode", "CASH", "paymentReference", "api-pay-1");
        JsonNode receipt = ok(201, "accountant", "POST", "/api/fees/payments", pay);
        assertThat(ok(201, "accountant", "POST", "/api/fees/payments", pay).get("id")).isEqualTo(receipt.get("id"));   // not collected twice
        assertThat(id("select count(*) from fee_payments where fee_structure_id = " + headId)).isEqualTo(1);
        long payment = receipt.get("payment").get("id").asLong();
        get("principal", "/api/fees/payments/" + payment + "/receipt");
        assertThat(send("accountant", "GET", "/api/fees/receipts/" + receipt.get("id").asLong() + "/pdf", null).getContentType()).isEqualTo("application/pdf");
        ok(200, "accountant", "POST", "/api/fees/pending/remind?classId=" + schoolClass, null);
        ok(200, "admin", "POST", "/api/fees/payments/" + payment + "/cancel?reason=Wrong%20entry", null);
        ok(400, "admin", "POST", "/api/fees/payments/" + payment + "/cancel", null);

        long employee = ok(201, "admin", "POST", "/api/employees", map("firstName", "Paid", "gender", "MALE", "phone", "9123400097",
                "designation", "Clerk", "joiningDate", LocalDate.now().minusMonths(3).toString(), "employeeType", "NON_TEACHING")).get("id").asLong();
        Map<String, Object> structure = map("employeeId", employee, "basicPay", 20000, "effectiveFrom", LocalDate.now().minusMonths(3).toString());
        ok(200, "accountant", "PUT", "/api/salary/structures", structure);
        structure.put("basicPay", 25000);
        ok(200, "accountant", "PUT", "/api/salary/structures", structure);
        assertThat(id("select count(*) from salary_structure where employee_id = " + employee)).isEqualTo(1);
        String month = java.time.YearMonth.now().toString();
        long slip = ok(201, "accountant", "POST", "/api/salary/payments", map("employeeId", employee, "salaryMonth", month,
                "workingDays", 26, "paidDays", 26, "paymentDate", TODAY, "paymentMode", "CASH", "paymentReference", "api-sal-1")).get("id").asLong();
        assertThat(send("accountant", "GET", "/api/salary/payments/" + slip + "/slip", null).getContentType()).isEqualTo("application/pdf");
        assertThat(get("accountant", "/api/salary?month=" + month).toString()).contains("Paid");
        ok(200, "admin", "POST", "/api/salary/payments/" + slip + "/cancel?reason=Test", null);
    }

    @Test
    void libraryTransportNoticesAndSettings() throws Exception {
        Map<String, Object> book = map("isbn", "9780306406157", "title", "Api Book", "author", "A. Writer", "totalCopies", 2);
        long bookId = ok(201, "librarian", "POST", "/api/library/books", book).get("id").asLong();
        book.put("title", "Api Book 2");
        assertThat(ok(200, "librarian", "PUT", "/api/library/books/" + bookId, book).get("title").asText()).isEqualTo("Api Book 2");
        long student = id("select max(id) from students where status = 'ACTIVE'");
        long issue = ok(201, "librarian", "POST", "/api/library/issues", map("bookId", bookId, "borrowerType", "STUDENT", "studentId", student,
                "issueDate", TODAY, "dueDate", LocalDate.now().plusDays(7).toString())).get("id").asLong();
        assertThat(get("principal", "/api/library/issues/" + issue).get("borrower").asText()).isNotBlank();
        ok(200, "librarian", "POST", "/api/library/issues/" + issue + "/return", null);
        assertThat(get("librarian", "/api/library/books/" + bookId).get("availableCopies").asInt()).isEqualTo(2);

        Map<String, Object> vehicle = map("registrationNumber", "DL01AB9999", "vehicleType", "BUS", "capacity", 40,
                "driverName", "Driver", "driverPhone", "9123400098");
        long vehicleId = ok(201, "principal", "POST", "/api/transport/vehicles", vehicle).get("id").asLong();
        ok(200, "principal", "PUT", "/api/transport/vehicles/" + vehicleId, vehicle);
        Map<String, Object> route = map("routeCode", "API-R", "name", "Api Route", "startPoint", "A", "endPoint", "B",
                "monthlyFee", 900, "vehicleId", vehicleId);
        long routeId = ok(201, "principal", "POST", "/api/transport/routes", route).get("id").asLong();
        ok(200, "principal", "PUT", "/api/transport/routes/" + routeId, route);
        long rider = id("select min(id) from students where status = 'ACTIVE' and id not in (select student_id from student_transport)");
        Map<String, Object> ride = map("studentId", rider, "routeId", routeId, "pickupPoint", "Gate", "startDate", TODAY);
        long rideId = ok(201, "principal", "POST", "/api/transport/students", ride).get("id").asLong();
        ride.put("pickupPoint", "Market");
        assertThat(ok(200, "principal", "PUT", "/api/transport/students/" + rideId, ride).get("pickupPoint").asText()).isEqualTo("Market");
        assertThat(get("accountant", "/api/transport/students?routeId=" + routeId)).hasSize(1);
        assertThat(ok(200, "principal", "POST", "/api/transport/students/" + rideId + "/deactivate", null).get("active").asBoolean()).isFalse();

        Map<String, Object> notice = map("title", "Staff only", "content", "Text", "audience", "TEACHERS", "publishDate", TODAY);
        List<String> audiences = List.of(com.school.entity.enums.NoticeAudience.values()).stream().map(Enum::name).toList();
        notice.put("audience", audiences.stream().filter(a -> a.startsWith("TEACHER")).findFirst().orElse(audiences.get(1)));
        long noticeId = ok(201, "principal", "POST", "/api/notices", notice).get("id").asLong();
        get("teacher", "/api/notices/" + noticeId);
        ok(403, "student", "GET", "/api/notices/" + noticeId, null);
        assertThat(get("student", "/api/notices").toString()).doesNotContain("Staff only");
        JsonNode bell = get("teacher", "/api/profile/notifications").get("items");
        assertThat(bell).isNotEmpty();
        ok(200, "teacher", "POST", "/api/profile/notifications/" + bell.get(0).get("id").asLong() + "/read", null);
        ok(404, "student", "POST", "/api/profile/notifications/" + bell.get(0).get("id").asLong() + "/read", null);
        ok(204, "principal", "DELETE", "/api/notices/" + noticeId, null);

        assertThat(ok(200, "admin", "PUT", "/api/settings/school", map("name", "Renamed School")).get("name").asText()).isEqualTo("Renamed School");
        long yearId = ok(201, "admin", "POST", "/api/settings/years", map("name", "2040-41", "startDate", "2040-04-01", "endDate", "2041-03-31")).get("id").asLong();
        ok(200, "admin", "PUT", "/api/settings/years/" + yearId, map("name", "2040-41", "startDate", "2040-04-01", "endDate", "2041-03-31"));
        assertThat(get("admin", "/api/audit").get("totalItems").asInt()).isPositive();
    }

    @Test
    void ownerAddsAndPausesASchool() throws Exception {
        JsonNode login = ok(201, "superadmin", "POST", "/api/admin/schools", map("name", "Api School", "code", "API-S", "state", "Kerala",
                "adminName", "Api Admin", "adminUsername", "admin"));
        String password = login.get("temporaryPassword").asText();
        tokens.put("other", firstSignIn("API-S", "admin", password));
        assertThat(get("other", "/api/students").get("totalItems").asInt()).isZero();
        ok(404, "other", "GET", "/api/students/1", null);
        long id = id("select id from schools where code = 'API-S'");
        ok(204, "superadmin", "POST", "/api/admin/schools/" + id + "/pause", null);
        assertThat(send("other", "GET", "/api/students", null).getStatus()).isIn(401, 403);
        ok(204, "superadmin", "POST", "/api/admin/schools/" + id + "/resume", null);
        get("other", "/api/students");
        ok(403, "superadmin", "GET", "/api/students", null);
        ok(200, "superadmin", "GET", "/api/admin/schools/" + id + "/clean", null);
        ok(403, "other", "POST", "/api/admin/schools/" + id + "/clean", map("code", "API-S", "password", "x"));
        long audits = id("select count(*) from audit_logs where action = 'CLEAN'");
        ok(200, "superadmin", "POST", "/api/admin/schools/" + id + "/clean", map("code", "API-S", "password", "Owner@12345"));
        assertThat(id("select count(*) from audit_logs where action = 'CLEAN'")).isEqualTo(audits + 1);
        get("other", "/api/students");   // the owner's account stays
    }
}
