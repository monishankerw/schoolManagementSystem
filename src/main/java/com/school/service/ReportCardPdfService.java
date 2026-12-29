package com.school.service;

import com.school.entity.enums.InstitutionType;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.school.dto.AttendanceSummary;
import com.school.dto.ReportCard;
import com.school.entity.Exam;
import com.school.entity.Mark;
import com.school.entity.Result;
import com.school.entity.School;
import com.school.entity.Student;
import com.school.utility.PdfSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;

/** Generates the printable report card of a student for a published exam. */
@Service
public class ReportCardPdfService {

    private final ExamService examService;
    private final SchoolService schoolService;

    public ReportCardPdfService(ExamService examService, SchoolService schoolService) {
        this.examService = examService;
        this.schoolService = schoolService;
    }

    @Transactional(readOnly = true)
    public byte[] generate(Long examId, Long studentId) {
        ReportCard card = examService.reportCard(examId, studentId);
        return render(card, schoolService.getSchool());
    }

    byte[] render(ReportCard card, School school) {
        InstitutionType terms = school == null ? InstitutionType.SCHOOL : school.getType();
        Student s = card.getStudent();
        Exam exam = card.getExam();
        Result r = card.getResult();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 30, 30);
        PdfWriter.getInstance(doc, out);
        doc.open();
        PdfSupport.addLetterhead(doc, school, "REPORT CARD - " + exam.getName().toUpperCase());

        doc.add(PdfSupport.detailsTable(new String[][]{
                {"Student:", s.getFullName(), "Admission No:", s.getAdmissionNo()},
                {terms.getUnit() + ":", s.getSection().getDisplayName(), "Roll No:", s.getRollNumber() == null ? "-" : s.getRollNumber().toString()},
                {"Date of birth:", PdfSupport.date(s.getDateOfBirth()),
                        "Parent:", s.getParent() != null ? s.getParent().getDisplayName() : "-"},
                {"Academic year:", exam.getAcademicYear().getName(),
                        "Exam dates:", PdfSupport.date(exam.getStartDate()) + " to " + PdfSupport.date(exam.getEndDate())}
        }));

        PdfPTable table = PdfSupport.dataTable(new float[]{4, 2, 2, 2, 1.5f, 3}, "Subject", "Max marks", "Pass marks",
                "Obtained", "Grade", "Remarks");
        for (Mark m : card.getMarks()) {
            table.addCell(PdfSupport.cell(m.getSubject().getName()));
            table.addCell(PdfSupport.rightCell(num(m.getMaxMarks()), PdfSupport.NORMAL));
            table.addCell(PdfSupport.rightCell(num(m.getSubject().getPassMarks()), PdfSupport.NORMAL));
            table.addCell(PdfSupport.rightCell(m.isAbsent() ? "Absent" : num(m.getMarksObtained()), PdfSupport.NORMAL));
            table.addCell(PdfSupport.cell(m.getGrade()));
            table.addCell(PdfSupport.cell(m.getRemarks()));
        }
        table.addCell(PdfSupport.rightCell("Total", PdfSupport.BOLD));
        table.addCell(PdfSupport.rightCell(num(r.getTotalMax()), PdfSupport.BOLD));
        table.addCell(PdfSupport.cell(""));
        table.addCell(PdfSupport.rightCell(num(r.getTotalObtained()), PdfSupport.BOLD));
        table.addCell(PdfSupport.cell(r.getGrade()));
        table.addCell(PdfSupport.cell(""));
        doc.add(table);

        PdfPTable summary = new PdfPTable(4);
        summary.setWidthPercentage(100);
        summary.setSpacingBefore(12);
        addSummary(summary, "Percentage", num(r.getPercentage()) + " %");
        addSummary(summary, "Overall grade", r.getGrade());
        addSummary(summary, terms.getUnit() + " rank", r.getClassRank() == null ? "-" : r.getClassRank().toString());
        addSummary(summary, "Result", r.getStatus().name());
        doc.add(summary);

        AttendanceSummary att = card.getAttendance();
        if (att != null && att.isHasData()) {
            Paragraph p = new Paragraph("Attendance: " + att.getAttended() + " of " + att.getTotal()
                    + " working days (" + att.getPercent() + " %)", PdfSupport.NORMAL);
            p.setSpacingBefore(10);
            doc.add(p);
        }
        Paragraph scale = new Paragraph("Grading scale: A1 91-100, A2 81-90, B1 71-80, B2 61-70, C1 51-60, C2 41-50, "
                + "D 33-40, E below 33. AB = absent.", PdfSupport.SMALL);
        scale.setSpacingBefore(8);
        doc.add(scale);

        String classTeacher = s.getSection().getClassTeacher() != null
                ? terms.getClassTeacher() + " (" + s.getSection().getClassTeacher().getFullName() + ")" : terms.getClassTeacher();
        String principal = school != null && school.getPrincipalName() != null
                ? terms.getHead() + " (" + school.getPrincipalName() + ")" : terms.getHead();
        PdfSupport.addSignatureLine(doc, classTeacher, principal);
        PdfSupport.addSignatureLine(doc, "Parent / Guardian", "Date of issue");
        doc.add(new Paragraph("This is a computer generated report card.", PdfSupport.SMALL));
        doc.close();
        return out.toByteArray();
    }

    private static void addSummary(PdfPTable table, String label, String value) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(PdfSupport.LIGHT);
        cell.setPadding(8);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        Paragraph l = new Paragraph(label, PdfSupport.SMALL);
        l.setAlignment(Element.ALIGN_CENTER);
        Paragraph v = new Paragraph(value == null ? "-" : value, PdfSupport.SUBTITLE);
        v.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(l);
        cell.addElement(v);
        table.addCell(cell);
    }

    private static String num(BigDecimal value) {
        return value == null ? "-" : value.stripTrailingZeros().toPlainString();
    }
}
