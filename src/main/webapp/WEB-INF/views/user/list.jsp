<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Users & roles"/>
<c:set var="activeMenu" value="users"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<c:if test="${not empty resetPassword}">
    <div class="alert alert-warning">
        <h6 class="alert-heading"><i class="bi bi-key me-1"></i>New temporary password (shown only once)</h6>
        Username <strong><c:out value="${resetUsername}"/></strong> &mdash; password <code><c:out value="${resetPassword}"/></code>
        <div class="small mt-1">It must be changed at the next sign-in.</div>
    </div>
</c:if>
<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/users'/>">
                <input type="search" name="q" class="form-control" value="<c:out value='${q}'/>" placeholder="Username, name or email">
                <button class="btn btn-outline-primary"><i class="bi bi-search"></i></button>
            </form>
            <div class="d-flex flex-wrap gap-2">
                <c:if test="${requestsEnabled or pendingRequests > 0}"><a class="btn btn-outline-primary" href="<c:url value='/users/requests'/>"><i class="bi bi-inbox me-1"></i>Requests<c:if test="${pendingRequests > 0}"> <span class="badge text-bg-danger">${pendingRequests}</span></c:if></a></c:if>
                <a class="btn btn-primary" href="<c:url value='/users/register'/>"><i class="bi bi-person-plus me-1"></i>Register</a>
                <a class="btn btn-outline-primary" href="<c:url value='/users/people'/>"><i class="bi bi-person-lock me-1"></i>Create login</a>
                <a class="btn btn-outline-primary" href="<c:url value='/users/new'/>"><i class="bi bi-person-plus me-1"></i>New office user</a>
            </div>
        </div>
        <div class="table-responsive">
            <table class="table table-hover">
                <thead><tr>
                    <th><ui:sortLink field="username" label="Username" baseUrl="/users" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="fullName" label="Name" baseUrl="/users" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Roles</th>
                    <th><ui:sortLink field="lastLoginAt" label="Last login" baseUrl="/users" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="enabled" label="Active" baseUrl="/users" sort="${sort}" query="${filterQuery}"/></th>
                    <th class="text-end">Actions</th>
                </tr></thead>
                <tbody>
                <c:forEach var="u" items="${users.content}">
                    <tr>
                        <td class="fw-semibold"><c:out value="${u.username}"/></td>
                        <td><c:out value="${u.fullName}"/><div class="small text-secondary"><c:out value="${u.email}"/></div></td>
                        <td><c:forEach var="r" items="${u.roles}"><span class="badge text-bg-light border me-1"><c:out value="${fn:replace(r.name, 'ROLE_', '')}"/></span></c:forEach></td>
                        <td class="small"><c:out value="${empty u.lastLoginAt ? 'Never' : u.lastLoginAt.toString().replace('T', ' ').substring(0, 16)}"/></td>
                        <td><ui:statusBadge value="${u.enabled}"/><c:if test="${u.locked}"> <span class="badge text-bg-warning">Locked</span></c:if>
                            <c:if test="${u.mustChangePassword}"><div class="small text-secondary">Temporary password</div></c:if></td>
                        <td class="text-end text-nowrap">
                            <a class="btn btn-sm btn-light" href="<c:url value='/users/${u.id}/edit'/>"><i class="bi bi-pencil"></i></a>
                            <c:if test="${u.id != currentUser.id}">
                                <form method="post" action="<c:url value='/users/${u.id}/toggle'/>" class="d-inline"
                                      data-confirm="${u.enabled ? 'Disable' : 'Enable'} account <c:out value='${u.username}'/>?">
                                    <sec:csrfInput/>
                                    <button class="btn btn-sm btn-light ${u.enabled ? 'text-danger' : 'text-success'}" title="${u.enabled ? 'Disable' : 'Enable'}">
                                        <i class="bi ${u.enabled ? 'bi-person-x' : 'bi-person-check'}"></i></button>
                                </form>
                                <form method="post" action="<c:url value='/users/${u.id}/reset-password'/>" class="d-inline"
                                      data-confirm="Set a new temporary password for <c:out value='${u.username}'/>? The current one stops working.">
                                    <sec:csrfInput/><button class="btn btn-sm btn-light" title="Reset password"><i class="bi bi-key"></i></button>
                                </form>
                                <c:if test="${u.mustChangePassword and u.enabled}">
                                    <form method="post" action="<c:url value='/users/${u.id}/activation'/>" class="d-inline">
                                        <sec:csrfInput/><button class="btn btn-sm btn-light" title="Email the set-password link"><i class="bi bi-envelope"></i></button>
                                    </form>
                                </c:if>
                                <form method="post" action="<c:url value='/users/${u.id}/delete'/>" class="d-inline"
                                      data-confirm="Delete the login <c:out value='${u.username}'/> permanently? The person's own record stays.">
                                    <sec:csrfInput/><button class="btn btn-sm btn-light text-danger" title="Delete login"><i class="bi bi-trash"></i></button>
                                </form>
                            </c:if>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>
        <ui:pagination page="${users}" baseUrl="/users" query="${pageQuery}"/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
