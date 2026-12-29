<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Collect fee"/>
<c:set var="activeMenu" value="fees"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="row g-3">
    <div class="col-lg-7">
        <div class="card mb-3">
            <div class="card-body d-flex align-items-center gap-3">
                <img src="<c:url value='${not empty student.photoUrl ? student.photoUrl : branding.studentPlaceholderUrl}'/>" alt="" width="64" height="64" class="rounded-circle">
                <div>
                    <h5 class="mb-0"><c:out value="${student.fullName}"/></h5>
                    <div class="text-secondary"><c:out value="${student.admissionNo}"/> &middot; <c:out value="${student.section.displayName}"/>
                        &middot; Parent: <c:out value="${student.parent.displayName}"/> (<c:out value="${student.parent.primaryPhone}"/>)</div>
                </div>
            </div>
        </div>
        <div class="card">
            <div class="card-header">Fee dues &mdash; <c:out value="${currentYear.name}"/></div>
            <div class="table-responsive">
                <table class="table mb-0">
                    <thead><tr><th>Fee head</th><th>Due date</th><th class="text-end">Amount</th><th class="text-end">Paid</th><th class="text-end">Balance</th><th></th></tr></thead>
                    <tbody>
                    <c:forEach var="d" items="${dues}">
                        <tr class="${d.overdue ? 'table-danger' : ''}">
                            <td><c:out value="${d.feeStructure.feeType}"/><div class="small text-secondary"><c:out value="${d.feeStructure.description}"/></div></td>
                            <td><c:out value="${d.feeStructure.dueDate}"/></td>
                            <td class="text-end">&#8377;<fmt:formatNumber value="${d.amount}" minFractionDigits="2"/></td>
                            <td class="text-end">&#8377;<fmt:formatNumber value="${d.paid}" minFractionDigits="2"/></td>
                            <td class="text-end fw-semibold">&#8377;<fmt:formatNumber value="${d.balance}" minFractionDigits="2"/></td>
                            <td><c:choose>
                                <c:when test="${d.fullyPaid}"><span class="badge text-bg-success">Paid</span></c:when>
                                <c:when test="${d.overdue}"><span class="badge text-bg-danger">Overdue</span></c:when>
                                <c:otherwise><span class="badge text-bg-warning">Due</span></c:otherwise>
                            </c:choose></td>
                        </tr>
                    </c:forEach>
                    <c:if test="${empty dues}"><tr><td colspan="6" class="ss-empty">No fee structure defined for this ${terms.unit.toLowerCase()} in the current year.</td></tr></c:if>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
    <div class="col-lg-5">
        <div class="card">
            <div class="card-header"><i class="bi bi-cash-coin me-2"></i>Record payment</div>
            <div class="card-body">
                <c:choose>
                    <c:when test="${empty openDues}">
                        <div class="ss-empty"><i class="bi bi-check2-circle text-success"></i>All fees are paid.</div>
                    </c:when>
                    <c:otherwise>
                        <form:form modelAttribute="paymentForm" action="${pageContext.request.contextPath}/fees/collect" method="post">
                            <form:hidden path="studentId"/>
                            <form:hidden path="paymentReference"/>
                            <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
                            <div class="row g-3">
                                <div class="col-12">
                                    <form:label path="feeStructureId" cssClass="form-label required">Fee head</form:label>
                                    <form:select path="feeStructureId" cssClass="form-select" cssErrorClass="form-select is-invalid" data-amount-target="amount">
                                        <form:option value="" label="Select"/>
                                        <c:forEach var="d" items="${openDues}">
                                            <option value="${d.feeStructure.id}" data-balance="${d.balance}" ${paymentForm.feeStructureId == d.feeStructure.id ? 'selected' : ''}>
                                                <c:out value="${d.feeStructure.feeType}"/> &mdash; balance &#8377;<fmt:formatNumber value="${d.balance}" minFractionDigits="2"/>
                                            </option>
                                        </c:forEach>
                                    </form:select>
                                    <form:errors path="feeStructureId" cssClass="invalid-feedback d-block" element="div"/>
                                </div>
                                <ui:field path="amount" label="Amount (Rs.)" type="number" step="0.01" required="true" col="col-6"/>
                                <ui:field path="paymentDate" label="Payment date" type="date" required="true" col="col-6"/>
                                <div class="col-6">
                                    <form:label path="paymentMode" cssClass="form-label required">Mode</form:label>
                                    <form:select path="paymentMode" cssClass="form-select" items="${modes}" id="paymentMode"/>
                                </div>
                                <div class="col-6" data-show-when="paymentMode=UPI|CARD|NET_BANKING|CHEQUE|BANK_TRANSFER">
                                    <form:label path="transactionRef" cssClass="form-label required">Txn / cheque no.</form:label>
                                    <form:input path="transactionRef" cssClass="form-control" cssErrorClass="form-control is-invalid" maxlength="64"/>
                                    <form:errors path="transactionRef" cssClass="invalid-feedback d-block" element="div"/>
                                </div>
                                <ui:field path="remarks" label="Remarks" col="col-12" maxlength="255"/>
                            </div>
                            <button type="submit" class="btn btn-success w-100 mt-3 py-2" data-loading-text="Processing...">
                                <i class="bi bi-check2-circle me-1"></i>Collect &amp; generate receipt
                            </button>
                            <p class="small text-secondary mt-2 mb-0"><i class="bi bi-shield-check me-1"></i>Each form has a unique reference; submitting twice cannot create a duplicate payment.</p>
                        </form:form>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
