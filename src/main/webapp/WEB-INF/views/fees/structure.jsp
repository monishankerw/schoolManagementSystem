<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Fee structure"/>
<c:set var="activeMenu" value="fee-structure"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/fees/structure'/>">
                <select name="yearId" class="form-select" data-autosubmit>
                    <c:forEach var="y" items="${years}"><option value="${y.id}" ${y.id == yearId ? 'selected' : ''}><c:out value="${y.name}"/></option></c:forEach>
                </select>
                <select name="classId" class="form-select" data-autosubmit>
                    <option value="">All ${terms.units.toLowerCase()}</option>
                    <c:forEach var="c" items="${classes}"><option value="${c.id}" ${c.id == classId ? 'selected' : ''}><c:out value="${c.name}"/></option></c:forEach>
                </select>
            </form>
            <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
                <a class="btn btn-primary" href="<c:url value='/fees/structure/new'/>"><i class="bi bi-plus-lg me-1"></i>Add fee</a>
            </sec:authorize>
        </div>
        <div class="table-responsive">
            <table class="table table-hover">
                <thead><tr><th>${terms.unit}</th><th>Fee type</th><th>Description</th><th>Due date</th><th class="text-end">Amount</th><th></th></tr></thead>
                <tbody>
                <c:forEach var="f" items="${structures}">
                    <tr>
                        <td class="fw-semibold"><c:out value="${f.schoolClass.name}"/></td>
                        <td><span class="badge text-bg-light border"><c:out value="${f.feeType}"/></span></td>
                        <td class="text-secondary"><c:out value="${f.description}"/></td>
                        <td><c:out value="${f.dueDate}"/></td>
                        <td class="text-end fw-semibold">&#8377;<fmt:formatNumber value="${f.amount}" minFractionDigits="2"/></td>
                        <td class="text-end text-nowrap">
                            <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
                                <a class="btn btn-sm btn-light" href="<c:url value='/fees/structure/${f.id}/edit'/>"><i class="bi bi-pencil"></i></a>
                                <form method="post" action="<c:url value='/fees/structure/${f.id}/delete'/>" class="d-inline" data-confirm="Delete this fee head?">
                                    <sec:csrfInput/><button class="btn btn-sm btn-light text-danger"><i class="bi bi-trash"></i></button>
                                </form>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty structures}"><div class="ss-empty"><i class="bi bi-list-columns"></i>No fees defined.</div></c:if>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
