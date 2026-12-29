<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Student attendance"/>
<c:set var="activeMenu" value="attendance"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card mb-3">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/attendance/students'/>">
                <select id="sheetClass" class="form-select" aria-label="${terms.unit}">
                    <option value="">All ${terms.units.toLowerCase()}</option>
                    <c:forEach var="c" items="${classes}">
                        <option value="${c.id}" ${not empty section and c.id == section.schoolClass.id ? 'selected' : ''}><c:out value="${c.name}"/></option>
                    </c:forEach>
                </select>
                <select name="sectionId" class="form-select" data-filter-source="sheetClass" aria-label="${terms.section}" required>
                    <option value="">Select ${terms.section.toLowerCase()}</option>
                    <c:forEach var="s" items="${sections}">
                        <option value="${s.id}" data-parent="${s.schoolClass.id}" ${s.id == sectionId ? 'selected' : ''}><c:out value="${s.displayName}"/></option>
                    </c:forEach>
                </select>
                <input type="date" name="date" class="form-control" value="${date}" max="${today}" aria-label="Date">
                <button class="btn btn-primary" type="submit"><i class="bi bi-list-check me-1"></i>Load sheet</button>
            </form>
            <a class="btn btn-outline-secondary" href="<c:url value='/attendance/students/report'/>${not empty sectionId ? '?sectionId='.concat(sectionId) : ''}">
                <i class="bi bi-bar-chart me-1"></i>Monthly report</a>
        </div>
    </div>
</div>

<c:choose>
    <c:when test="${empty attendanceSheetForm}">
        <div class="card"><div class="card-body">
            <div class="ss-empty"><i class="bi bi-calendar-check"></i>Choose a ${terms.unit.toLowerCase()}, ${terms.section.toLowerCase()} and date to mark attendance.</div>
        </div></div>
    </c:when>
    <c:otherwise>
        <form method="post" action="<c:url value='/attendance/students'/>">
            <sec:csrfInput/>
            <input type="hidden" name="sectionId" value="${attendanceSheetForm.sectionId}">
            <input type="hidden" name="date" value="${attendanceSheetForm.date}">
            <div class="card">
                <div class="card-header d-flex flex-wrap justify-content-between align-items-center gap-2">
                    <div>
                        <i class="bi bi-people me-2"></i><c:out value="${section.displayName}"/> &middot; <c:out value="${attendanceSheetForm.date}"/>
                        <c:if test="${alreadyMarked}"><span class="badge text-bg-info ms-2">Already marked &ndash; saving updates it</span></c:if>
                    </div>
                    <div class="d-flex gap-2">
                        <button type="button" class="btn btn-sm btn-outline-success" data-mark-all="PRESENT">All present</button>
                        <button type="button" class="btn btn-sm btn-outline-danger" data-mark-all="ABSENT">All absent</button>
                    </div>
                </div>
                <div class="card-body">
                    <spring:hasBindErrors name="attendanceSheetForm">
                        <div class="alert alert-danger">
                            <c:forEach var="err" items="${errors.allErrors}"><div><c:out value="${err.defaultMessage}"/></div></c:forEach>
                        </div>
                    </spring:hasBindErrors>
                    <div class="table-responsive">
                        <table class="table align-middle ss-attendance-grid">
                            <thead>
                            <tr><th>Roll</th><th>Student</th><th>Status</th><th>Remarks</th></tr>
                            </thead>
                            <tbody>
                            <c:forEach var="row" items="${attendanceSheetForm.rows}" varStatus="i">
                                <tr>
                                    <td><c:out value="${row.rollNumber}"/></td>
                                    <td>
                                        <div class="fw-semibold"><c:out value="${row.studentName}"/></div>
                                        <div class="small text-secondary"><c:out value="${row.admissionNo}"/></div>
                                        <input type="hidden" name="rows[${i.index}].studentId" value="${row.studentId}">
                                    </td>
                                    <td class="text-nowrap">
                                        <div class="btn-group btn-group-sm" role="group" aria-label="Status">
                                            <c:forEach var="st" items="${statuses}">
                                                <c:choose>
                                                    <c:when test="${st.name() == 'PRESENT'}"><c:set var="btnCls" value="btn-outline-success"/></c:when>
                                                    <c:when test="${st.name() == 'ABSENT'}"><c:set var="btnCls" value="btn-outline-danger"/></c:when>
                                                    <c:when test="${st.name() == 'LEAVE'}"><c:set var="btnCls" value="btn-outline-info"/></c:when>
                                                    <c:otherwise><c:set var="btnCls" value="btn-outline-warning"/></c:otherwise>
                                                </c:choose>
                                                <input type="radio" class="btn-check" name="rows[${i.index}].status" id="st-${i.index}-${st}"
                                                       value="${st}" autocomplete="off" ${row.status == st ? 'checked' : ''}>
                                                <label class="btn ${btnCls}" for="st-${i.index}-${st}" title="${st}"><c:out value="${fn:replace(st.name(), '_', ' ')}"/></label>
                                            </c:forEach>
                                        </div>
                                    </td>
                                    <td>
                                        <input type="text" class="form-control form-control-sm" name="rows[${i.index}].remarks"
                                               value="<c:out value='${row.remarks}'/>" maxlength="255" aria-label="Remarks">
                                    </td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                        <c:if test="${empty attendanceSheetForm.rows}">
                            <div class="ss-empty"><i class="bi bi-people"></i>No active students in this ${terms.section.toLowerCase()}.</div>
                        </c:if>
                    </div>
                </div>
                <c:if test="${not empty attendanceSheetForm.rows}">
                    <div class="card-footer bg-transparent d-flex justify-content-end">
                        <button type="submit" class="btn btn-primary" data-loading-text="Saving..."><i class="bi bi-check2 me-1"></i>Save attendance</button>
                    </div>
                </c:if>
            </div>
        </form>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
