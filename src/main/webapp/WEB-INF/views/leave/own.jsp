<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Leave"/>
<c:set var="activeMenu" value="leave"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="row g-3">
    <c:if test="${mayAsk}"><div class="col-lg-4"><div class="card"><div class="card-header">Ask for leave</div><div class="card-body">
        <form:form modelAttribute="leaveForm" action="${pageContext.request.contextPath}/leave" method="post">
            <form:errors path="" cssClass="alert alert-danger" element="div"/>
            <div class="row g-3">
                <c:if test="${fn:length(children) > 1}"><div class="col-12"><form:label path="studentId" cssClass="form-label required">Child</form:label>
                    <form:select path="studentId" cssClass="form-select"><form:options items="${children}" itemValue="id" itemLabel="fullName"/></form:select></div></c:if>
                <div class="col-12"><form:label path="leaveType" cssClass="form-label required">Type</form:label>
                    <form:select path="leaveType" cssClass="form-select"><form:options items="${types}"/></form:select>
                    <form:errors path="leaveType" cssClass="text-danger small" element="div"/></div>
                <ui:field path="fromDate" label="First day" type="date" required="true"/>
                <ui:field path="toDate" label="Last day" type="date" required="true"/>
                <form:errors path="periodValid" cssClass="text-danger small" element="div"/>
                <ui:field path="reason" label="Reason" required="true" col="col-12" maxlength="500"/>
            </div>
            <button class="btn btn-primary mt-3" data-loading-text="Sending...">Send request</button>
        </form:form>
    </div></div></div></c:if>
    <div class="${mayAsk ? 'col-lg-8' : 'col-12'}"><div class="card"><div class="card-header">Requests</div><div class="table-responsive"><table class="table align-middle mb-0">
        <thead><tr><th>Name</th><th>Type</th><th>Days</th><th>Reason</th><th>Status</th><th></th></tr></thead><tbody>
        <c:forEach var="r" items="${requests}"><tr>
            <td><c:out value="${r.personName}"/></td><td><c:out value="${r.leaveType}"/></td>
            <td class="text-nowrap"><c:out value="${r.fromDate}"/><c:if test="${r.days > 1}"> &ndash; <c:out value="${r.toDate}"/></c:if></td>
            <td><c:out value="${r.reason}"/></td><td><ui:statusBadge value="${r.status}"/><c:if test="${not empty r.decisionNote}"><div class="small text-secondary"><c:out value="${r.decisionNote}"/></div></c:if></td>
            <td class="text-end"><c:if test="${r.status == 'PENDING'}"><form method="post" action="<c:url value='/leave/${r.id}/cancel'/>" data-confirm="Cancel this request?"><sec:csrfInput/><button class="btn btn-sm btn-light">Cancel</button></form></c:if></td></tr></c:forEach>
        <c:if test="${empty requests}"><tr><td colspan="6" class="ss-empty">${mayAsk ? 'No requests yet.' : 'This login is not linked to an employee record, so it has no leave of its own.'}</td></tr></c:if>
        </tbody></table></div></div></div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
