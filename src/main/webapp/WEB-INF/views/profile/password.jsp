<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Change password"/>
<c:set var="activeMenu" value="profile"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card mx-auto" style="max-width:520px">
    <div class="card-body p-4">
        <form:form modelAttribute="passwordForm" action="${pageContext.request.contextPath}/profile/password" method="post">
            <c:if test="${currentUser.mustChangePassword}">
                <div class="alert alert-warning" role="status"><i class="bi bi-key me-2"></i>You signed in with a temporary password. Choose your own to continue.</div>
            </c:if>
            <form:errors path="" cssClass="alert alert-danger" element="div"/>
            <div class="row g-3">
                <ui:field path="currentPassword" label="Current password" type="password" required="true" col="col-12" maxlength="72"/>
                <ui:field path="newPassword" label="New password" type="password" required="true" col="col-12"
                          help="8-72 characters, must include letters and digits" maxlength="72"/>
                <ui:field path="confirmPassword" label="Confirm new password" type="password" required="true" col="col-12" maxlength="72"/>
            </div>
            <button class="btn btn-primary w-100 mt-3"><i class="bi bi-check2 me-1"></i>Update password</button>
        </form:form>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
