<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Leave requests"/>
<c:set var="activeMenu" value="leave-requests"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card"><div class="card-body">
    <form method="get" action="<c:url value='/leave/requests'/>" class="d-flex gap-2 mb-3">
        <select name="status" class="form-select w-auto" aria-label="Status"><option value="">All</option>
            <c:forEach var="s" items="${statuses}"><option value="${s}" ${s == status ? 'selected' : ''}><c:out value="${s}"/></option></c:forEach></select>
        <button class="btn btn-outline-primary">Show</button></form>
    <div class="table-responsive"><table class="table align-middle">
        <thead><tr><th>Name</th><th>Type</th><th>Days</th><th>Reason</th><th>Status</th><th class="text-end">Decision</th></tr></thead><tbody>
        <c:forEach var="r" items="${requests.content}"><tr>
            <td class="fw-semibold"><c:out value="${r.personName}"/><div class="small text-secondary"><c:out value="${empty r.student ? r.employee.designation : r.student.section.displayName}"/></div></td>
            <td><c:out value="${r.leaveType}"/></td>
            <td class="text-nowrap"><c:out value="${r.fromDate}"/><c:if test="${r.days > 1}"> &ndash; <c:out value="${r.toDate}"/></c:if></td>
            <td><c:out value="${r.reason}"/></td>
            <td><ui:statusBadge value="${r.status}"/><c:if test="${not empty r.decidedBy}"><div class="small text-secondary"><c:out value="${r.decidedBy.fullName}"/></div></c:if></td>
            <td class="text-end"><c:if test="${r.status == 'PENDING'}">
                <form method="post" action="<c:url value='/leave/${r.id}/decide'/>" class="d-flex gap-1 justify-content-end"><sec:csrfInput/>
                    <input class="form-control form-control-sm" style="max-width:160px" name="note" maxlength="300" placeholder="Note" aria-label="Note">
                    <button class="btn btn-sm btn-success" name="approve" value="true">Approve</button>
                    <button class="btn btn-sm btn-outline-danger" name="approve" value="false">Reject</button></form></c:if></td></tr></c:forEach>
        <c:if test="${empty requests.content}"><tr><td colspan="6" class="ss-empty"><i class="bi bi-calendar-check"></i>No requests</td></tr></c:if>
        </tbody></table></div>
    <ui:pagination page="${requests}" baseUrl="/leave/requests" query="${pageQuery}"/>
</div></div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
