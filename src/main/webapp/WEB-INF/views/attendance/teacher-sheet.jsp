<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Staff attendance"/>
<c:set var="activeMenu" value="teacher-attendance"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card mb-3">
    <div class="card-body ss-toolbar mb-0">
        <form method="get" action="<c:url value='/attendance/teachers'/>" class="d-flex gap-2 align-items-center">
            <label for="sheetDate" class="form-label mb-0 text-nowrap">Date</label>
            <input type="date" id="sheetDate" name="date" value="${sheetForm.date}" max="${today}" class="form-control" data-autosubmit>
            <button class="btn btn-outline-primary" type="submit"><i class="bi bi-arrow-repeat"></i></button>
        </form>
        <div class="d-flex gap-2">
            <a class="btn btn-outline-secondary" href="<c:url value='/attendance/teachers/report'/>"><i class="bi bi-bar-chart me-1"></i>Monthly report</a>
        </div>
    </div>
</div>

<c:url var="sheetAction" value="/attendance/teachers"/>
<form:form modelAttribute="sheetForm" action="${sheetAction}" method="post">
    <form:hidden path="date"/>
    <div class="card">
        <div class="card-header d-flex flex-wrap justify-content-between align-items-center gap-2">
            <span><i class="bi bi-person-check me-2"></i>Attendance for <strong><c:out value="${sheetForm.date}"/></strong>
                <c:if test="${alreadyMarked}"><span class="badge text-bg-info ms-2">Already marked &mdash; saving updates it</span></c:if></span>
            <div class="d-flex gap-2">
                <button type="button" class="btn btn-sm btn-outline-success" data-mark-all="PRESENT"><i class="bi bi-check-all me-1"></i>Mark all present</button>
            </div>
        </div>
        <div class="card-body pb-0">
            <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
        </div>
        <div class="table-responsive">
            <table class="table align-middle mb-0 ss-attendance-grid">
                <thead>
                <tr><th>${terms.teacher}</th><th>Status</th><th>Check-in</th><th>Check-out</th><th>Remarks</th></tr>
                </thead>
                <tbody>
                <c:forEach var="row" items="${sheetForm.rows}" varStatus="vs">
                    <c:set var="i" value="${vs.index}"/>
                    <tr>
                        <td>
                            <input type="hidden" name="rows[${i}].teacherId" value="${row.teacherId}">
                            <div class="fw-semibold"><c:out value="${row.teacherName}"/></div>
                            <div class="small text-secondary"><c:out value="${row.employeeCode}"/></div>
                        </td>
                        <td class="text-nowrap">
                            <div class="btn-group btn-group-sm" role="group" aria-label="Status">
                                <c:forEach var="st" items="${statuses}">
                                    <input type="radio" class="btn-check" name="rows[${i}].status" id="st-${i}-${st}" value="${st}"
                                           autocomplete="off" ${row.status == st ? 'checked' : ''}>
                                    <label class="btn btn-outline-secondary" for="st-${i}-${st}" title="${st}"><c:out value="${fn:replace(st, '_', ' ')}"/></label>
                                </c:forEach>
                            </div>
                        </td>
                        <td><form:input path="rows[${i}].checkIn" type="time" cssClass="form-control form-control-sm" cssErrorClass="form-control form-control-sm is-invalid"/></td>
                        <td><form:input path="rows[${i}].checkOut" type="time" cssClass="form-control form-control-sm" cssErrorClass="form-control form-control-sm is-invalid"/></td>
                        <td><form:input path="rows[${i}].remarks" cssClass="form-control form-control-sm" maxlength="255"/></td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty sheetForm.rows}">
                <div class="ss-empty"><i class="bi bi-people"></i>No active ${terms.teachers.toLowerCase()}.</div>
            </c:if>
        </div>
        <c:if test="${not empty sheetForm.rows}">
            <div class="card-footer bg-transparent d-flex justify-content-end">
                <button type="submit" class="btn btn-primary" data-loading-text="Saving..."><i class="bi bi-check2 me-1"></i>Save attendance</button>
            </div>
        </c:if>
    </div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
