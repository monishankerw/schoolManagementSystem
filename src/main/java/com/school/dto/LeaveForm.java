package com.school.dto;

import com.school.entity.enums.LeaveType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** For staff: their own leave. Parents choose the child; students need no id. */
public class LeaveForm {

    private Long studentId;

    @NotNull(message = "Choose the type")
    private LeaveType leaveType;

    @NotNull(message = "First day is required")
    private LocalDate fromDate;

    @NotNull(message = "Last day is required")
    private LocalDate toDate;

    @NotBlank(message = "Give a reason")
    @Size(max = 500)
    private String reason;

    @AssertTrue(message = "The last day cannot be before the first, and a request covers at most 90 days")
    public boolean isPeriodValid() {
        return fromDate == null || toDate == null || !toDate.isBefore(fromDate) && toDate.isBefore(fromDate.plusDays(90));
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public LeaveType getLeaveType() {
        return leaveType;
    }

    public void setLeaveType(LeaveType leaveType) {
        this.leaveType = leaveType;
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public void setFromDate(LocalDate fromDate) {
        this.fromDate = fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public void setToDate(LocalDate toDate) {
        this.toDate = toDate;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
