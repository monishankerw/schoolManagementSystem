<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Fees"/>
<c:set var="activeMenu" value="portal-fees"/>
<c:set var="switchBase" value="/portal/fees"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/portal/child-switcher.jspf" %>
<div class="card mb-3">
    <div class="card-header d-flex justify-content-between"><span>Fee dues &mdash; <c:out value="${currentYear.name}"/></span>
        <span class="fw-bold">Pending: &#8377;<fmt:formatNumber value="${totalBalance}" minFractionDigits="2"/></span></div>
    <div class="table-responsive">
        <table class="table mb-0">
            <thead><tr><th>Fee head</th><th>Due date</th><th class="text-end">Amount</th><th class="text-end">Paid</th><th class="text-end">Balance</th><th></th></tr></thead>
            <tbody>
            <c:forEach var="d" items="${dues}">
                <tr class="${d.overdue ? 'table-danger' : ''}">
                    <td><c:out value="${d.feeStructure.feeType}"/></td><td><c:out value="${d.feeStructure.dueDate}"/></td>
                    <td class="text-end">&#8377;<fmt:formatNumber value="${d.amount}" minFractionDigits="2"/></td>
                    <td class="text-end">&#8377;<fmt:formatNumber value="${d.paid}" minFractionDigits="2"/></td>
                    <td class="text-end fw-semibold">&#8377;<fmt:formatNumber value="${d.balance}" minFractionDigits="2"/></td>
                    <td><c:choose><c:when test="${d.fullyPaid}"><span class="badge text-bg-success">Paid</span></c:when>
                        <c:when test="${d.overdue}"><span class="badge text-bg-danger">Overdue</span></c:when>
                        <c:otherwise><span class="badge text-bg-warning">Due</span></c:otherwise></c:choose></td>
                </tr>
            </c:forEach>
            <c:if test="${empty dues}"><tr><td colspan="6" class="ss-empty">No fees defined.</td></tr></c:if>
            </tbody>
        </table>
    </div>
    <div class="card-footer small text-secondary">Please pay at the office. Online payment is not enabled.</div>
</div>
<div class="card">
    <div class="card-header">Payment history</div>
    <div class="table-responsive">
        <table class="table mb-0">
            <thead><tr><th>Date</th><th>Fee</th><th>Mode</th><th class="text-end">Amount</th><th>Status</th><th></th></tr></thead>
            <tbody>
            <c:forEach var="p" items="${payments}">
                <tr><td><c:out value="${p.paymentDate}"/></td><td><c:out value="${p.feeStructure.feeType}"/></td><td><c:out value="${p.paymentMode}"/></td>
                    <td class="text-end">&#8377;<fmt:formatNumber value="${p.amount}" minFractionDigits="2"/></td>
                    <td><ui:statusBadge value="${p.status}"/></td>
                    <td class="text-end"><a class="btn btn-sm btn-light" target="_blank" rel="noopener" href="<c:url value='/portal/fees/receipt/${p.id}'/>"><i class="bi bi-file-pdf"></i> Receipt</a></td></tr>
            </c:forEach>
            <c:if test="${empty payments}"><tr><td colspan="6" class="ss-empty">No payments yet.</td></tr></c:if>
            </tbody>
        </table>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
