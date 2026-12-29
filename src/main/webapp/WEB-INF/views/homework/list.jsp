<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Homework"/>
<c:set var="activeMenu" value="homework"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card"><div class="card-body">
    <div class="ss-toolbar">
        <form method="get" action="<c:url value='/homework'/>" role="search">
            <select name="sectionId" class="form-select w-auto" aria-label="${terms.section}"><option value="">All</option>
                <c:forEach var="s" items="${sections}"><option value="${s.id}" ${s.id == sectionId ? 'selected' : ''}><c:out value="${s.displayName}"/></option></c:forEach></select>
            <input type="search" name="q" value="<c:out value='${q}'/>" class="form-control w-auto" placeholder="Search titles" aria-label="Search">
            <button class="btn btn-outline-primary" title="Search"><i class="bi bi-search"></i></button>
        </form>
        <c:if test="${not empty sections}"><a class="btn btn-primary" href="<c:url value='/homework/new'/>"><i class="bi bi-plus-lg me-1"></i>New homework</a></c:if>
    </div>
    <div class="table-responsive"><table class="table table-hover align-middle">
        <thead><tr><th><ui:sortLink field="title" label="Title" baseUrl="/homework" sort="${sort}" query="${filterQuery}"/></th><th><c:out value="${terms.section}"/></th><th>Subject</th>
            <th><ui:sortLink field="dueDate" label="Due" baseUrl="/homework" sort="${sort}" query="${filterQuery}"/></th><th>Given by</th><th class="text-end">Actions</th></tr></thead>
        <tbody>
        <c:forEach var="h" items="${homework.content}">
            <tr><td><span class="fw-semibold"><c:out value="${h.title}"/></span><div class="small text-secondary text-truncate" style="max-width:320px"><c:out value="${h.description}"/></div></td>
                <td><c:out value="${h.section.displayName}"/></td><td><c:out value="${h.subject.name}"/></td><td class="text-nowrap"><c:out value="${h.dueDate}"/></td>
                <td><c:out value="${empty h.assignedBy ? '-' : h.assignedBy.fullName}"/></td>
                <td class="text-end text-nowrap">
                    <c:if test="${not empty files[h.id]}"><a class="btn btn-sm btn-light" href="<c:url value='/homework/${h.id}/file'/>" title="Attachment"><i class="bi bi-paperclip"></i></a></c:if>
                    <c:if test="${editable.contains(h.id)}">
                        <a class="btn btn-sm btn-light" href="<c:url value='/homework/${h.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                        <form method="post" class="d-inline" action="<c:url value='/homework/${h.id}/delete'/>" data-confirm="Delete this homework?"><sec:csrfInput/>
                            <button class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button></form>
                    </c:if></td></tr>
        </c:forEach>
        <c:if test="${empty homework.content}"><tr><td colspan="6" class="ss-empty"><i class="bi bi-journal"></i>${empty sections ? 'You are not assigned to a section yet.' : 'No homework found'}</td></tr></c:if>
        </tbody></table></div>
    <ui:pagination page="${homework}" baseUrl="/homework" query="${pageQuery}"/>
</div></div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
