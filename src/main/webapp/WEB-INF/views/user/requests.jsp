<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Registration requests"/>
<c:set var="activeMenu" value="users"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <p class="text-secondary small mb-0">People who asked for an account. They can sign in only after you approve.</p>
            <a class="btn btn-light" href="<c:url value='/users'/>">All users</a>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead><tr><th>Person</th><th>Details given</th><th>Office records</th><th class="text-end">Decision</th></tr></thead>
                <tbody>
                <c:forEach var="row" items="${requests.content}">
                    <c:set var="r" value="${row.request}"/>
                    <tr>
                        <td><span class="fw-semibold"><c:out value="${r.fullName}"/></span>
                            <span class="badge text-bg-light border"><c:out value="${r.personType}"/></span>
                            <div class="small text-secondary">Username <c:out value="${r.username}"/></div></td>
                        <td class="small">
                            <div>Mobile <c:out value="${r.phone}"/></div>
                            <c:if test="${not empty r.email}"><div><c:out value="${r.email}"/></div></c:if>
                            <c:if test="${not empty r.admissionNo}"><div>Admission no <c:out value="${r.admissionNo}"/></div></c:if>
                            <c:if test="${not empty r.dateOfBirth}"><div>Born <c:out value="${r.dateOfBirth}"/></div></c:if>
                            <c:if test="${not empty r.designation}"><div>Job <c:out value="${r.designation}"/></div></c:if>
                        </td>
                        <td class="small ${row.approvable ? 'text-success' : 'text-danger'}"><c:out value="${row.match}"/></td>
                        <td class="text-end">
                            <div class="d-inline-flex flex-wrap gap-2 justify-content-end">
                                <c:if test="${row.approvable}">
                                    <form method="post" action="<c:url value='/users/requests/${r.id}/approve'/>" class="d-inline-flex gap-2">
                                        <sec:csrfInput/>
                                        <c:if test="${row.chooseRole}">
                                            <select name="role" class="form-select form-select-sm" aria-label="Role" required>
                                                <option value="">Role</option>
                                                <option value="TEACHER">${terms.teacher}</option>
                                                <option value="ACCOUNTANT">Accountant</option>
                                                <option value="LIBRARIAN">Librarian</option>
                                                <option value="EMPLOYEE">Employee</option>
                                            </select>
                                        </c:if>
                                        <button class="btn btn-sm btn-primary">Approve</button>
                                    </form>
                                </c:if>
                                <form method="post" action="<c:url value='/users/requests/${r.id}/reject'/>"
                                      data-confirm="Reject the request of <c:out value='${r.fullName}'/>?">
                                    <sec:csrfInput/>
                                    <button class="btn btn-sm btn-light text-danger">Reject</button>
                                </form>
                            </div>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${requests.totalElements == 0}">
                    <tr><td colspan="4" class="text-center text-secondary py-4">No open requests.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
        <ui:pagination page="${requests}" baseUrl="/users/requests" query=""/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
