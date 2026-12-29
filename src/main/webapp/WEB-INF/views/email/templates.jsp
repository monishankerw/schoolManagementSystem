<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Email templates"/>
<c:set var="activeMenu" value="email"/>
<c:set var="emailTab" value="templates"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/email/nav.jspf" %>
<div class="card">
    <div class="table-responsive">
        <table class="table table-hover align-middle mb-0">
            <thead><tr><th>Template</th><th>Sent to</th><th>Subject</th><th>Version</th><th>Status</th><th></th></tr></thead>
            <tbody>
            <c:forEach var="t" items="${templates}">
                <tr>
                    <td class="fw-semibold"><c:out value="${t.type().label}"/></td>
                    <td class="small"><c:out value="${t.type().recipients}"/></td>
                    <td class="small text-truncate" style="max-width:320px"><c:out value="${t.subject()}"/></td>
                    <td><span class="badge ${t.customised() ? 'text-bg-primary' : 'text-bg-light border'}">${t.customised() ? 'Customised' : 'Built-in'}</span></td>
                    <td><span class="badge ${t.enabled() ? 'text-bg-success' : 'text-bg-secondary'}">${t.enabled() ? 'On' : 'Off'}</span></td>
                    <td class="text-end"><a class="btn btn-sm btn-outline-primary" href="<c:url value='/email/templates/${t.type()}'/>"><i class="bi bi-pencil me-1"></i>Edit</a></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
