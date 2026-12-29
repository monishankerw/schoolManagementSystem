package com.school.email;

import com.school.entity.EmailAttachment;
import com.school.service.FeeReceiptPdfService;
import com.school.service.ReportCardPdfService;
import com.school.service.SalarySlipPdfService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Produces attachment bytes at send time. PDF services are looked up lazily, because those services' modules also
 * enqueue emails (a direct dependency would be circular).
 */
@Component
public class AttachmentRenderer {

    public static final String FEE_RECEIPT = "FEE_RECEIPT";
    public static final String REPORT_CARD = "REPORT_CARD";
    public static final String SALARY_SLIP = "SALARY_SLIP";

    private final ObjectProvider<FeeReceiptPdfService> feeReceipts;
    private final ObjectProvider<ReportCardPdfService> reportCards;
    private final ObjectProvider<SalarySlipPdfService> salarySlips;

    public AttachmentRenderer(ObjectProvider<FeeReceiptPdfService> feeReceipts,
                              ObjectProvider<ReportCardPdfService> reportCards,
                              ObjectProvider<SalarySlipPdfService> salarySlips) {
        this.feeReceipts = feeReceipts;
        this.reportCards = reportCards;
        this.salarySlips = salarySlips;
    }

    public byte[] render(EmailAttachment a) {
        if (a.getSourceType() == null) {
            return a.getContent();
        }
        String ref = a.getSourceRef();
        return switch (a.getSourceType()) {
            case FEE_RECEIPT -> feeReceipts.getObject().generate(Long.valueOf(ref));
            case SALARY_SLIP -> salarySlips.getObject().generate(Long.valueOf(ref));
            case REPORT_CARD -> {
                String[] parts = ref.split(":");
                yield reportCards.getObject().generate(Long.valueOf(parts[0]), Long.valueOf(parts[1]));
            }
            default -> throw new IllegalStateException("Unknown attachment source " + a.getSourceType());
        };
    }
}
