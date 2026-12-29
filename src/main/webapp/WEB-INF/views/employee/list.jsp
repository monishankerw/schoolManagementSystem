<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Employees"/>
<c:set var="activeMenu" value="employees"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/employees'/>" role="search">
                <input type="search" name="q" value="<c:out value='${q}'/>" class="form-control" placeholder="Name, code or designation" style="min-width:220px">
                <select name="type" class="form-select" data-autosubmit>
                    <option value="">All types</option>
                    <c:forEach var="t" items="${types}">
                        <option value="${t}" ${t == type ? 'selected' : ''}><c:out value="${fn:replace(t, '_', ' ')}"/></option>
                    </c:forEach>
                </select>
                <select name="status" class="form-select" data-autosubmit>
                    <option value="">Any status</option>
                    <c:forEach var="st" items="${statuses}">
                        <option value="${st}" ${st == status ? 'selected' : ''}><c:out value="${fn:replace(st, '_', ' ')}"/></option>
                    </c:forEach>
                </select>
                <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
            </form>
            <div class="d-flex gap-2">
                <a class="btn btn-outline-success" href="<c:url value='/employees/export'/>?<c:out value='${filterQuery}'/>"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
                <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                    <a class="btn btn-primary" href="<c:url value='/employees/new'/>"><i class="bi bi-person-plus me-1"></i>New employee</a>
                </sec:authorize>
            </div>
        </div>

        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th><ui:sortLink field="employeeCode" label="Code" baseUrl="/employees" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="firstName" label="Employee" baseUrl="/employees" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="designation" label="Designation" baseUrl="/employees" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="department" label="Department" baseUrl="/employees" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="employeeType" label="Type" baseUrl="/employees" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="joiningDate" label="Joined" baseUrl="/employees" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="status" label="Status" baseUrl="/employees" sort="${sort}" query="${filterQuery}"/></th>
                    <th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="e" items="${employees.content}">
                    <tr>
                        <td class="fw-semibold"><c:out value="${e.employeeCode}"/></td>
                        <td>
                            <a href="<c:url value='/employees/${e.id}'/>" class="fw-semibold text-decoration-none"><c:out value="${e.fullName}"/></a>
                            <div class="small text-secondary"><c:out value="${e.phone}"/><c:if test="${not empty e.email}"> &middot; <c:out value="${e.email}"/></c:if></div>
                        </td>
                        <td><c:out value="${e.designation}"/></td>
                        <td><c:out value="${empty e.department ? '-' : e.department}"/></td>
                        <td><span class="badge ${e.employeeType == 'TEACHING' ? 'bg-soft-primary text-primary' : 'text-bg-light'}"><c:out value="${fn:replace(e.employeeType, '_', ' ')}"/></span></td>
                        <td><c:out value="${e.joiningDate}"/></td>
                        <td><ui:statusBadge value="${e.status}"/></td>
                        <td class="text-end text-nowrap">
                            <a class="btn btn-sm btn-light" href="<c:url value='/employees/${e.id}'/>" title="View"><i class="bi bi-eye"></i></a>
                            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                                <a class="btn btn-sm btn-light" href="<c:url value='/employees/${e.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                            </sec:authorize>
                            <sec:authorize access="hasRole('OWNER')">
                                <form method="post" action="<c:url value='/employees/${e.id}/delete'/>" class="d-inline"
                                      data-confirm="Delete employee <c:out value='${e.fullName}'/>? This cannot be undone.">
                                    <sec:csrfInput/>
                                    <button type="submit" class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button>
                                </form>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${employees.totalElements == 0}">
                <div class="ss-empty"><i class="bi bi-search"></i>No employees match your filters.</div>
            </c:if>
        </div>
        <ui:pagination page="${employees}" baseUrl="/employees" query="${pageQuery}"/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
