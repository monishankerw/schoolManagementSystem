<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Staff attendance report"/>
<c:set var="activeMenu" value="teacher-attendance"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/attendance/teachers/report'/>" class="d-flex gap-2 align-items-center">
                <label for="reportMonth" class="form-label mb-0">Month</label>
                <input type="month" id="reportMonth" name="month" value="<c:out value='${month}'/>" class="form-control" data-autosubmit>
                <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
            </form>
            <div class="d-flex gap-2">
                <a class="btn btn-outline-success" href="<c:url value='/attendance/teachers/report/export?month=${month}'/>"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
                <a class="btn btn-outline-secondary" href="<c:url value='/attendance/teachers'/>"><i class="bi bi-calendar-check me-1"></i>Daily sheet</a>
                <button type="button" class="btn btn-light" data-print><i class="bi bi-printer"></i></button>
            </div>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th>Code</th><th>${terms.teacher}</th>
                    <th class="text-center">Present</th><th class="text-center">Absent</th><th class="text-center">Late</th>
                    <th class="text-center">Half day</th><th class="text-center">Leave</th><th class="text-center">Marked</th>
                    <th class="text-end">Attendance</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="r" items="${rows}">
                    <tr>
                        <td class="fw-semibold"><c:out value="${r.employeeCode}"/></td>
                        <td><a href="<c:url value='/teachers/${r.teacherId}'/>" class="text-decoration-none"><c:out value="${r.teacherName}"/></a></td>
                        <td class="text-center">${r.present}</td>
                        <td class="text-center">${r.absent}</td>
                        <td class="text-center">${r.late}</td>
                        <td class="text-center">${r.halfDay}</td>
                        <td class="text-center">${r.leave}</td>
                        <td class="text-center">${r.total}</td>
                        <td class="text-end">
                            <c:choose>
                                <c:when test="${empty r.attendancePercent}"><span class="text-secondary">-</span></c:when>
                                <c:otherwise>
                                    <span class="badge ${r.attendancePercent >= 90 ? 'bg-soft-success' : (r.attendancePercent >= 75 ? 'bg-soft-warning' : 'bg-soft-danger')}">${r.attendancePercent}%</span>
                                </c:otherwise>
                            </c:choose>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty rows}">
                <div class="ss-empty"><i class="bi bi-calendar-x"></i>No ${terms.teachers.toLowerCase()} found.</div>
            </c:if>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
