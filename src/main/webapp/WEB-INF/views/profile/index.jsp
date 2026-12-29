<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="My profile"/>
<c:set var="activeMenu" value="profile"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card mx-auto" style="max-width:640px">
    <div class="card-body p-4">
        <div class="text-center">
            <c:choose>
                <c:when test="${not empty user.photoUrl}"><img id="photoPreview" class="ss-avatar ss-avatar-lg mb-3" src="<c:url value='${user.photoUrl}'/>" alt="Your photo"></c:when>
                <c:otherwise><span class="ss-avatar ss-avatar-lg mb-3" data-preview-fallback><c:out value="${currentUser.initials}"/></span>
                    <img id="photoPreview" class="ss-avatar ss-avatar-lg mb-3" alt="Preview of your photo" hidden></c:otherwise>
            </c:choose>
            <h4 class="mb-0"><c:out value="${user.fullName}"/></h4>
            <div class="text-secondary mb-3">@<c:out value="${user.username}"/> &middot; <c:out value="${currentUser.roleNames}"/></div>
            <form method="post" action="<c:url value='/profile/photo'/>" enctype="multipart/form-data" class="d-flex flex-wrap justify-content-center gap-2">
                <sec:csrfInput/>
                <input type="file" name="file" accept="image/png,image/jpeg,image/webp" class="form-control form-control-sm w-auto" required
                       aria-label="Photo" data-preview="photoPreview" data-max-bytes="1048576">
                <button class="btn btn-sm btn-primary" type="submit" data-loading-text="Uploading..."><i class="bi bi-upload me-1"></i>${empty user.photoUrl ? 'Upload photo' : 'Change photo'}</button>
            </form>
            <div class="form-text">JPG, PNG or WebP, up to 1 MB.</div>
            <c:if test="${not empty user.photoUrl}">
                <form method="post" action="<c:url value='/profile/photo/remove'/>" data-confirm="Remove your photo?"><sec:csrfInput/>
                    <button class="btn btn-sm btn-link text-danger" type="submit">Remove photo</button></form>
            </c:if>
        </div>
        <hr>
        <form:form modelAttribute="profileForm" action="${pageContext.request.contextPath}/profile" method="post">
            <form:errors path="" cssClass="alert alert-danger" element="div"/>
            <div class="row g-3">
                <ui:field path="email" label="Email" type="email" maxlength="120"/>
                <ui:field path="phone" label="Phone" type="tel" maxlength="20"/>
                <ui:field path="currentPassword" label="Current password" type="password" col="col-12" maxlength="72" help="Only needed to change the email address"/>
            </div>
            <div class="small text-secondary mt-2">
                <c:if test="${not empty user.email}">
                    <c:choose>
                        <c:when test="${user.emailVerified}"><span class="badge text-bg-success"><i class="bi bi-patch-check"></i> Email verified</span></c:when>
                        <c:otherwise><span class="badge text-bg-warning">Email not verified</span></c:otherwise>
                    </c:choose>
                </c:if>
                Last login: <c:out value="${empty user.lastLoginAt ? '-' : user.lastLoginAt.toString().replace('T', ' ').substring(0, 16)}"/>. The office changes names and roles.
            </div>
            <div class="d-flex flex-wrap gap-2 mt-3">
                <button class="btn btn-primary" type="submit"><i class="bi bi-check2 me-1"></i>Save</button>
                <a class="btn btn-outline-primary" href="<c:url value='/profile/password'/>"><i class="bi bi-key me-1"></i>Change password</a>
                <c:if test="${not empty user.email and not user.emailVerified}">
                    <a class="btn btn-outline-primary" href="<c:url value='/profile/verify-email'/>"><i class="bi bi-envelope-check me-1"></i>Verify email</a>
                </c:if>
            </div>
        </form:form>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
