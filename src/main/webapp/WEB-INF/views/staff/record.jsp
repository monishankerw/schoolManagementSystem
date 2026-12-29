<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="My record"/>
<c:set var="activeMenu" value="my-record"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="ss-hero ss-bg mb-4" data-bg-images="<c:out value='${branding.dashboardBackgroundsJson}'/>"
     data-bg-interval="${branding.rotationSeconds}" data-bg-base="${pageContext.request.contextPath}">
    <div class="ss-bg-layer is-visible" style="background-image:url('<c:url value='${branding.firstDashboardBackground}'/>')"></div>
    <div><h2>Welcome, <c:out value="${currentUser.fullName}"/></h2><p class="mb-0"><c:out value="${school.name}"/></p></div>
</div>
<div class="row g-3">
    <div class="col-lg-5">
        <div class="card mb-3"><div class="card-header">My details</div><div class="card-body">
            <c:choose>
                <c:when test="${not empty employee}">
                    <dl class="ss-definition mb-0">
                        <dt>Employee code</dt><dd><c:out value="${employee.employeeCode}"/></dd>
                        <dt>Designation</dt><dd><c:out value="${employee.designation}"/></dd>
                        <c:if test="${not empty employee.department}"><dt>Department</dt><dd><c:out value="${employee.department}"/></dd></c:if>
                        <dt>Joined</dt><dd><c:out value="${employee.joiningDate}"/></dd>
                        <dt>Phone</dt><dd><c:out value="${employee.phone}"/></dd>
                    </dl>
                </c:when>
                <c:otherwise><p class="text-secondary mb-0">This login is not linked to an employee record.</p></c:otherwise>
            </c:choose>
        </div></div>
        <div class="card"><div class="card-header d-flex justify-content-between"><span>Notices</span><a class="small" href="<c:url value='/notices'/>">All</a></div>
            <ul class="list-group list-group-flush">
                <c:forEach var="n" items="${notices}"><li class="list-group-item"><a class="text-decoration-none" href="<c:url value='/notices/${n.id}'/>"><c:out value="${n.title}"/></a>
                    <div class="small text-secondary"><c:out value="${n.publishDate}"/></div></li></c:forEach>
                <c:if test="${empty notices}"><li class="list-group-item text-secondary">No notices.</li></c:if>
            </ul></div>
    </div>
    <div class="col-lg-7">
        <c:if test="${salaries != null}">
            <div class="card mb-3"><div class="card-header">Salary</div><div class="table-responsive"><table class="table mb-0">
                <thead><tr><th>Month</th><th class="text-end">Net amount</th><th>Status</th><th></th></tr></thead><tbody>
                <c:forEach var="p" items="${salaries}"><tr><td><c:out value="${p.salaryMonth}"/></td>
                    <td class="text-end">&#8377;<fmt:formatNumber value="${p.netAmount}" minFractionDigits="2"/></td><td><ui:statusBadge value="${p.status}"/></td>
                    <td class="text-end"><a class="btn btn-sm btn-light" target="_blank" rel="noopener" href="<c:url value='/my/record/slip/${p.id}'/>"><i class="bi bi-file-earmark-pdf me-1"></i>Slip</a></td></tr></c:forEach>
                <c:if test="${empty salaries}"><tr><td colspan="4" class="text-secondary">No salary paid yet.</td></tr></c:if>
                </tbody></table></div></div>
        </c:if>
        <c:if test="${books != null}">
            <div class="card"><div class="card-header">Library books</div><div class="table-responsive"><table class="table mb-0">
                <thead><tr><th>Book</th><th>Due</th><th>Status</th></tr></thead><tbody>
                <c:forEach var="b" items="${books}"><tr><td><c:out value="${b.book.title}"/></td><td><c:out value="${b.dueDate}"/></td><td><ui:statusBadge value="${b.status}"/></td></tr></c:forEach>
                <c:if test="${empty books}"><tr><td colspan="3" class="text-secondary">No books borrowed.</td></tr></c:if>
                </tbody></table></div></div>
        </c:if>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
