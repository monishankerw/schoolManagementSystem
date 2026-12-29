<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<!DOCTYPE html>
<html lang="en" data-bs-theme="light" data-place="${terms}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>First-time setup | <c:out value="${not empty school and not school.platform ? school.name : productName}"/></title>
    <link rel="icon" href="<c:url value='${branding.faviconUrl}'/>">
    <script src="<c:url value='/js/theme.js'/>"></script>
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css"
          integrity="sha384-QWTKZyjpPEjISv5WaRU9OFeRpok6YctnYmDr5pNlyT2bRjXh0JMhjY6hW+ALEwIH" crossorigin="anonymous">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css"
          integrity="sha384-XGjxtQfXaH2tnPFa9x+ruJTuLE3Aa6LhHSWRr1XeTyhezb4abCG4ccI5AkVDxqC+" crossorigin="anonymous">
    <link rel="stylesheet" href="<c:url value='/css/app.css'/>">
    <style id="ssTheme">${branding.themeCss}</style>
</head><body>
<div class="d-flex align-items-center justify-content-center p-3" style="min-height:100vh">
    <div class="card" style="max-width:520px;width:100%">
        <div class="card-body p-4">
            <div class="text-center mb-4">
                <img src="<c:url value='${branding.logoUrl}'/>" alt="" width="56" height="56" class="mb-3">
                <h2 class="fw-bold mb-1">First-time setup</h2>
                <p class="text-secondary mb-0"><c:choose>
                    <c:when test="${kind == 'SUPER_ADMIN'}">Create the administrator account. The Administrator adds and manages schools, colleges and coaching centres.</c:when>
                    <c:otherwise>Create the first owner account for <c:out value="${school.name}"/>.</c:otherwise>
                </c:choose></p>
            </div>
            <c:if test="${not empty setupError}">
                <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-triangle me-2"></i><c:out value="${setupError}"/></div>
            </c:if>
            <c:choose>
                <c:when test="${not allowed}">
                    <div class="alert alert-warning mb-0">For safety, open this page on the computer that runs the application, or set
                        <code>${kind.emailVariable}</code> on the server to your email address.</div>
                </c:when>
                <c:otherwise>
                    <form:form modelAttribute="accountForm" action="${pageContext.request.contextPath}${setupPath}" method="post" novalidate="novalidate">
                        <div class="row g-3">
                            <ui:field path="fullName" label="Full name" required="true" col="col-12" maxlength="120"/>
                            <ui:field path="username" label="Username" required="true" col="col-md-6" maxlength="60"/>
                            <ui:field path="email" label="Email" type="email" required="true" col="col-md-6" maxlength="120"/>
                            <ui:field path="password" label="Password" type="password" required="true" col="col-md-6"
                                      help="8+ characters, letters and digits" maxlength="72"/>
                            <ui:field path="confirmPassword" label="Re-enter password" type="password" required="true" col="col-md-6" maxlength="72"/>
                            <div class="col-12 mt-0"><form:errors path="passwordConfirmed" cssClass="invalid-feedback d-block" element="div"/></div>
                        </div>
                        <button type="submit" class="btn btn-primary w-100 py-2 fw-semibold mt-3" data-loading-text="Sending code...">
                            Continue <i class="bi bi-arrow-right ms-1"></i>
                        </button>
                        <p class="small text-secondary text-center mt-2 mb-0">Next: enter the 6-digit code sent to your email.</p>
                    </form:form>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</div>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-YvpcrYf0tY3lHB60NNkmXc5s9fDVZLESaAA55NDzOxhy9GkcIdslK1eN7N6jIeHz" crossorigin="anonymous"></script>
<script src="<c:url value='/js/app.js'/>"></script>
</body>
</html>
