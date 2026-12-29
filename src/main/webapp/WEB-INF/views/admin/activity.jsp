<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Activity in all institutes"/>
<c:set var="activeMenu" value="activity"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card"><div class="card-body">
    <form method="get" action="<c:url value='/admin/activity'/>" class="d-flex flex-wrap gap-2 mb-3">
        <select name="school" class="form-select w-auto" aria-label="Institute"><option value="">All institutes</option>
            <c:forEach var="s" items="${schools}"><option value="${s.id}" ${s.id == schoolId ? 'selected' : ''}><c:out value="${s.name}"/></option></c:forEach></select>
        <input type="search" name="q" class="form-control w-auto" value="<c:out value='${q}'/>" placeholder="User, action or record" aria-label="Search">
        <button class="btn btn-outline-primary"><i class="bi bi-search me-1"></i>Search</button>
    </form>
    <div class="table-responsive"><table class="table table-hover align-middle">
        <thead><tr><th>Time</th><th>Institute</th><th>User</th><th>Action</th><th>Details</th><th>IP address</th></tr></thead>
        <tbody>
        <c:forEach var="a" items="${logs.content}">
            <tr><td class="small text-nowrap"><c:out value="${a.at.toString().replace('T', ' ').substring(0, 16)}"/></td>
                <td><c:out value="${a.school}"/></td><td><c:out value="${a.username}"/></td>
                <td><span class="badge text-bg-light border"><c:out value="${a.action}"/></span> <span class="small text-secondary"><c:out value="${a.entity}"/></span></td>
                <td class="small"><c:out value="${a.details}"/></td><td class="small"><c:out value="${a.ip}"/></td></tr>
        </c:forEach>
        <c:if test="${empty logs.content}"><tr><td colspan="6" class="ss-empty"><i class="bi bi-inbox"></i>Nothing found</td></tr></c:if>
        </tbody></table></div>
    <ui:pagination page="${logs}" baseUrl="/admin/activity" query="${pageQuery}"/>
</div></div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
