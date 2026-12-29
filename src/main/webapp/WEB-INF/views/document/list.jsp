<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Documents"/>
<c:set var="activeMenu" value="documents"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card"><div class="card-body">
    <c:if test="${office}">
        <form method="get" action="<c:url value='/documents'/>" class="d-flex gap-2 mb-2" role="search">
            <input type="search" name="q" value="<c:out value='${q}'/>" class="form-control w-auto" placeholder="Title or name" aria-label="Search"><button class="btn btn-outline-primary" title="Search"><i class="bi bi-search"></i></button></form>
        <p class="small text-secondary">Add documents on the page of the student or employee.</p>
    </c:if>
    <div class="table-responsive"><table class="table align-middle">
        <thead><tr><th>Title</th><th>Belongs to</th><th>Added</th><th class="text-end">Size</th><th></th></tr></thead><tbody>
        <c:forEach var="d" items="${documents}"><tr>
            <td class="fw-semibold"><c:out value="${d.title}"/></td>
            <td><c:out value="${empty d.student ? d.employee.fullName : d.student.fullName}"/></td>
            <td><c:out value="${d.createdAt.toLocalDate()}"/></td><td class="text-end"><fmt:formatNumber value="${d.fileSize / 1024}" maxFractionDigits="0"/> KB</td>
            <td class="text-end text-nowrap"><a class="btn btn-sm btn-light" href="<c:url value='/documents/${d.id}/file'/>"><i class="bi bi-download me-1"></i>Download</a>
                <c:if test="${office}"><form method="post" class="d-inline" action="<c:url value='/documents/${d.id}/delete'/>" data-confirm="Delete this document?"><sec:csrfInput/>
                    <button class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button></form></c:if></td></tr></c:forEach>
        <c:if test="${empty documents}"><tr><td colspan="5" class="ss-empty"><i class="bi bi-folder2"></i>No documents</td></tr></c:if>
        </tbody></table></div>
    <c:if test="${office}"><ui:pagination page="${found}" baseUrl="/documents" query="${pageQuery}"/></c:if>
</div></div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
