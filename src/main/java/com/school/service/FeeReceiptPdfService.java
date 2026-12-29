package com.school.service;

import com.lowagie.text.Document;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.school.entity.FeePayment;
import com.school.entity.FeeReceipt;
import com.school.entity.Student;
import com.school.entity.enums.PaymentStatus;
import com.school.utility.AmountInWords;
import com.school.utility.PdfSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

/** Generates the printable fee receipt PDF. */
@Service
public class FeeReceiptPdfService {

    private final FeeService feeService;
    private final SchoolService schoolService;

    public FeeReceiptPdfService(FeeService feeService, SchoolService schoolService) {
        this.feeService = feeService;
        this.schoolService = schoolService;
    }

    @Transactional(readOnly = true)
    public byte[] generate(Long receiptId) {
        FeeReceipt receipt = feeService.getReceipt(receiptId);
        FeePayment p = receipt.getPayment();
        Student s = p.getStudent();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A5.rotate(), 30, 30, 25, 25);
        PdfWriter.getInstance(doc, out);
        doc.open();
        PdfSupport.addLetterhead(doc, schoolService.getSchool(),
                p.getStatus() == PaymentStatus.CANCELLED ? "FEE RECEIPT (CANCELLED)" : "FEE RECEIPT");

        doc.add(PdfSupport.detailsTable(new String[][]{
                {"Receipt No:", receipt.getReceiptNo(), "Date:", PdfSupport.date(p.getPaymentDate())},
                {"Student:", s.getFullName(), "Admission No:", s.getAdmissionNo()},
                {schoolService.getSchool().getType().getUnit() + ":", s.getSection().getDisplayName(), "Roll No:", s.getRollNumber() == null ? "-" : s.getRollNumber().toString()},
                {"Parent:", s.getParent() != null ? s.getParent().getDisplayName() : "-",
                        "Academic Year:", p.getFeeStructure().getAcademicYear().getName()}
        }));

        PdfPTable table = PdfSupport.dataTable(new float[]{4, 2, 2, 2}, "Fee head", "Mode", "Reference", "Amount");
        table.addCell(PdfSupport.cell(p.getFeeStructure().getFeeType().name()
                + (p.getFeeStructure().getDescription() != null ? " - " + p.getFeeStructure().getDescription() : "")));
        table.addCell(PdfSupport.cell(p.getPaymentMode().name()));
        table.addCell(PdfSupport.cell(p.getTransactionRef() != null ? p.getTransactionRef() : "-"));
        table.addCell(PdfSupport.rightCell(PdfSupport.money(p.getAmount()), PdfSupport.NORMAL));
        table.addCell(PdfSupport.rightCell("Total", PdfSupport.BOLD));
        table.addCell(PdfSupport.cell(""));
        table.addCell(PdfSupport.cell(""));
        table.addCell(PdfSupport.rightCell(PdfSupport.money(p.getAmount()), PdfSupport.BOLD));
        doc.add(table);

        doc.add(new Paragraph("Amount in words: " + AmountInWords.convert(p.getAmount()), PdfSupport.NORMAL));
        doc.add(new Paragraph("Payment reference: " + p.getPaymentReference(), PdfSupport.SMALL));
        String collector = receipt.getIssuedBy() != null ? receipt.getIssuedBy().getFullName() : "-";
        doc.add(new Paragraph("Issued at " + receipt.getIssuedAt().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"))
                + " by " + collector, PdfSupport.SMALL));
        PdfSupport.addSignatureLine(doc, "Parent / Guardian", "Authorised Signatory");
        doc.add(new Paragraph("This is a computer generated receipt.", PdfSupport.SMALL));
        doc.close();
        return out.toByteArray();
    }
}
