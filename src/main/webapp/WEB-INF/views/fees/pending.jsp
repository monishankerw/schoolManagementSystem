<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Pending fees"/>
<c:set var="activeMenu" value="pending-fees"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="row g-3 mb-3">
    <div class="col-md-4"><div class="card"><div class="card-body ss-stat">
        <div class="ss-stat-icon bg-soft-danger"><i class="bi bi-hourglass-split"></i></div>
        <div><div class="ss-stat-label">Total pending</div><div class="ss-stat-value">&#8377;<fmt:formatNumber value="${totalPending}" maxFractionDigits="0"/></div></div>
    </div></div></div>
    <div class="col-md-4"><div class="card"><div class="card-body ss-stat">
        <div class="ss-stat-icon bg-soft-warning"><i class="bi bi-people"></i></div>
        <div><div class="ss-stat-label">Students with dues</div><div class="ss-stat-value"><c:out value="${fn:length(rows)}"/></div></div>
    </div></div></div>
</div>
<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/fees/pending'/>">
                <select name="classId" class="form-select" data-autosubmit>
                    <option value="">All ${terms.units.toLowerCase()}</option>
                    <c:forEach var="c" items="${classes}"><option value="${c.id}" ${c.id == classId ? 'selected' : ''}><c:out value="${c.name}"/></option></c:forEach>
                </select>
            </form>
            <div class="d-flex gap-2">
            <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
                <form method="post" action="<c:url value='/fees/pending/remind'/>" data-confirm="Email a fee reminder to the parents listed here?">
                    <sec:csrfInput/><c:if test="${not empty classId}"><input type="hidden" name="classId" value="${classId}"></c:if>
                    <button class="btn btn-outline-primary" type="submit"><i class="bi bi-envelope me-1"></i>Email reminders</button>
                </form>
            </sec:authorize>
            <a class="btn btn-outline-success" href="<c:url value='/fees/pending/export'/>${empty classId ? '' : '?classId='.concat(classId)}"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
            </div>
        </div>
        <div class="table-responsive">
            <table class="table table-hover">
                <thead><tr><th>Student</th><th>${terms.unit}</th><th>Parent phone</th><th class="text-end">Total due</th><th class="text-end">Paid</th><th class="text-end">Balance</th><th>Overdue</th><th></th></tr></thead>
                <tbody>
                <c:forEach var="r" items="${rows}">
                    <tr>
                        <td><a class="fw-semibold text-decoration-none" href="<c:url value='/students/${r.student.id}'/>"><c:out value="${r.student.fullName}"/></a>
                            <div class="small text-secondary"><c:out value="${r.student.admissionNo}"/></div></td>
                        <td><c:out value="${r.student.section.displayName}"/></td>
                        <td><c:out value="${r.student.parent.primaryPhone}"/></td>
                        <td class="text-end">&#8377;<fmt:formatNumber value="${r.totalDue}" minFractionDigits="2"/></td>
                        <td class="text-end">&#8377;<fmt:formatNumber value="${r.totalPaid}" minFractionDigits="2"/></td>
                        <td class="text-end fw-bold text-danger">&#8377;<fmt:formatNumber value="${r.balance}" minFractionDigits="2"/></td>
                        <td><c:if test="${r.overdueHeads > 0}"><span class="badge text-bg-danger"><c:out value="${r.overdueHeads}"/> overdue</span></c:if></td>
                        <td class="text-end">
                            <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
                                <a class="btn btn-sm btn-success" href="<c:url value='/fees/collect/${r.student.id}'/>"><i class="bi bi-cash"></i> Collect</a>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty rows}"><div class="ss-empty"><i class="bi bi-emoji-smile"></i>No pending fees.</div></c:if>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
