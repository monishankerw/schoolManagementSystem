<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="${place.name}"/>
<c:set var="activeMenu" value="schools"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<c:if test="${not empty newPassword}">
    <div class="alert alert-warning">
        <h6 class="alert-heading"><i class="bi bi-key me-1"></i>Temporary password (shown only once)</h6>
        <ui:signInAt code="${place.code}"/> &mdash; username <strong><c:out value="${newUsername}"/></strong> &mdash; password <code><c:out value="${newPassword}"/></code>
        <div class="small mt-1">It must be changed at the next sign-in.</div>
    </div>
</c:if>
<div class="row g-3">
    <div class="col-lg-7">
        <div class="card"><div class="card-header">Profile</div><div class="card-body">
            <p class="small text-secondary">Code <code><c:out value="${place.code}"/></code> (cannot be changed) &middot; sign-in address
                <a href="<c:url value='/school/${place.code}/login'/>"><c:out value="/school/${place.code}/login"/></a></p>
            <form:form modelAttribute="editForm" action="${pageContext.request.contextPath}/admin/schools/${place.id}" method="post">
                <div class="row g-3">
                    <ui:field path="name" label="Name" required="true" maxlength="150"/>
                    <div class="col-md-6"><form:label path="type" cssClass="form-label">Type</form:label>
                        <form:select path="type" cssClass="form-select"><form:options items="${types}" itemLabel="label"/></form:select></div>
                    <ui:field path="board" label="Board / university" maxlength="40"/>
                    <ui:field path="affiliationNo" label="Affiliation number" maxlength="50"/>
                    <ui:field path="address" label="Address" col="col-12" maxlength="255"/>
                    <ui:field path="city" label="City" col="col-md-4" maxlength="80"/>
                    <ui:field path="state" label="State" col="col-md-4" maxlength="80"/>
                    <ui:field path="pincode" label="PIN code" col="col-md-4" maxlength="6"/>
                    <ui:field path="phone" label="Phone" type="tel" maxlength="20"/>
                    <ui:field path="email" label="Email" type="email" maxlength="120"/>
                    <ui:field path="website" label="Website" maxlength="150"/>
                    <ui:field path="principalName" label="Head" maxlength="120"/>
                </div>
                <button class="btn btn-primary mt-3" type="submit">Save</button>
                <a class="btn btn-light mt-3" href="<c:url value='/admin/schools'/>">Back</a>
            </form:form>
        </div></div>
    </div>
    <div class="col-lg-5">
        <div class="card mb-3"><div class="card-header">Owners</div>
            <ul class="list-group list-group-flush">
                <c:forEach var="o" items="${owners}">
                    <li class="list-group-item">
                        <div class="d-flex justify-content-between"><span class="fw-semibold"><c:out value="${o.fullName}"/></span><ui:statusBadge value="${o.enabled}"/></div>
                        <div class="small text-secondary"><c:out value="${o.username}"/><c:if test="${not empty o.email}"> &middot; <c:out value="${o.email}"/></c:if></div>
                        <form method="post" class="d-inline" action="<c:url value='/admin/schools/${place.id}/owners/${o.id}/reset-password'/>"
                              data-confirm="Set a new temporary password for <c:out value='${o.username}'/>? The current one stops working.">
                            <sec:csrfInput/><input type="hidden" name="username" value="<c:out value='${o.username}'/>">
                            <button class="btn btn-sm btn-light"><i class="bi bi-key me-1"></i>Reset password</button></form>
                        <form method="post" class="d-inline" action="<c:url value='/admin/schools/${place.id}/owners/${o.id}/toggle'/>"
                              data-confirm="${o.enabled ? 'Disable' : 'Enable'} <c:out value='${o.username}'/>?">
                            <sec:csrfInput/><button class="btn btn-sm btn-light">${o.enabled ? 'Disable' : 'Enable'}</button></form>
                    </li>
                </c:forEach>
                <c:if test="${empty owners}"><li class="list-group-item text-secondary">No owner yet.</li></c:if>
            </ul>
            <div class="card-body border-top">
                <form method="post" action="<c:url value='/admin/schools/${place.id}/owners'/>" class="row g-2">
                    <sec:csrfInput/>
                    <div class="col-sm-6"><input class="form-control form-control-sm" name="fullName" placeholder="Full name" aria-label="Full name" maxlength="120" required></div>
                    <div class="col-sm-6"><input class="form-control form-control-sm" name="username" placeholder="Username" aria-label="Username" minlength="3" maxlength="60" required></div>
                    <div class="col-sm-8"><input class="form-control form-control-sm" name="email" type="email" placeholder="Email (gets a set-password link)" aria-label="Email" maxlength="120"></div>
                    <div class="col-sm-4"><button class="btn btn-sm btn-primary w-100">Add owner</button></div>
                </form>
            </div>
        </div>
        <div class="card"><div class="card-header">Block access</div><div class="card-body">
            <p class="small text-secondary">Nobody of this place can sign in until access is resumed. Its data stays.</p>
            <form method="post" action="<c:url value='/admin/schools/${place.id}/access'/>" data-confirm="Block <c:out value='${place.name}'/>? Everybody is signed out." class="d-flex gap-2">
                <sec:csrfInput/><input type="hidden" name="access" value="BLOCKED">
                <input class="form-control form-control-sm" name="reason" placeholder="Reason" aria-label="Reason" maxlength="255" required>
                <button class="btn btn-sm btn-danger">Block</button>
            </form>
        </div></div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
