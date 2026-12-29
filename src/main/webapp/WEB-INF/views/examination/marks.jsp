<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Marks entry"/>
<c:set var="activeMenu" value="exams"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card mb-3">
    <div class="card-body ss-toolbar">
        <div>
            <h5 class="mb-1"><c:out value="${exam.name}"/> &middot; <c:out value="${exam.schoolClass.name}"/></h5>
            <div class="text-secondary"><c:out value="${subject.name}"/> &middot; max <fmt:formatNumber value="${subject.maxMarks}" maxFractionDigits="2"/>, pass <fmt:formatNumber value="${subject.passMarks}" maxFractionDigits="2"/></div>
        </div>
        <form method="get" action="<c:url value='/exams/${exam.id}/marks'/>">
            <select name="subjectId" class="form-select" data-autosubmit aria-label="Subject">
                <c:forEach var="s" items="${subjects}">
                    <option value="${s.id}" ${s.id == subject.id ? 'selected' : ''}><c:out value="${s.name}"/></option>
                </c:forEach>
            </select>
            <a class="btn btn-light" href="<c:url value='/exams/${exam.id}'/>">Back to exam</a>
        </form>
    </div>
</div>

<c:if test="${exam.published}">
    <div class="alert alert-info"><i class="bi bi-lock me-1"></i>Results are published; marks are read-only.</div>
</c:if>

<form:form modelAttribute="marksEntryForm" action="${pageContext.request.contextPath}/exams/${exam.id}/marks" method="post">
    <form:hidden path="subjectId"/>
    <div class="card">
        <div class="card-body">
            <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
            <div class="table-responsive">
                <table class="table align-middle">
                    <thead><tr><th>${terms.section}</th><th>Roll</th><th>Student</th><th style="width:140px">Marks</th><th>Absent</th><th>Grade</th><th>Remarks</th></tr></thead>
                    <tbody>
                    <c:forEach var="row" items="${marksEntryForm.rows}" varStatus="i">
                        <tr>
                            <td><c:out value="${row.sectionName}"/></td>
                            <td><c:out value="${row.rollNumber}"/></td>
                            <td><div class="fw-semibold"><c:out value="${row.studentName}"/></div>
                                <div class="small text-secondary"><c:out value="${row.admissionNo}"/></div>
                                <form:hidden path="rows[${i.index}].studentId"/></td>
                            <td>
                                <form:input path="rows[${i.index}].marksObtained" type="number" step="0.01" min="0" max="${subject.maxMarks}"
                                            cssClass="form-control form-control-sm" cssErrorClass="form-control form-control-sm is-invalid"
                                            disabled="${exam.published}"/>
                                <form:errors path="rows[${i.index}].marksObtained" cssClass="invalid-feedback d-block" element="div"/>
                            </td>
                            <td><form:checkbox path="rows[${i.index}].absent" cssClass="form-check-input" disabled="${exam.published}"/></td>
                            <td><c:out value="${empty row.grade ? '-' : row.grade}"/></td>
                            <td><form:input path="rows[${i.index}].remarks" cssClass="form-control form-control-sm" maxlength="255" disabled="${exam.published}"/></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
                <c:if test="${empty marksEntryForm.rows}">
                    <div class="ss-empty"><i class="bi bi-people"></i>No active students in this ${terms.unit.toLowerCase()}.</div>
                </c:if>
            </div>
            <div class="small text-secondary">Leave marks blank for students not yet evaluated. Absent students get no marks and fail the exam.</div>
        </div>
        <c:if test="${not exam.published and not empty marksEntryForm.rows}">
            <div class="card-footer bg-transparent d-flex justify-content-end">
                <button type="submit" class="btn btn-primary" data-loading-text="Saving..."><i class="bi bi-check2 me-1"></i>Save marks</button>
            </div>
        </c:if>
    </div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
