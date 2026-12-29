<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Schools, colleges and coaching centres"/>
<c:set var="activeMenu" value="schools"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<c:if test="${not empty newCode}">
    <div class="alert alert-warning">
        <h6 class="alert-heading"><i class="bi bi-key me-1"></i>First owner (shown only once)</h6>
        <ui:signInAt code="${newCode}"/> &mdash; username <strong><c:out value="${newUsername}"/></strong> &mdash;
        <c:choose>
            <c:when test="${not empty newPassword}">password <code><c:out value="${newPassword}"/></code></c:when>
            <c:otherwise>with the password you entered</c:otherwise>
        </c:choose>
        <div class="small mt-2">Next: this owner signs in and opens <strong>Users &rarr; Register</strong> to create the logins of teachers, students, parents and other staff.</div>
    </div>
</c:if>
<div class="row g-3 mb-3">
    <c:forEach var="t" items="${totals}">
        <div class="col-md-4"><div class="card h-100"><div class="card-body ss-stat">
            <div class="ss-stat-icon ${t.type == 'SCHOOL' ? 'bg-soft-primary' : t.type == 'COLLEGE' ? 'bg-soft-purple' : 'bg-soft-warning'}"><i class="bi ${t.type == 'SCHOOL' ? 'bi-building' : t.type == 'COLLEGE' ? 'bi-bank' : 'bi-lightbulb'}"></i></div>
            <div><div class="ss-stat-label">${t.type.label}s</div><div class="ss-stat-value">${t.places}</div><div class="small text-secondary">${t.students} active students</div></div>
        </div></div></div>
    </c:forEach>
</div>
<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <p class="text-secondary small mb-0">Each one signs in with its own code and sees only its own data.</p>
            <a class="btn btn-primary" href="<c:url value='/admin/schools/new'/>"><i class="bi bi-plus-lg me-1"></i>Add new</a>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead><tr><th>Name</th><th>Code</th><th class="text-end">Students</th><th class="text-end">Logins</th><th>Plan</th><th>Status</th><th></th></tr></thead>
                <tbody>
                <c:forEach var="s" items="${schools}">
                    <tr>
                        <td><a class="fw-semibold text-decoration-none" href="<c:url value='/admin/schools/${s.id}'/>"><c:out value="${s.name}"/></a><div class="small text-secondary">${s.type.label}<c:if test="${not empty s.place}"> &middot; <c:out value="${s.place}"/></c:if></div></td>
                        <td class="text-nowrap"><code><c:out value="${s.code}"/></code></td>
                        <td class="text-end">${s.students}</td>
                        <td class="text-end">${s.users}</td>
                        <td class="small"><c:out value="${s.plan}"/></td>
                        <td><span class="badge rounded-pill ${s.active ? 'text-bg-success' : s.blocked ? 'text-bg-danger' : 'text-bg-warning'}">${s.active ? 'Active' : s.blocked ? 'Blocked' : 'Paused'}</span>
                            <c:if test="${not empty s.statusNote}"><div class="small text-secondary"><c:out value="${s.statusNote}"/></div></c:if></td>
                        <td class="text-end text-nowrap">
                            <form method="post" action="<c:url value='/admin/schools/${s.id}/open'/>" class="d-inline">
                                <sec:csrfInput/>
                                <button class="btn btn-sm btn-primary"><i class="bi bi-box-arrow-in-right me-1"></i>Open</button>
                            </form>
                            <a class="btn btn-sm btn-light" href="<c:url value='/admin/schools/${s.id}'/>">Manage</a>
                            <form method="post" class="d-inline" action="<c:url value='/admin/schools/${s.id}/access'/>"
                                  data-confirm="${s.active ? 'Pause' : 'Resume'} <c:out value='${s.name}'/>?${s.active ? ' Nobody of this school can sign in until you resume it.' : ''}">
                                <sec:csrfInput/>
                                <input type="hidden" name="access" value="${s.active ? 'INACTIVE' : 'ACTIVE'}">
                                <button class="btn btn-sm btn-light">${s.active ? 'Pause' : 'Resume'}</button>
                            </form>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
