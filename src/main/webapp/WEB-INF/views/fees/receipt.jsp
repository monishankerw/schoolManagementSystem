<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Fee receipt"/>
<c:set var="activeMenu" value="fees"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<c:set var="p" value="${receipt.payment}"/>
<div class="d-flex justify-content-end gap-2 mb-3 ss-no-print">
    <a class="btn btn-light" href="<c:url value='/fees'/>"><i class="bi bi-arrow-left me-1"></i>Back</a>
    <button class="btn btn-outline-primary" data-print><i class="bi bi-printer me-1"></i>Print</button>
    <a class="btn btn-primary" href="<c:url value='/fees/receipts/${receipt.id}/pdf'/>" target="_blank" rel="noopener"><i class="bi bi-file-pdf me-1"></i>PDF</a>
    <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
        <a class="btn btn-success" href="<c:url value='/fees/collect/${p.student.id}'/>"><i class="bi bi-plus me-1"></i>Another payment</a>
    </sec:authorize>
</div>
<div class="card mx-auto" style="max-width:780px">
    <div class="card-body p-4">
        <div class="text-center border-bottom pb-3 mb-3">
            <img src="<c:url value='${branding.logoUrl}'/>" alt="" width="48" height="48">
            <h4 class="mb-0 mt-2"><c:out value="${school.name}"/></h4>
            <div class="small text-secondary"><c:out value="${school.address}"/> <c:out value="${school.city}"/></div>
            <h5 class="mt-3 mb-0 text-primary">FEE RECEIPT <c:if test="${p.status == 'CANCELLED'}"><span class="badge text-bg-danger">CANCELLED</span></c:if></h5>
        </div>
        <div class="row small mb-3">
            <div class="col-6"><strong>Receipt no:</strong> <c:out value="${receipt.receiptNo}"/></div>
            <div class="col-6 text-end"><strong>Date:</strong> <c:out value="${p.paymentDate}"/></div>
            <div class="col-6"><strong>Student:</strong> <c:out value="${p.student.fullName}"/></div>
            <div class="col-6 text-end"><strong>Admission no:</strong> <c:out value="${p.student.admissionNo}"/></div>
            <div class="col-6"><strong>${terms.unit}:</strong> <c:out value="${p.student.section.displayName}"/></div>
            <div class="col-6 text-end"><strong>Academic year:</strong> <c:out value="${p.feeStructure.academicYear.name}"/></div>
        </div>
        <table class="table table-bordered">
            <thead class="table-light"><tr><th>Fee head</th><th>Mode</th><th>Reference</th><th class="text-end">Amount</th></tr></thead>
            <tbody>
            <tr>
                <td><c:out value="${p.feeStructure.feeType}"/></td>
                <td><c:out value="${p.paymentMode}"/></td>
                <td><c:out value="${empty p.transactionRef ? '-' : p.transactionRef}"/></td>
                <td class="text-end">&#8377;<fmt:formatNumber value="${p.amount}" minFractionDigits="2"/></td>
            </tr>
            <tr class="fw-bold"><td colspan="3" class="text-end">Total</td><td class="text-end">&#8377;<fmt:formatNumber value="${p.amount}" minFractionDigits="2"/></td></tr>
            </tbody>
        </table>
        <div class="d-flex justify-content-between small text-secondary mt-4">
            <span>Collected by <c:out value="${empty receipt.issuedBy ? '-' : receipt.issuedBy.fullName}"/></span>
            <span>Authorised signatory</span>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
