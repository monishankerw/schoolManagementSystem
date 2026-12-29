<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Employee profile"/>
<c:set var="activeMenu" value="employees"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<c:if test="${not empty createdAccounts}">
    <div class="alert alert-warning">
        <h6 class="alert-heading"><i class="bi bi-key me-1"></i>Temporary password (shown only once)</h6>
        <ul class="mb-0">
            <c:forEach var="a" items="${createdAccounts}">
                <li>Username <strong><c:out value="${a.key}"/></strong> &mdash; password <code><c:out value="${a.value}"/></code></li>
            </c:forEach>
        </ul>
        <ui:loginMail/>
    </div>
</c:if>

<div class="row g-3">
    <div class="col-lg-4">
        <div class="card text-center">
            <div class="card-body">
                <div class="rounded-circle bg-soft-primary d-inline-flex align-items-center justify-content-center mb-3" style="width:96px;height:96px">
                    <i class="bi bi-person fs-1"></i>
                </div>
                <h4 class="mb-0"><c:out value="${employee.fullName}"/></h4>
                <div class="text-secondary mb-2"><c:out value="${employee.designation}"/><c:if test="${not empty employee.department}"> &middot; <c:out value="${employee.department}"/></c:if></div>
                <ui:statusBadge value="${employee.status}"/>
                <hr>
                <div class="row text-center">
                    <div class="col"><div class="ss-stat-label">Code</div><div class="fs-6 fw-bold"><c:out value="${employee.employeeCode}"/></div></div>
                    <div class="col"><div class="ss-stat-label">Type</div><div class="fs-6 fw-bold"><c:out value="${fn:replace(employee.employeeType, '_', ' ')}"/></div></div>
                </div>
                <div class="mt-3 small">
                    <c:choose>
                        <c:when test="${not empty employee.user}"><i class="bi bi-person-check text-success me-1"></i>Login: <strong><c:out value="${employee.user.username}"/></strong></c:when>
                        <c:otherwise><i class="bi bi-person-x text-secondary me-1"></i>No login account</c:otherwise>
                    </c:choose>
                </div>
            </div>
            <div class="card-footer bg-transparent d-flex flex-wrap gap-2 justify-content-center ss-no-print">
                <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                    <a class="btn btn-sm btn-primary" href="<c:url value='/employees/${employee.id}/edit'/>"><i class="bi bi-pencil me-1"></i>Edit</a>
                </sec:authorize>
                <c:if test="${not empty teacher}">
                    <a class="btn btn-sm btn-outline-primary" href="<c:url value='/teachers/${teacher.id}'/>"><i class="bi bi-person-video3 me-1"></i>${terms.teacher} page</a>
                </c:if>
                <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
                    <c:if test="${not empty salaryStructure}">
                        <a class="btn btn-sm btn-success" href="<c:url value='/salary/pay?employeeId=${employee.id}'/>"><i class="bi bi-cash me-1"></i>Pay salary</a>
                    </c:if>
                </sec:authorize>
                <button type="button" class="btn btn-sm btn-light" data-print><i class="bi bi-printer"></i></button>
            </div>
            <sec:authorize access="hasRole('OWNER')">
                <c:if test="${empty employee.user and employee.status == 'ACTIVE'}">
                    <div class="card-footer bg-transparent ss-no-print">
                        <form method="post" action="<c:url value='/employees/${employee.id}/create-login'/>" class="d-flex gap-2 justify-content-center"
                              data-confirm="Create a login for this employee?">
                            <sec:csrfInput/>
                            <c:choose>
                                <c:when test="${employee.employeeType == 'TEACHING'}">
                                    <input type="hidden" name="role" value="TEACHER">
                                </c:when>
                                <c:otherwise>
                                    <select name="role" class="form-select form-select-sm" style="max-width:160px" aria-label="Login role">
                                        <c:forEach var="r" items="${loginRoles}">
                                            <option value="${r}"><c:out value="${r}"/></option>
                                        </c:forEach>
                                    </select>
                                </c:otherwise>
                            </c:choose>
                            <button class="btn btn-sm btn-outline-secondary" type="submit"><i class="bi bi-person-lock me-1"></i>Create login</button>
                        </form>
                    </div>
                </c:if>
            </sec:authorize>
        </div>
    </div>
    <div class="col-lg-8">
        <div class="card mb-3">
            <div class="card-header">Personal &amp; employment details</div>
            <div class="card-body">
                <dl class="row ss-definition mb-0">
                    <dt class="col-sm-3">Gender</dt><dd class="col-sm-3"><c:out value="${employee.gender}"/></dd>
                    <dt class="col-sm-3">Date of birth</dt><dd class="col-sm-3"><c:out value="${empty employee.dateOfBirth ? '-' : employee.dateOfBirth}"/></dd>
                    <dt class="col-sm-3">Mobile</dt><dd class="col-sm-3"><c:out value="${employee.phone}"/></dd>
                    <dt class="col-sm-3">Email</dt><dd class="col-sm-3"><c:out value="${empty employee.email ? '-' : employee.email}"/></dd>
                    <dt class="col-sm-3">Address</dt><dd class="col-sm-9"><c:out value="${empty employee.address ? '-' : employee.address}"/></dd>
                    <dt class="col-sm-3">Joining date</dt><dd class="col-sm-3"><c:out value="${employee.joiningDate}"/></dd>
                    <dt class="col-sm-3">Department</dt><dd class="col-sm-3"><c:out value="${empty employee.department ? '-' : employee.department}"/></dd>
                    <c:if test="${not empty teacher}">
                        <dt class="col-sm-3">Qualification</dt><dd class="col-sm-3"><c:out value="${empty teacher.qualification ? '-' : teacher.qualification}"/></dd>
                        <dt class="col-sm-3">Specialization</dt><dd class="col-sm-3"><c:out value="${empty teacher.specialization ? '-' : teacher.specialization}"/></dd>
                        <dt class="col-sm-3">Experience</dt><dd class="col-sm-9"><c:out value="${empty teacher.experienceYears ? '-' : teacher.experienceYears}"/> years</dd>
                    </c:if>
                </dl>
            </div>
        </div>
        <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
        <div class="card">
            <div class="card-header d-flex justify-content-between align-items-center">
                <span>Salary</span>
                <a class="btn btn-sm btn-light" href="<c:url value='/salary/structure?employeeId=${employee.id}'/>"><i class="bi bi-pencil me-1"></i>Structure</a>
            </div>
            <div class="card-body">
                <c:choose>
                    <c:when test="${not empty salaryStructure}">
                        <div class="row text-center mb-3">
                            <div class="col"><div class="ss-stat-label">Gross / month</div><div class="fw-bold">&#8377;<fmt:formatNumber value="${salaryStructure.grossSalary}" minFractionDigits="2"/></div></div>
                            <div class="col"><div class="ss-stat-label">Deductions</div><div class="fw-bold">&#8377;<fmt:formatNumber value="${salaryStructure.totalDeductions}" minFractionDigits="2"/></div></div>
                            <div class="col"><div class="ss-stat-label">Net / month</div><div class="fw-bold text-success">&#8377;<fmt:formatNumber value="${salaryStructure.netSalary}" minFractionDigits="2"/></div></div>
                        </div>
                    </c:when>
                    <c:otherwise><p class="text-secondary">No salary structure defined.</p></c:otherwise>
                </c:choose>
                <c:if test="${not empty salaryPayments}">
                    <h6>Payment history</h6>
                    <ul class="list-group list-group-flush">
                        <c:forEach var="p" items="${salaryPayments}">
                            <li class="list-group-item d-flex justify-content-between align-items-center px-0">
                                <span><c:out value="${p.salaryMonth}"/> &middot; paid <c:out value="${p.paymentDate}"/> &middot; <c:out value="${p.paymentMode}"/>
                                    <ui:statusBadge value="${p.status}"/></span>
                                <span class="fw-semibold">&#8377;<fmt:formatNumber value="${p.netAmount}" minFractionDigits="2"/>
                                    <a class="btn btn-sm btn-light ms-2" href="<c:url value='/salary/payments/${p.id}/slip'/>" title="Salary slip"><i class="bi bi-file-pdf"></i></a></span>
                            </li>
                        </c:forEach>
                    </ul>
                </c:if>
            </div>
        </div>
        </sec:authorize>
    </div>
