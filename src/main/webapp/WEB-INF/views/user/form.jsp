<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="editing" value="${not empty userForm.id}"/>
<c:set var="pageTitle" value="${editing ? 'Edit user' : 'New office user'}"/>
<c:set var="activeMenu" value="users"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card" style="max-width:820px">
    <div class="card-body">
        <form:form modelAttribute="userForm" action="${pageContext.request.contextPath}/users" method="post">
            <form:hidden path="id"/>
            <c:if test="${editing}"><form:hidden path="username"/></c:if>
            <div class="row g-3">
                <c:choose>
                    <c:when test="${editing}">
                        <div class="col-md-6"><label class="form-label">Username</label><input class="form-control" value="<c:out value='${userForm.username}'/>" disabled></div>
                    </c:when>
                    <c:otherwise><ui:field path="username" label="Username" required="true" maxlength="60"/></c:otherwise>
                </c:choose>
                <ui:field path="fullName" label="Full name" required="true" maxlength="120"/>
                <ui:field path="email" label="Email" type="email" maxlength="120"/>
                <ui:field path="phone" label="Phone" type="tel" maxlength="20"/>
                <ui:field path="password" label="${editing ? 'New password (leave blank to keep)' : 'Password'}" type="password"
                          required="${not editing}" help="At least 8 characters with letters and digits" maxlength="72"/>
                <div class="col-md-6">
                    <form:label path="confirmPassword" cssClass="form-label ${editing ? '' : 'required'}">Re-enter password</form:label>
                    <form:password path="confirmPassword" cssClass="form-control" autocomplete="new-password" maxlength="72"/>
                    <form:errors path="passwordConfirmed" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <div class="col-md-6 d-flex align-items-end">
                    <div class="form-check form-switch">
                        <form:checkbox path="enabled" cssClass="form-check-input" id="enabled"/>
                        <label class="form-check-label" for="enabled">Account enabled</label>
                    </div>
                </div>
                <div class="col-12">
                    <label class="form-label required">Roles</label>
                    <div class="d-flex flex-wrap gap-3">
                        <c:forEach var="r" items="${roles}">
                            <div class="form-check">
                                <form:checkbox path="roles" value="${r.name}" cssClass="form-check-input" id="role_${r.id}"/>
                                <label class="form-check-label" for="role_${r.id}" title="<c:out value='${r.description}'/>"><c:out value="${fn:replace(r.name, 'ROLE_', '')}"/></label>
                            </div>
                        </c:forEach>
                    </div>
                    <c:if test="${not editing}"><div class="form-text">For a student, parent or teacher, use
                        <a href="<c:url value='/users/people'/>">Create login</a> and pick the person.</div></c:if>
                    <form:errors path="roles" cssClass="invalid-feedback d-block" element="div"/>
                </div>
            </div>
            <div class="d-flex justify-content-end gap-2 mt-4">
                <a class="btn btn-light" href="<c:url value='/users'/>">Cancel</a>
                <button class="btn btn-primary"><i class="bi bi-check2 me-1"></i>Save</button>
            </div>
        </form:form>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
