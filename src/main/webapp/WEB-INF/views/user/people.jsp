<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Create login"/>
<c:set var="activeMenu" value="users"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<c:if test="${not empty createdAccounts}">
    <div class="alert alert-warning">
        <h6 class="alert-heading"><i class="bi bi-key me-1"></i>Temporary password (shown only once)</h6>
        <c:forEach var="a" items="${createdAccounts}">
            <div><ui:signInAt code="${school.code}"/> &mdash; username <strong><c:out value="${a.key}"/></strong> &mdash; password <code><c:out value="${a.value}"/></code></div>
        </c:forEach>
        <ui:loginMail/>
    </div>
</c:if>
<ul class="nav nav-tabs mb-3">
    <li class="nav-item"><a class="nav-link ${type == 'STUDENT' ? 'active' : ''}" href="<c:url value='/users/people?type=STUDENT'/>">Students</a></li>
    <li class="nav-item"><a class="nav-link ${type == 'PARENT' ? 'active' : ''}" href="<c:url value='/users/people?type=PARENT'/>">Parents</a></li>
    <li class="nav-item"><a class="nav-link ${type == 'EMPLOYEE' ? 'active' : ''}" href="<c:url value='/users/people?type=EMPLOYEE'/>">Employees</a></li>
</ul>
<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/users/people'/>">
                <input type="hidden" name="type" value="${type}">
                <input type="search" name="q" class="form-control" value="<c:out value='${q}'/>" aria-label="Search"
                       placeholder="${type == 'PARENT' ? 'Name or mobile' : (type == 'STUDENT' ? 'Name or admission no' : 'Name or employee code')}">
                <button class="btn btn-outline-primary" aria-label="Search"><i class="bi bi-search"></i></button>
            </form>
            <a class="btn btn-light" href="<c:url value='/users'/>">All users</a>
        </div>
        <p class="text-secondary small">Only people without a login are listed.</p>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead><tr>
                    <th>Name</th>
                    <th>${type == 'PARENT' ? 'Mobile' : (type == 'STUDENT' ? 'Admission no' : 'Employee code')}</th>
                    <th>${type == 'PARENT' ? 'Children' : (type == 'STUDENT' ? terms.unit : 'Designation')}</th>
                    <th class="text-end">Login</th>
                </tr></thead>
                <tbody>
                <c:forEach var="p" items="${people.content}">
                    <tr>
                        <td class="fw-semibold"><c:out value="${p.name}"/></td>
                        <td><c:out value="${p.reference}"/></td>
                        <td><c:out value="${p.detail}"/></td>
                        <td>
                            <form method="post" action="<c:url value='/users/people/${type}/${p.id}'/>" class="d-flex gap-2 justify-content-end">
                                <sec:csrfInput/>
                                <c:if test="${p.chooseRole}">
                                    <select name="role" class="form-select form-select-sm" style="max-width:150px" aria-label="Role">
                                        <option value="ACCOUNTANT">Accountant</option>
                                        <option value="LIBRARIAN">Librarian</option>
                                        <option value="EMPLOYEE">Employee</option>
                                        <option value="TEACHER">${terms.teacher}</option>
                                    </select>
                                </c:if>
                                <button class="btn btn-sm btn-primary text-nowrap"><i class="bi bi-person-lock me-1"></i>Create login</button>
                            </form>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty people.content}"><tr><td colspan="4" class="ss-empty">Nobody found without a login.</td></tr></c:if>
                </tbody>
            </table>
        </div>
        <ui:pagination page="${people}" baseUrl="/users/people" query="${pageQuery}"/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