</div>
<c:if test="${documents != null}">
    <div class="card mt-3 ss-no-print"><div class="card-header">Documents</div>
        <ul class="list-group list-group-flush">
            <c:forEach var="d" items="${documents}">
                <li class="list-group-item d-flex justify-content-between align-items-center"><a href="<c:url value='/documents/${d.id}/file'/>"><i class="bi bi-file-earmark me-1"></i><c:out value="${d.title}"/></a>
                    <form method="post" action="<c:url value='/documents/${d.id}/delete'/>" data-confirm="Delete this document?"><sec:csrfInput/>
                        <button class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button></form></li>
            </c:forEach>
            <c:if test="${empty documents}"><li class="list-group-item text-secondary">No documents yet.</li></c:if>
        </ul>
        <div class="card-body border-top">
            <form method="post" action="<c:url value='/documents'/>" enctype="multipart/form-data" class="row g-2">
                <sec:csrfInput/><input type="hidden" name="employeeId" value="${employee.id}">
                <div class="col-md-5"><input class="form-control form-control-sm" name="title" placeholder="Title, e.g. Birth certificate" aria-label="Title" maxlength="150" required></div>
                <div class="col-md-5"><input class="form-control form-control-sm" type="file" name="file" accept="application/pdf,image/png,image/jpeg,image/webp" aria-label="File" data-preview="none" data-max-bytes="5242880" required></div>
                <div class="col-md-2"><button class="btn btn-sm btn-primary w-100" data-loading-text="Uploading..."><i class="bi bi-upload me-1"></i>Add</button></div>
            </form>
            <div class="form-text">PDF, JPG, PNG or WebP, up to 5 MB.</div>
        </div></div>
</c:if>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
