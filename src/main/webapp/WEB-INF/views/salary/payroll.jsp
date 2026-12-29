<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Salary & payroll"/>
<c:set var="activeMenu" value="salary"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<c:if test="${not empty slipPaymentId}">
    <div class="alert alert-success d-flex justify-content-between align-items-center">
        <span><i class="bi bi-check-circle me-1"></i>Payment recorded.</span>
        <a class="btn btn-sm btn-success" href="<c:url value='/salary/payments/${slipPaymentId}/slip'/>" target="_blank" rel="noopener"><i class="bi bi-file-pdf me-1"></i>Open salary slip</a>
    </div>
</c:if>

<div class="row g-3 mb-3">
    <div class="col-sm-4">
        <div class="card h-100"><div class="card-body ss-stat">
            <div class="ss-stat-icon bg-soft-primary"><i class="bi bi-people"></i></div>
            <div><div class="ss-stat-label">Employees on payroll</div><div class="ss-stat-value">${fn:length(rows)}</div></div>
        </div></div>
    </div>
    <div class="col-sm-4">
        <div class="card h-100"><div class="card-body ss-stat">
            <div class="ss-stat-icon bg-soft-success"><i class="bi bi-check2-circle"></i></div>
            <div><div class="ss-stat-label">Paid for <c:out value="${month}"/></div><div class="ss-stat-value">${paidCount} / ${fn:length(rows)}</div></div>
        </div></div>
    </div>
    <div class="col-sm-4">
        <div class="card h-100"><div class="card-body ss-stat">
            <div class="ss-stat-icon bg-soft-warning"><i class="bi bi-currency-rupee"></i></div>
            <div><div class="ss-stat-label">Net disbursed</div><div class="ss-stat-value">&#8377;<fmt:formatNumber value="${totalPaid}" minFractionDigits="2"/></div></div>
        </div></div>
    </div>
</div>

<c:if test="${not empty missingStructures}">
    <div class="alert alert-warning">
        <i class="bi bi-exclamation-triangle me-1"></i>${fn:length(missingStructures)} active employee(s) have no salary structure and are not on the payroll.
        <a href="<c:url value='/salary/structure'/>" class="alert-link">Define structures</a>
    </div>
</c:if>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/salary'/>" class="d-flex gap-2 align-items-center">
                <label for="payrollMonth" class="form-label mb-0">Month</label>
                <input type="month" id="payrollMonth" name="month" value="<c:out value='${month}'/>" max="${currentMonth}" class="form-control" data-autosubmit>
                <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
            </form>
            <div class="d-flex gap-2">
                <a class="btn btn-outline-success" href="<c:url value='/salary/export?month=${month}'/>"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
                <a class="btn btn-outline-secondary" href="<c:url value='/salary/structure'/>"><i class="bi bi-list-columns me-1"></i>Salary structures</a>
            </div>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th>Employee</th><th class="text-center">Days</th><th class="text-end">Gross</th><th class="text-end">Deductions</th>
                    <th class="text-end">Net</th><th>Status</th><th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="r" items="${rows}">
                    <c:set var="p" value="${r.payment}"/>
                    <c:set var="useP" value="${r.paid or r.cancelled}"/>
                    <tr>
                        <td>
                            <a href="<c:url value='/employees/${r.employee.id}'/>" class="fw-semibold text-decoration-none"><c:out value="${r.employee.fullName}"/></a>
                            <div class="small text-secondary"><c:out value="${r.employee.employeeCode}"/> &middot; <c:out value="${r.employee.designation}"/></div>
                        </td>
                        <td class="text-center text-nowrap">
                            ${useP ? p.paidDays : r.computation.paidDays} / ${useP ? p.workingDays : r.computation.workingDays}
                            <c:if test="${not useP and r.attendanceBased}"><i class="bi bi-calendar-check text-secondary ms-1" title="Paid days from staff attendance"></i></c:if>
                        </td>
                        <td class="text-end">&#8377;<fmt:formatNumber value="${useP ? p.grossAmount : r.computation.gross}" minFractionDigits="2"/></td>
                        <td class="text-end">&#8377;<fmt:formatNumber value="${useP ? p.deductions : r.computation.deductions}" minFractionDigits="2"/></td>
                        <td class="text-end fw-semibold">&#8377;<fmt:formatNumber value="${useP ? p.netAmount : r.computation.net}" minFractionDigits="2"/></td>
                        <td>
                            <c:choose>
                                <c:when test="${r.paid}"><span class="badge text-bg-success">Paid</span>
                                    <div class="small text-secondary"><c:out value="${p.paymentDate}"/> &middot; <c:out value="${p.paymentMode}"/></div></c:when>
                                <c:when test="${r.cancelled}"><span class="badge text-bg-danger">Cancelled</span></c:when>
                                <c:otherwise><span class="badge text-bg-warning">Unpaid</span></c:otherwise>
                            </c:choose>
                        </td>
                        <td class="text-end text-nowrap">
                            <c:if test="${not r.paid and not futureMonth}">
                                <a class="btn btn-sm btn-success" href="<c:url value='/salary/pay?employeeId=${r.employee.id}&month=${month}'/>"><i class="bi bi-cash me-1"></i>Pay</a>
                            </c:if>
                            <c:if test="${not empty p}">
                                <a class="btn btn-sm btn-light" href="<c:url value='/salary/payments/${p.id}/slip'/>" target="_blank" rel="noopener" title="Salary slip"><i class="bi bi-file-pdf"></i></a>
                            </c:if>
                            <sec:authorize access="hasRole('OWNER')">
                                <c:if test="${r.paid}">
                                    <form method="post" action="<c:url value='/salary/payments/${p.id}/cancel'/>" class="d-inline-flex gap-1 align-items-center"
                                          data-confirm="Cancel the <c:out value='${month}'/> salary payment of <c:out value='${r.employee.fullName}'/>?">
                                        <sec:csrfInput/>
                                        <input type="text" name="reason" class="form-control form-control-sm" placeholder="Reason" required maxlength="150" style="width:120px" aria-label="Cancellation reason">
                                        <button type="submit" class="btn btn-sm btn-light text-danger" title="Cancel payment"><i class="bi bi-x-circle"></i></button>
                                    </form>
                                </c:if>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty rows}">
                <div class="ss-empty"><i class="bi bi-bank"></i>No employees with a salary structure.</div>
            </c:if>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
