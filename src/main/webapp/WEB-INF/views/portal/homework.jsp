<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Homework"/>
<c:set var="activeMenu" value="portal-homework"/>
<c:set var="switchBase" value="/portal/homework"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/portal/child-switcher.jspf" %>
<c:forEach var="h" items="${homework}">
    <div class="card mb-3"><div class="card-body">
        <div class="d-flex justify-content-between gap-2"><h6 class="mb-1"><c:out value="${h.subject.name}"/>: <c:out value="${h.title}"/></h6>
            <span class="badge align-self-start ${h.dueDate.isBefore(today) ? 'text-bg-secondary' : 'text-bg-primary'}">Due <c:out value="${h.dueDate}"/></span></div>
        <p class="mb-2" style="white-space:pre-line"><c:out value="${h.description}"/></p>
        <span class="small text-secondary"><c:out value="${h.assignedBy.fullName}"/></span>
        <c:if test="${not empty files[h.id]}"><a class="btn btn-sm btn-light ms-2" href="<c:url value='/homework/${h.id}/file'/>"><i class="bi bi-paperclip me-1"></i><c:out value="${files[h.id].fileName}"/></a></c:if>
    </div></div>
</c:forEach>
<c:if test="${empty homework}"><div class="card"><div class="card-body ss-empty"><i class="bi bi-journal-check"></i>No homework.</div></div></c:if>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
