package com.school.service;

import com.lowagie.text.Anchor;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.school.entity.enums.RoleName;
import com.school.utility.PdfSupport;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The "How it works" guide: a flow diagram plus numbered steps for each role, with links to the pages. Generated on
 * request, so it carries the school's name and only the roles the reader has.
 */
@Service
public class GuidePdfService {

    /** One step: what to do, and the menu entry (with its path) where it is done. */
    record Step(String action, String menu, String path) {
    }

    record Flow(String title, String intro, List<Step> steps) {
    }

    private static final Font BOX = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, PdfSupport.BRAND);
    private static final Font BOX_SMALL = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Color.DARK_GRAY);
    private static final Font LINK = FontFactory.getFont(FontFactory.HELVETICA, 9, Font.UNDERLINE, PdfSupport.BRAND);

    private static final List<String[]> OVERVIEW = List.of(
            new String[]{"1. Set up", "School profile, academic year"},
            new String[]{"2. Structure", "Classes, sections, subjects"},
            new String[]{"3. Staff", "Employees, teachers, logins"},
            new String[]{"4. Admission", "Students and parents"},
            new String[]{"5. Daily work", "Timetable, attendance"},
            new String[]{"6. Fees", "Structure, collection, receipts"},
            new String[]{"7. Exams", "Marks entry, publish results"},
            new String[]{"8. Parents", "Report cards in the portal"});

    static final Map<RoleName, Flow> FLOWS = new EnumMap<>(RoleName.class);

    static {
        FLOWS.put(RoleName.SUPER_ADMIN, new Flow("Administrator", "Adds schools and pauses or resumes their access.", List.of(
                new Step("Add a school and give its first owner the login.", "Schools", "/admin/schools"),
                new Step("Open a school's page to edit it, add owners, reset their passwords or block access.", "Schools", "/admin/schools"),
                new Step("Choose which areas each role may use.", "Roles & permissions", "/admin/permissions"),
                new Step("See who did what in every school.", "Activity", "/admin/activity"))));
        FLOWS.put(RoleName.OWNER, new Flow("Owner", "Sets up the school, then manages users and settings.", List.of(
                new Step("Fill in the school profile and check the current academic year.", "Settings", "/settings"),
                new Step("Create classes and their sections.", "Classes & sections", "/academics/classes"),
                new Step("Add the subjects of each class.", "Subjects", "/academics/subjects"),
                new Step("Add staff. Open an employee to create their login.", "Employees", "/employees"),
                new Step("Register anybody by role, with a username and password.", "Register", "/users/register"),
                new Step("Create logins for people already on record: pick the person.", "Create login", "/users/people"),
                new Step("Admit students. Use Create portal logins on the student's page for the family.", "Students", "/students"),
                new Step("Choose the email provider and send a test email.", "Email", "/email/settings"),
                new Step("Choose the colours, logo, backgrounds and footer.", "Branding", "/settings/branding"),
                new Step("Check the plan, or activate a license key.", "Subscription", "/subscription"),
                new Step("Review who changed what.", "Audit logs", "/audit"))));
        FLOWS.put(RoleName.PRINCIPAL, new Flow("Principal", "Runs the academic side and follows the school's progress.", List.of(
                new Step("Check today's figures and charts.", "Dashboard", "/dashboard"),
                new Step("Admit students and keep their details up to date.", "Students", "/students"),
                new Step("Build the weekly timetable for each section.", "Timetable", "/timetable"),
                new Step("Mark staff attendance.", "Staff attendance", "/attendance/teachers"),
                new Step("Create an exam. When all marks are entered, publish the results.", "Exams & results", "/exams"),
                new Step("Post notices to parents, students or staff.", "Notice board", "/notices"),
                new Step("See which fees are still pending.", "Pending fees", "/fees/pending"))));
        FLOWS.put(RoleName.TEACHER, new Flow("Teacher", "Daily classroom work.", List.of(
                new Step("Check your periods for the week.", "Timetable", "/timetable/my"),
                new Step("Choose class, section and date, then mark attendance and save.", "Student attendance", "/attendance/students"),
                new Step("Open the exam, pick a subject and enter marks before results are published.", "Exams & results", "/exams"),
                new Step("Look up a student's details.", "Students", "/students"),
                new Step("Read notices for teachers.", "Notice board", "/notices"))));
        FLOWS.put(RoleName.ACCOUNTANT, new Flow("Accountant", "Fees and salaries.", List.of(
                new Step("Define the fees of each class for the year.", "Fee structure", "/fees/structure"),
                new Step("Search the student, choose the fee and collect the payment.", "Fee collection", "/fees"),
                new Step("Print or download the receipt that opens after payment.", "Fee collection", "/fees"),
                new Step("Check who still owes fees and email reminders.", "Pending fees", "/fees/pending"),
                new Step("Define each employee's salary structure.", "Salary", "/salary/structure"),
                new Step("Pay salaries for the month and download salary slips.", "Salary", "/salary"))));
        FLOWS.put(RoleName.LIBRARIAN, new Flow("Librarian", "Books, loans and fines.", List.of(
                new Step("Add books with their ISBN and number of copies.", "Library", "/library/books"),
                new Step("Issue a book to a student or employee.", "Library", "/library/issue"),
                new Step("Record returns. A late return adds the fine automatically.", "Library", "/library/issues"),
                new Step("Follow up overdue books.", "Library", "/library/issues?overdue=true"))));
        FLOWS.put(RoleName.EMPLOYEE, new Flow("Employee", "Your own record.", List.of(
                new Step("See your details, salary slips and borrowed books.", "My record", "/my/record"),
                new Step("Read notices for staff.", "Notice board", "/notices"),
                new Step("Ask for leave and see the answer.", "Leave", "/leave"),
                new Step("Download your documents.", "Documents", "/documents"))));
        FLOWS.put(RoleName.PARENT, new Flow("Parent", "Follow your children's progress in the portal.", List.of(
                new Step("See a summary for each child.", "Overview", "/portal"),
                new Step("Check attendance month by month.", "Attendance", "/portal/attendance"),
                new Step("See pending fees and download receipts.", "Fees", "/portal/fees"),
                new Step("See results and download the report card.", "Results", "/portal/results"),
                new Step("Read school notices.", "Notice board", "/notices"))));
        FLOWS.put(RoleName.STUDENT, new Flow("Student", "Your own school information in the portal.", List.of(
                new Step("See your summary.", "Overview", "/portal"),
                new Step("Check your class timetable.", "Timetable", "/portal/timetable"),
                new Step("Check your attendance.", "Attendance", "/portal/attendance"),
                new Step("See results and download your report card.", "Results", "/portal/results"),
                new Step("See borrowed books and due dates.", "Library", "/portal/library"))));
    }

    private static final Flow SIGN_IN = new Flow("Signing in", "The same for everyone.", List.of(
            new Step("Enter your username and password. The owner creates them for staff, parents and students.", "Sign in", "/login"),
            new Step("Signing in the first time? Change the temporary password you were given.", "My profile", "/profile"),
            new Step("Forgot your password? Ask for a reset link. This needs an email address on your account.",
                    "Forgot password", "/forgot-password")));

    /** Kinds of school the product suits: type, what they usually struggle with, how they use it. */
    private static final String[][] MARKET = {
            {"Play schools and pre-primary", "Small office, parents want daily updates",
                    "Admissions, attendance with absence alerts to parents, fee receipts, notices"},
            {"Primary and middle schools", "Fee registers and attendance kept on paper",
                    "Fee collection with pending-fee reminders, attendance reports, timetable, transport"},
            {"Secondary and senior secondary schools", "Marks, ranks and report cards take days to prepare",
                    "Marks entry by subject, automatic grades and ranks, PDF report cards, library, payroll"},
            {"Schools run by trusts and societies", "Need clear records of money and changes",
                    "Receipts, Excel reports, role-based access and a log of every change"},
            {"School groups with branches", "Each branch works on its own",
                    "One central system: each branch has its own code, data and logo; the administrator sees them all"},
            {"Colleges", "Many courses and years, large batches",
                    "Courses by year, faculty, attendance, semester exams, fees by course, library"},
            {"Coaching centres", "Morning and evening batches, fees in parts",
                    "Courses and batches, test marks and ranks, fee reminders, attendance alerts"},
    };

    /** People inside a school: who, when they use it, what for. */
    private static final String[][] PEOPLE = {
            {"Owner / administrator", "At setup, then weekly", "Sets up classes, staff and users; checks reports, settings and the audit log"},
            {"Principal", "Daily", "Watches attendance, fees and results on the dashboard; publishes results and notices"},
            {"Teacher", "Every school day", "Marks attendance in the morning; enters marks after exams"},
            {"Accountant", "Daily; payroll monthly", "Collects fees, prints receipts, sends reminders, pays salaries"},
            {"Librarian", "Daily", "Issues and takes back books; collects fines"},
            {"Parent", "Any time, on a phone", "Checks attendance, fees, results and notices for their children"},
            {"Student", "Any time, on a phone", "Checks timetable, attendance, results and borrowed books"},
    };

    private static final String[][] START = {
            {"1", "Install it on the school's server or in the cloud and create the owner."},
            {"2", "Enter the school profile, classes, sections, subjects and staff."},
            {"3", "Admit students, or start with one class as a trial."},
            {"4", "Give teachers and the accountant their logins and begin daily attendance and fee collection."},
            {"5", "Invite parents to the portal."},
            {"6", "After the free trial logins are used, activate a monthly or yearly license key."},
    };

    private final SchoolService schoolService;
    private final String productName;

    public GuidePdfService(SchoolService schoolService,
                           @org.springframework.beans.factory.annotation.Value("${app.product-name:School Management}") String productName) {
        this.productName = productName;
        this.schoolService = schoolService;
    }

    /** Public guide linked from the login page: how to sign in, nothing about internal pages. */
    public byte[] gettingStarted(String baseUrl) {
        return build("GETTING STARTED", false, List.of(SIGN_IN), baseUrl);
    }

    /** Public product overview: which schools and people use it, and how. */
    public byte[] about() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 36, 48);
        PdfWriter writer = PdfWriter.getInstance(doc, out);
        writer.setPageEvent(new PageNumbers());
        doc.addTitle("About " + productName);
        doc.open();
        Paragraph title = new Paragraph(productName, PdfSupport.TITLE);
        title.setAlignment(Element.ALIGN_CENTER);
        doc.add(title);
        Paragraph sub = new Paragraph("Who uses it and how", PdfSupport.SUBTITLE);
        sub.setAlignment(Element.ALIGN_CENTER);
        sub.setSpacingAfter(12);
        doc.add(sub);
        Paragraph what = new Paragraph(productName + " is management software for Indian schools, colleges and "
                + "coaching centres, all in one central system. It replaces paper registers and separate spreadsheets with one "
                + "system for the office, teachers, parents and students. It runs in a web browser on a computer or phone.",
                PdfSupport.NORMAL);
        what.setLeading(14);
        what.setSpacingAfter(12);
        doc.add(what);
        addTable(doc, "Who it is for", new float[]{4, 5, 7},
                new String[]{"Type", "Common problem", "How they use it"}, MARKET);
        addTable(doc, "Who uses it", new float[]{4, 4, 8},
                new String[]{"Person", "When", "How they use it"}, PEOPLE);
        Paragraph flow = heading("How the work flows");
        flow.setSpacingBefore(6);
        PdfPTable keep = new PdfPTable(1);   // heading and diagram stay on the same page
        keep.setWidthPercentage(100);
        keep.setKeepTogether(true);
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(0);
        cell.addElement(flow);
        cell.addElement(flowDiagram());
        keep.addCell(cell);
        doc.add(keep);
        addTable(doc, "How to get started", new float[]{1, 16}, new String[]{"#", "Step"}, START);
        Paragraph notes = new Paragraph("Good to know: grades follow a CBSE-style nine-point scale. Fees are recorded at the "
                + "school office; online payment is not included. Many schools, colleges and coaching centres can share one installation; each sees only its own data.", PdfSupport.NORMAL);
        notes.setLeading(14);
        doc.add(notes);
        doc.close();
        return out.toByteArray();
    }

    private static void addTable(Document doc, String title, float[] widths, String[] headers, String[][] rows) {
        PdfPTable t = new PdfPTable(widths);
        t.setWidthPercentage(100);
        t.setSpacingAfter(12);
        t.setKeepTogether(true);
        PdfPCell head = PdfSupport.borderless(new Phrase(title, PdfSupport.SUBTITLE));
        head.setColspan(widths.length);
        head.setPaddingLeft(0);
        head.setPaddingBottom(7);
        t.addCell(head);
        for (String h : headers) {
            PdfPCell c = new PdfPCell(new Phrase(h, PdfSupport.HEADER_CELL));
            c.setBackgroundColor(PdfSupport.BRAND);
            c.setPadding(5);
            t.addCell(c);
        }
        for (String[] row : rows) {
            for (int i = 0; i < row.length; i++) {
                PdfPCell c = new PdfPCell(new Phrase(row[i], i == 0 && row.length > 2 ? PdfSupport.BOLD : PdfSupport.NORMAL));
                c.setPadding(5);
                t.addCell(c);
            }
        }
        doc.add(t);
    }

    /** Guide for the given roles; an owner gets every role, to be able to explain it to others. */
    public byte[] forRoles(Collection<RoleName> roles, String baseUrl) {
        boolean all = roles.contains(RoleName.OWNER);
        List<Flow> flows = FLOWS.entrySet().stream()
                .filter(e -> all && e.getKey() != RoleName.SUPER_ADMIN || roles.contains(e.getKey())).map(Map.Entry::getValue).toList();
        boolean staff = roles.stream().anyMatch(r -> r != RoleName.PARENT && r != RoleName.STUDENT);
        return build("HOW IT WORKS", staff, flows, baseUrl);
    }

    private byte[] build(String title, boolean overview, List<Flow> flows, String baseUrl) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 36, 48);
        PdfWriter writer = PdfWriter.getInstance(doc, out);
        writer.setPageEvent(new PageNumbers());
        doc.addTitle(title);
        doc.open();
        PdfSupport.addLetterhead(doc, schoolService.getSchool(), title);
        if (overview) {
            doc.add(heading("The flow at a glance"));
            doc.add(flowDiagram());
        }
        for (Flow flow : flows) {
            doc.add(flowTable(flow, baseUrl));
        }
        doc.close();
        return out.toByteArray();
    }

    /** Two rows of four boxes with arrows between them. */
    private static PdfPTable flowDiagram() {
        PdfPTable t = new PdfPTable(new float[]{10, 2, 10, 2, 10, 2, 10});
        t.setWidthPercentage(100);
        t.setSpacingAfter(12);
        for (int i = 0; i < OVERVIEW.size(); i++) {
            PdfPCell box = new PdfPCell();
            box.addElement(centred(OVERVIEW.get(i)[0], BOX));
            box.addElement(centred(OVERVIEW.get(i)[1], BOX_SMALL));
            box.setBackgroundColor(PdfSupport.LIGHT);
            box.setBorderColor(PdfSupport.BRAND);
            box.setPadding(6);
            box.setPaddingBottom(9);
            t.addCell(box);
            if (i % 4 != 3) {
                PdfPCell arrow = PdfSupport.borderless(new Phrase(" "));
                arrow.setCellEvent((cell, r, canvases) -> drawArrow(r, canvases[PdfPTable.LINECANVAS]));
                t.addCell(arrow);
            } else if (i < OVERVIEW.size() - 1) {
                PdfPCell gap = PdfSupport.borderless(new Phrase(" "));
                gap.setColspan(7);
                gap.setFixedHeight(10);
                t.addCell(gap);
            }
        }
        return t;
    }

    private static void drawArrow(Rectangle r, PdfContentByte c) {
        float y = (r.getTop() + r.getBottom()) / 2;
        float tip = r.getRight() - 2;
        c.saveState();
        c.setColorStroke(PdfSupport.BRAND);
        c.setColorFill(PdfSupport.BRAND);
        c.moveTo(r.getLeft() + 2, y);
        c.lineTo(tip - 5, y);
        c.stroke();
        c.moveTo(tip, y);
        c.lineTo(tip - 6, y + 3.5f);
        c.lineTo(tip - 6, y - 3.5f);
        c.closePathFillStroke();
        c.restoreState();
    }

    private static PdfPTable flowTable(Flow flow, String baseUrl) {
        PdfPTable t = new PdfPTable(new float[]{1, 11, 5});
        t.setWidthPercentage(100);
        t.setSpacingBefore(6);
        t.setSpacingAfter(10);
        t.setKeepTogether(true);
        PdfPCell head = PdfSupport.borderless(new Phrase(flow.title(), PdfSupport.SUBTITLE));
        head.setColspan(3);
        t.addCell(head);
        PdfPCell intro = PdfSupport.borderless(new Phrase(flow.intro(), PdfSupport.NORMAL));
        intro.setColspan(3);
        intro.setPaddingBottom(6);
        t.addCell(intro);
        for (String h : new String[]{"#", "What to do", "Where (click to open)"}) {
            PdfPCell c = new PdfPCell(new Phrase(h, PdfSupport.HEADER_CELL));
            c.setBackgroundColor(PdfSupport.BRAND);
            c.setPadding(5);
            t.addCell(c);
        }
        int n = 1;
        for (Step s : flow.steps()) {
            t.addCell(PdfSupport.cell(String.valueOf(n++)));
            t.addCell(PdfSupport.cell(s.action()));
            Anchor link = new Anchor(s.menu(), LINK);
            link.setReference(baseUrl + s.path());
            PdfPCell where = new PdfPCell(link);
            where.setPadding(5);
            t.addCell(where);
        }
        return t;
    }

    private static Paragraph heading(String text) {
        Paragraph p = new Paragraph(text, PdfSupport.SUBTITLE);
        p.setSpacingAfter(8);
        return p;
    }

    private static Paragraph centred(String text, Font font) {
        Paragraph p = new Paragraph(text, font);
        p.setAlignment(Element.ALIGN_CENTER);
        p.setLeading(11);
        return p;
    }

    private static class PageNumbers extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER,
                    new Phrase("Page " + writer.getPageNumber(), PdfSupport.SMALL),
                    (document.left() + document.right()) / 2, 26, 0);
        }
    }
}
