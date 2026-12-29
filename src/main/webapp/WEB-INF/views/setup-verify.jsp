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
                <h2 class="fw-bold mb-1">Verify your email</h2>
                <p class="text-secondary mb-0">Last step to create the ${kind.label} account.</p>
            </div>
            <c:if test="${not empty setupError}">
                <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-triangle me-2"></i><c:out value="${setupError}"/></div>
            </c:if>
            <c:choose>
                <c:when test="${pending.emailed}">
                    <div class="alert ${codeSent ? 'alert-success' : 'alert-info'}"><i class="bi bi-envelope-check me-1"></i>${codeSent ? 'A new code' : 'A 6-digit code'} was sent to
                        <strong><c:out value="${pending.email}"/></strong>. It works for ${minutes} minutes.</div>
                </c:when>
                <c:otherwise>
                    <div class="alert alert-warning"><i class="bi bi-info-circle me-1"></i>Email sending is not set up yet, so nothing was sent to
                        <strong><c:out value="${pending.email}"/></strong>. ${codeSent ? 'A new code' : 'The code'} is in the application's log (the <strong>Run</strong> window in IntelliJ).</div>
                </c:otherwise>
            </c:choose>
            <form method="post" action="<c:url value='${setupPath}/verify'/>">
                <sec:csrfInput/>
                <label class="form-label" for="code">6-digit code</label>
                <input type="text" id="code" name="code" class="form-control form-control-lg text-center" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required autofocus autocomplete="one-time-code">
                <button type="submit" class="btn btn-primary w-100 py-2 fw-semibold mt-3" data-loading-text="Creating..."><i class="bi bi-shield-check me-1"></i>Verify and create account</button>
            </form>
            <div class="d-flex justify-content-between align-items-center mt-3">
                <a href="<c:url value='${setupPath}'/>" class="small">Change the details</a>
                <form method="post" action="<c:url value='${setupPath}/resend'/>">
                    <sec:csrfInput/>
                    <button type="submit" class="btn btn-sm btn-outline-primary">Send a new code</button>
                </form>
            </div>
        </div>
    </div>
</div>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-YvpcrYf0tY3lHB60NNkmXc5s9fDVZLESaAA55NDzOxhy9GkcIdslK1eN7N6jIeHz" crossorigin="anonymous"></script>
<script src="<c:url value='/js/app.js'/>"></script>
</body>
</html>
