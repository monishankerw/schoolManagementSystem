<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Student profile"/>
<c:set var="activeMenu" value="students"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<c:if test="${not empty createdAccounts}">
    <div class="alert alert-warning">
        <h6 class="alert-heading"><i class="bi bi-key me-1"></i>Temporary passwords (shown only once)</h6>
        <ul class="mb-0">
            <c:forEach var="e" items="${createdAccounts}">
                <li>Username <strong><c:out value="${e.key}"/></strong> &mdash; password <code><c:out value="${e.value}"/></code></li>
            </c:forEach>
        </ul>
        <ui:loginMail/>
    </div>
</c:if>

<div class="row g-3">
    <div class="col-lg-4">
        <div class="card text-center">
            <div class="card-body">
                <img src="<c:url value='${not empty student.photoUrl ? student.photoUrl : branding.studentPlaceholderUrl}'/>" alt=""
                     class="rounded-circle mb-3" width="96" height="96" style="object-fit:cover">
                <h4 class="mb-0"><c:out value="${student.fullName}"/></h4>
                <div class="text-secondary mb-2"><c:out value="${student.section.displayName}"/> &middot; Roll <c:out value="${student.rollNumber}"/></div>
                <ui:statusBadge value="${student.status}"/>
                <hr>
                <div class="row text-center">
                    <div class="col"><div class="ss-stat-label">Attendance</div>
                        <div class="fs-5 fw-bold"><c:out value="${attendancePercent != null ? attendancePercent.toString().concat('%') : '-'}"/></div></div>
                    <div class="col"><div class="ss-stat-label">Adm. no</div><div class="fs-6 fw-bold"><c:out value="${student.admissionNo}"/></div></div>
                </div>
            </div>
            <div class="card-footer bg-transparent d-flex flex-wrap gap-2 justify-content-center ss-no-print">
                <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                    <a class="btn btn-sm btn-primary" href="<c:url value='/students/${student.id}/edit'/>"><i class="bi bi-pencil me-1"></i>Edit</a>
                </sec:authorize>
                <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
                    <a class="btn btn-sm btn-success" href="<c:url value='/fees/collect/${student.id}'/>"><i class="bi bi-cash me-1"></i>Collect fee</a>
                </sec:authorize>
                <sec:authorize access="hasRole('OWNER')">
                    <c:if test="${empty student.user or (not empty student.parent and empty student.parent.user)}">
                        <form method="post" action="<c:url value='/students/${student.id}/accounts'/>" class="d-inline"
                              data-confirm="Create portal logins for this student and parent?">
                            <sec:csrfInput/>
                            <button class="btn btn-sm btn-outline-secondary" type="submit"><i class="bi bi-person-lock me-1"></i>Create portal logins</button>
                        </form>
                    </c:if>
                </sec:authorize>
                <button type="button" class="btn btn-sm btn-light" data-print><i class="bi bi-printer"></i></button>
            </div>
            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
            <div class="card-footer bg-transparent ss-no-print">
                <form method="post" action="<c:url value='/students/${student.id}/photo'/>" enctype="multipart/form-data" class="d-flex gap-2">
                    <sec:csrfInput/>
                    <input type="file" name="file" accept="image/png,image/jpeg,image/webp" class="form-control form-control-sm" required aria-label="Student photo">
                    <button class="btn btn-sm btn-outline-primary text-nowrap" type="submit"><i class="bi bi-upload me-1"></i>Photo</button>
                </form>
                <c:if test="${fn:startsWith(student.photoUrl, '/media/')}">
                    <form method="post" action="<c:url value='/students/${student.id}/photo/delete'/>" class="mt-2" data-confirm="Remove this student's photo?">
                        <sec:csrfInput/><button class="btn btn-link btn-sm text-danger p-0" type="submit">Remove photo</button>
                    </form>
                </c:if>
            </div>
            </sec:authorize>
        </div>
    </div>
    <div class="col-lg-8">
        <div class="card mb-3">
            <div class="card-header">Personal &amp; admission details</div>
            <div class="card-body">
                <dl class="row ss-definition mb-0">
                    <dt class="col-sm-3">Date of birth</dt><dd class="col-sm-3"><c:out value="${student.dateOfBirth}"/></dd>
                    <dt class="col-sm-3">Gender</dt><dd class="col-sm-3"><c:out value="${student.gender}"/></dd>
                    <dt class="col-sm-3">Blood group</dt><dd class="col-sm-3"><c:out value="${empty student.bloodGroup ? '-' : student.bloodGroup}"/></dd>
                    <dt class="col-sm-3">Mobile</dt><dd class="col-sm-3"><c:out value="${empty student.phone ? '-' : student.phone}"/></dd>
                    <dt class="col-sm-3">Email</dt><dd class="col-sm-9"><c:out value="${empty student.email ? '-' : student.email}"/></dd>
                    <dt class="col-sm-3">Address</dt>
                    <dd class="col-sm-9"><c:out value="${student.address}"/> <c:out value="${student.city}"/> <c:out value="${student.state}"/> <c:out value="${student.pincode}"/></dd>
                    <dt class="col-sm-3">Admission date</dt><dd class="col-sm-3"><c:out value="${student.admissionDate}"/></dd>
                    <dt class="col-sm-3">Application no</dt><dd class="col-sm-3"><c:out value="${admission.applicationNo}"/></dd>
                    <dt class="col-sm-3">Previous school or college</dt><dd class="col-sm-9"><c:out value="${empty admission.previousSchool ? '-' : admission.previousSchool}"/></dd>
                </dl>
            </div>
        </div>
        <div class="card mb-3">
            <div class="card-header">Parent / guardian</div>
            <div class="card-body">
                <dl class="row ss-definition mb-0">
                    <dt class="col-sm-3">Father</dt><dd class="col-sm-3"><c:out value="${empty student.parent.fatherName ? '-' : student.parent.fatherName}"/></dd>
                    <dt class="col-sm-3">Mother</dt><dd class="col-sm-3"><c:out value="${empty student.parent.motherName ? '-' : student.parent.motherName}"/></dd>
                    <dt class="col-sm-3">Guardian</dt><dd class="col-sm-3"><c:out value="${empty student.parent.guardianName ? '-' : student.parent.guardianName}"/></dd>
                    <dt class="col-sm-3">Mobile</dt><dd class="col-sm-3"><c:out value="${student.parent.primaryPhone}"/></dd>
                    <dt class="col-sm-3">Email</dt><dd class="col-sm-3"><c:out value="${empty student.parent.email ? '-' : student.parent.email}"/></dd>
                    <dt class="col-sm-3">Occupation</dt><dd class="col-sm-3"><c:out value="${empty student.parent.occupation ? '-' : student.parent.occupation}"/></dd>
                </dl>
            </div>
        </div>
        <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL','ACCOUNTANT')">
        <div class="card">
            <div class="card-header">Fees &mdash; <c:out value="${currentYear.name}"/></div>
            <div class="table-responsive">
                <table class="table mb-0">
                    <thead><tr><th>Fee head</th><th>Due date</th><th class="text-end">Amount</th><th class="text-end">Paid</th><th class="text-end">Balance</th><th></th></tr></thead>
                    <tbody>
                    <c:forEach var="d" items="${dues}">
                        <tr>
                            <td><c:out value="${d.feeStructure.feeType}"/></td>
                            <td><c:out value="${d.feeStructure.dueDate}"/></td>
                            <td class="text-end">&#8377;<fmt:formatNumber value="${d.amount}" minFractionDigits="2"/></td>
                            <td class="text-end">&#8377;<fmt:formatNumber value="${d.paid}" minFractionDigits="2"/></td>
                            <td class="text-end fw-semibold">&#8377;<fmt:formatNumber value="${d.balance}" minFractionDigits="2"/></td>
                            <td>
                                <c:choose>
                                    <c:when test="${d.fullyPaid}"><span class="badge text-bg-success">Paid</span></c:when>
                                    <c:when test="${d.overdue}"><span class="badge text-bg-danger">Overdue</span></c:when>
                                    <c:otherwise><span class="badge text-bg-warning">Due</span></c:otherwise>
                                </c:choose>
                            </td>
                        </tr>
                    </c:forEach>
                    <c:if test="${empty dues}"><tr><td colspan="6" class="ss-empty">No fee structure defined for this ${terms.unit.toLowerCase()}.</td></tr></c:if>
                    </tbody>
                </table>
            </div>
            <c:if test="${not empty payments}">
                <div class="card-body border-top">
                    <h6 class="mb-3">Payment history</h6>
                    <ul class="list-group list-group-flush">
                        <c:forEach var="p" items="${payments}">
                            <li class="list-group-item d-flex justify-content-between align-items-center px-0">
                                <span><c:out value="${p.paymentDate}"/> &middot; <c:out value="${p.feeStructure.feeType}"/> &middot; <c:out value="${p.paymentMode}"/>
                                    <ui:statusBadge value="${p.status}"/></span>
                                <span class="fw-semibold">&#8377;<fmt:formatNumber value="${p.amount}" minFractionDigits="2"/>
                                    <a class="btn btn-sm btn-light ms-2" href="<c:url value='/fees/payments/${p.id}/receipt'/>" title="Receipt PDF"><i class="bi bi-file-pdf"></i></a></span>
                            </li>
                        </c:forEach>
                    </ul>
                </div>
            </c:if>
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
                <sec:csrfInput/><input type="hidden" name="studentId" value="${student.id}">
                <div class="col-md-5"><input class="form-control form-control-sm" name="title" placeholder="Title, e.g. Birth certificate" aria-label="Title" maxlength="150" required></div>
                <div class="col-md-5"><input class="form-control form-control-sm" type="file" name="file" accept="application/pdf,image/png,image/jpeg,image/webp" aria-label="File" data-preview="none" data-max-bytes="5242880" required></div>
                <div class="col-md-2"><button class="btn btn-sm btn-primary w-100" data-loading-text="Uploading..."><i class="bi bi-upload me-1"></i>Add</button></div>
            </form>
            <div class="form-text">PDF, JPG, PNG or WebP, up to 5 MB.</div>
        </div></div>
</c:if>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
