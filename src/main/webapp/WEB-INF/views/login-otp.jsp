<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<!DOCTYPE html>
<html lang="en" data-bs-theme="light" data-place="${terms}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Sign in with a code | <c:out value="${not empty school and not school.platform ? school.name : productName}"/></title>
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
                <h2 class="fw-bold mb-1">Sign in with a code</h2>
                <p class="text-secondary mb-0"><c:choose>
                    <c:when test="${not empty email}">Enter the 6-digit code we sent to <strong><c:out value="${email}"/></strong>.</c:when>
                    <c:otherwise>We email a 6-digit code to the address of your account.</c:otherwise>
                </c:choose></p>
            </div>
            <c:if test="${not empty error}"><div class="alert alert-danger" role="alert"><c:out value="${error}"/></div></c:if>
            <c:choose>
                <c:when test="${not empty email}">
                    <c:if test="${param.error != null}"><div class="alert alert-danger" role="alert">Wrong or expired code. After 5 wrong codes you need a new one.</div></c:if>
                    <c:if test="${param.wait != null}"><div class="alert alert-danger" role="alert">Too many attempts. Please wait a few minutes.</div></c:if>
                    <c:if test="${sent}"><div class="alert alert-success" role="status">If this address belongs to an account, a code is on its way. It is valid for ${minutes} minutes.</div></c:if>
                    <form method="post" action="<c:url value='/login/otp/verify'/>">
                        <sec:csrfInput/>
                        <div class="mb-3"><label class="form-label" for="code">Code</label>
                            <input type="text" id="code" name="code" class="form-control form-control-lg text-center" inputmode="numeric" pattern="[0-9]{6}"
                                   maxlength="6" autocomplete="one-time-code" required autofocus style="letter-spacing:.5em"></div>
                        <button class="btn btn-primary w-100 py-2" type="submit" data-loading-text="Checking...">Sign in</button>
                    </form>
                    <form method="post" action="<c:url value='/login/otp'/>" class="text-center mt-3">
                        <sec:csrfInput/>
                        <button class="btn btn-link btn-sm" type="submit" data-countdown="${sent ? resendSeconds : 0}">Send a new code</button>
                        <a class="btn btn-link btn-sm" href="<c:url value='/login/otp'/>">Use another address</a>
                    </form>
                </c:when>
                <c:when test="${not canSend}">
                    <div class="alert alert-warning" role="alert">Email is not set up here, so no code can be sent. Sign in with your password.</div>
                </c:when>
                <c:otherwise>
                    <form method="post" action="<c:url value='/login/otp'/>">
                        <sec:csrfInput/>
                        <div class="mb-3"><label class="form-label" for="email">Email address</label>
                            <input type="email" id="email" name="email" class="form-control" required maxlength="120" autocomplete="email" autofocus></div>
                        <button class="btn btn-primary w-100 py-2" type="submit" data-loading-text="Sending...">Send code</button>
                    </form>
                </c:otherwise>
            </c:choose>
            <p class="text-center small mt-4 mb-0"><a href="<c:url value='/login'/>">Sign in with your password</a></p>
        </div>
    </div>
</div>
<script src="<c:url value='/js/app.js'/>"></script>
</body>
</html>
