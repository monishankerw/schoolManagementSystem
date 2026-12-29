<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Roles & permissions"/>
<c:set var="activeMenu" value="permissions"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card"><div class="card-body">
    <p class="text-secondary small">Applies to all institutes, from the next click. Clear a box to take an area away from a role. A dash means that the role never has this area.
        Owners always have everything in their own institute.</p>
    <form method="post" action="<c:url value='/admin/permissions'/>">
        <sec:csrfInput/>
        <div class="table-responsive"><table class="table align-middle text-center">
            <thead><tr><th class="text-start">Area</th><c:forEach var="r" items="${roles}"><th class="small"><c:out value="${fn:substring(r, 0, 1)}${fn:toLowerCase(fn:substring(r, 1, 20))}"/></th></c:forEach></tr></thead>
            <tbody>
            <c:forEach var="row" items="${rows}">
                <tr><th class="text-start fw-normal"><c:out value="${row.key.label}"/></th>
                    <c:forEach var="cell" items="${row.value}"><td>
                        <c:choose>
                            <c:when test="${cell.available}"><input type="checkbox" class="form-check-input" name="allow" value="${cell.key}" ${cell.allowed ? 'checked' : ''} aria-label="${cell.key}"></c:when>
                            <c:otherwise><span class="text-secondary">&ndash;</span></c:otherwise>
                        </c:choose></td></c:forEach></tr>
            </c:forEach>
            </tbody></table></div>
        <button class="btn btn-primary" type="submit">Save</button>
    </form>
</div></div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
