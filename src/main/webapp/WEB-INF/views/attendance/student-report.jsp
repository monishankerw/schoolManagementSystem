<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Monthly attendance report"/>
<c:set var="activeMenu" value="attendance"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar ss-no-print">
            <form method="get" action="<c:url value='/attendance/students/report'/>">
                <select id="reportClass" class="form-select" aria-label="${terms.unit}">
                    <option value="">All ${terms.units.toLowerCase()}</option>
                    <c:forEach var="c" items="${classes}">
                        <option value="${c.id}" ${not empty section and c.id == section.schoolClass.id ? 'selected' : ''}><c:out value="${c.name}"/></option>
                    </c:forEach>
                </select>
                <select name="sectionId" class="form-select" data-filter-source="reportClass" aria-label="${terms.section}" required>
                    <option value="">Select ${terms.section.toLowerCase()}</option>
                    <c:forEach var="s" items="${sections}">
                        <option value="${s.id}" data-parent="${s.schoolClass.id}" ${s.id == sectionId ? 'selected' : ''}><c:out value="${s.displayName}"/></option>
                    </c:forEach>
                </select>
                <input type="month" name="month" class="form-control" value="${month}" aria-label="Month">
                <button class="btn btn-primary" type="submit"><i class="bi bi-search me-1"></i>Show</button>
            </form>
            <div class="d-flex gap-2">
                <a class="btn btn-outline-secondary" href="<c:url value='/attendance/students'/>"><i class="bi bi-list-check me-1"></i>Mark attendance</a>
                <c:if test="${not empty section}">
                    <a class="btn btn-outline-success" href="<c:url value='/attendance/students/report/export'/>?sectionId=${sectionId}&amp;month=${month}"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
                    <button type="button" class="btn btn-light" data-print><i class="bi bi-printer"></i></button>
                </c:if>
            </div>
        </div>

        <c:choose>
            <c:when test="${empty section}">
                <div class="ss-empty"><i class="bi bi-bar-chart"></i>Choose a ${terms.section.toLowerCase()} and month.</div>
            </c:when>
            <c:otherwise>
                <h5 class="mb-3"><c:out value="${section.displayName}"/> &middot; <c:out value="${month}"/></h5>
                <div class="table-responsive">
                    <table class="table table-hover align-middle">
                        <thead>
                        <tr>
                            <th>Roll</th><th>Student</th>
                            <th class="text-end">Present</th><th class="text-end">Absent</th><th class="text-end">Late</th>
                            <th class="text-end">Half day</th><th class="text-end">Leave</th><th class="text-end">Days</th>
                            <th class="text-end">Attendance</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="r" items="${report}">
                            <tr>
                                <td><c:out value="${r.student.rollNumber}"/></td>
                                <td>
                                    <a href="<c:url value='/students/${r.student.id}'/>" class="fw-semibold text-decoration-none"><c:out value="${r.student.fullName}"/></a>
                                    <div class="small text-secondary"><c:out value="${r.student.admissionNo}"/></div>
                                </td>
                                <td class="text-end">${r.summary.present}</td>
                                <td class="text-end">${r.summary.absent}</td>
                                <td class="text-end">${r.summary.late}</td>
                                <td class="text-end">${r.summary.halfDay}</td>
                                <td class="text-end">${r.summary.leave}</td>
                                <td class="text-end">${r.summary.total}</td>
                                <td class="text-end">
                                    <c:choose>
                                        <c:when test="${r.summary.hasData}">
                                            <span class="badge rounded-pill text-bg-${r.summary.percent >= 75 ? 'success' : 'danger'}"><fmt:formatNumber value="${r.summary.percent}" maxFractionDigits="1"/>%</span>
                                        </c:when>
                                        <c:otherwise>-</c:otherwise>
                                    </c:choose>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                    <c:if test="${empty report}">
                        <div class="ss-empty"><i class="bi bi-people"></i>No active students in this ${terms.section.toLowerCase()}.</div>
                    </c:if>
                </div>
                <div class="small text-secondary">Present, late and half-day count as attended. Below 75% is highlighted.</div>
            </c:otherwise>
        </c:choose>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
