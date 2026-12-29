<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<!DOCTYPE html>
<html lang="en" data-bs-theme="light" data-place="${terms}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Forgot password | <c:out value="${not empty school and not school.platform ? school.name : productName}"/></title>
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
    <div class="card" style="max-width:460px;width:100%">
        <div class="card-body p-4">
            <div class="text-center mb-4">
                <img src="<c:url value='${branding.logoUrl}'/>" alt="" width="56" height="56" class="mb-3">
                <h2 class="fw-bold mb-1">Forgot password</h2>
                <p class="text-secondary mb-0">We'll email you a link to choose a new password.</p>
            </div>
            <c:choose>
                <c:when test="${sent}">
                    <div class="alert alert-success" role="status"><i class="bi bi-envelope-check me-2"></i>If an account with an email address
                        matches, a reset link is on its way. It expires in 30 minutes.</div>
                </c:when>
                <c:otherwise>
                    <c:if test="${not empty error}"><div class="alert alert-danger" role="alert"><c:out value="${error}"/></div></c:if>
                    <form method="post" action="<c:url value='/forgot-password'/>">
                        <sec:csrfInput/>
                        <label class="form-label" for="usernameOrEmail">Username or email</label>
                        <input type="text" id="usernameOrEmail" name="usernameOrEmail" class="form-control" required maxlength="150" autofocus autocomplete="username">
                        <button class="btn btn-primary w-100 mt-3 py-2" type="submit" data-loading-text="Sending...">Send reset link</button>
                    </form>
                    <p class="small text-secondary mt-3 mb-0">No email address on your account? Contact the office.</p>
                </c:otherwise>
            </c:choose>
            <p class="text-center small mt-4 mb-0"><a href="<c:url value='/login'/>">Back to sign in</a></p>
        </div>
    </div>
</div>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-YvpcrYf0tY3lHB60NNkmXc5s9fDVZLESaAA55NDzOxhy9GkcIdslK1eN7N6jIeHz" crossorigin="anonymous"></script>
<script src="<c:url value='/js/app.js'/>"></script>
</body>
</html>
