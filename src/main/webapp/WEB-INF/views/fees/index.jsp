<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Fee collection"/>
<c:set var="activeMenu" value="fees"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
<div class="card mb-3">
    <div class="card-body">
        <form method="get" action="<c:url value='/fees'/>" class="row g-2 align-items-end">
            <div class="col-md-8">
                <label class="form-label" for="student"><i class="bi bi-search me-1"></i>Find a student to collect fees</label>
                <input type="search" id="student" name="student" class="form-control form-control-lg" value="<c:out value='${studentQuery}'/>"
                       placeholder="Student name or admission number" autofocus>
            </div>
            <div class="col-md-4"><button class="btn btn-primary btn-lg w-100">Search</button></div>
        </form>
        <c:if test="${not empty studentQuery}">
            <div class="list-group mt-3">
                <c:forEach var="s" items="${studentMatches}">
                    <a href="<c:url value='/fees/collect/${s.id}'/>" class="list-group-item list-group-item-action d-flex justify-content-between align-items-center">
                        <span><strong><c:out value="${s.fullName}"/></strong> <span class="text-secondary">&middot; <c:out value="${s.admissionNo}"/> &middot; <c:out value="${s.section.displayName}"/></span></span>
                        <span class="btn btn-sm btn-success"><i class="bi bi-cash me-1"></i>Collect</span>
                    </a>
                </c:forEach>
                <c:if test="${empty studentMatches}"><div class="list-group-item text-secondary">No active student found.</div></c:if>
            </div>
        </c:if>
    </div>
</div>
</sec:authorize>

<div class="card">
    <div class="card-header">Payments</div>
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/fees'/>">
                <input type="search" name="q" class="form-control" value="<c:out value='${q}'/>" placeholder="Student / adm. no / reference">
                <input type="date" name="from" class="form-control" value="${from}" aria-label="From date">
                <input type="date" name="to" class="form-control" value="${to}" aria-label="To date">
                <button class="btn btn-outline-primary"><i class="bi bi-funnel"></i></button>
            </form>
            <a class="btn btn-outline-success" href="<c:url value='/fees/payments/export'/>?<c:out value='${filterQuery}'/>"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
        </div>
        <div class="table-responsive">
            <table class="table table-hover">
                <thead><tr>
                    <th><ui:sortLink field="paymentDate" label="Date" baseUrl="/fees" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Student</th><th>${terms.unit}</th><th>Fee</th>
                    <th><ui:sortLink field="paymentMode" label="Mode" baseUrl="/fees" sort="${sort}" query="${filterQuery}"/></th>
                    <th class="text-end"><ui:sortLink field="amount" label="Amount" baseUrl="/fees" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="status" label="Status" baseUrl="/fees" sort="${sort}" query="${filterQuery}"/></th>
                    <th class="text-end">Actions</th>
                </tr></thead>
                <tbody>
                <c:forEach var="p" items="${payments.content}">
                    <tr>
                        <td><c:out value="${p.paymentDate}"/></td>
                        <td><a class="text-decoration-none fw-semibold" href="<c:url value='/students/${p.student.id}'/>"><c:out value="${p.student.fullName}"/></a>
                            <div class="small text-secondary"><c:out value="${p.student.admissionNo}"/></div></td>
                        <td><c:out value="${p.student.section.displayName}"/></td>
                        <td><c:out value="${p.feeStructure.feeType}"/></td>
                        <td><c:out value="${p.paymentMode}"/><div class="small text-secondary"><c:out value="${p.transactionRef}"/></div></td>
                        <td class="text-end fw-semibold">&#8377;<fmt:formatNumber value="${p.amount}" minFractionDigits="2"/></td>
                        <td><ui:statusBadge value="${p.status}"/></td>
                        <td class="text-end text-nowrap">
                            <a class="btn btn-sm btn-light" href="<c:url value='/fees/payments/${p.id}/receipt'/>" title="Receipt PDF" target="_blank" rel="noopener"><i class="bi bi-file-pdf"></i></a>
                            <sec:authorize access="hasRole('OWNER')">
                                <c:if test="${p.status == 'SUCCESS'}">
                                    <button class="btn btn-sm btn-light text-danger" data-bs-toggle="modal" data-bs-target="#cancel${p.id}" title="Cancel payment"><i class="bi bi-x-circle"></i></button>
                                    <div class="modal fade" id="cancel${p.id}" tabindex="-1" aria-hidden="true">
                                        <div class="modal-dialog modal-dialog-centered"><div class="modal-content text-start">
                                            <form method="post" action="<c:url value='/fees/payments/${p.id}/cancel'/>">
                                                <sec:csrfInput/>
                                                <div class="modal-header"><h5 class="modal-title">Cancel payment</h5><button type="button" class="btn-close" data-bs-dismiss="modal"></button></div>
                                                <div class="modal-body">
                                                    <p>Cancel &#8377;<fmt:formatNumber value="${p.amount}" minFractionDigits="2"/> received from <c:out value="${p.student.fullName}"/>? The amount becomes payable again.</p>
                                                    <label class="form-label required" for="reason${p.id}">Reason</label>
                                                    <input class="form-control" id="reason${p.id}" name="reason" required maxlength="200">
                                                </div>
                                                <div class="modal-footer"><button type="button" class="btn btn-light" data-bs-dismiss="modal">Close</button><button class="btn btn-danger">Cancel payment</button></div>
                                            </form>
                                        </div></div>
                                    </div>
                                </c:if>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${payments.totalElements == 0}"><div class="ss-empty"><i class="bi bi-receipt"></i>No payments found.</div></c:if>
        </div>
        <ui:pagination page="${payments}" baseUrl="/fees" query="${pageQuery}"/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
