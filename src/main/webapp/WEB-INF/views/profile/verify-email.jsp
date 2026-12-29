<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Verify your email"/>
<c:set var="activeMenu" value="profile"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card mx-auto" style="max-width:520px">
    <div class="card-body p-4">
        <h5 class="mb-1"><i class="bi bi-envelope-check me-2"></i>Verify your email</h5>
        <p class="text-secondary">We need to check that <strong><c:out value="${email}"/></strong> is yours. It is used when you forget your password.</p>
        <c:choose>
            <c:when test="${not canSend}">
                <div class="alert alert-info mb-3">The office has not set up email sending yet, so no code can be sent.</div>
            </c:when>
            <c:otherwise>
                <c:if test="${codeSent}">
                    <form method="post" action="<c:url value='/profile/email/verify'/>" class="mb-3">
                        <sec:csrfInput/>
                        <label class="form-label" for="code">6-digit code</label>
                        <div class="d-flex gap-2">
                            <input type="text" id="code" name="code" class="form-control" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required autofocus autocomplete="one-time-code">
                            <button class="btn btn-primary" type="submit">Verify</button>
                        </div>
                    </form>
                </c:if>
                <form method="post" action="<c:url value='/profile/email/send-code'/>" class="mb-3">
                    <sec:csrfInput/>
                    <button class="btn ${codeSent ? 'btn-outline-primary btn-sm' : 'btn-primary w-100'}" type="submit" data-loading-text="Sending...">${codeSent ? 'Send a new code' : 'Send code to my email'}</button>
                </form>
            </c:otherwise>
        </c:choose>
        <a href="<c:url value='/'/>">Not now</a>
        <p class="small text-secondary mt-3 mb-0">Wrong address? Ask the office to correct it.</p>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
