<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<!DOCTYPE html>
<html lang="en" data-bs-theme="light" data-place="${terms}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reset password | <c:out value="${not empty school and not school.platform ? school.name : productName}"/></title>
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
                <h2 class="fw-bold mb-1">${activation ? 'Welcome! Choose your password' : 'Choose a new password'}</h2>
            </div>
            <c:choose>
                <c:when test="${not valid}">
                    <div class="alert alert-warning" role="alert">This link is invalid, already used or expired.</div>
                    <a class="btn btn-primary w-100" href="<c:url value='/forgot-password'/>">Request a new link</a>
                </c:when>
                <c:otherwise>
                    <c:if test="${not empty error}"><div class="alert alert-danger" role="alert"><c:out value="${error}"/></div></c:if>
                    <form method="post" action="<c:url value='/reset-password'/>">
                        <sec:csrfInput/>
                        <input type="hidden" name="token" value="<c:out value='${token}'/>">
                        <div class="mb-3"><label class="form-label" for="newPassword">New password</label>
                            <input type="password" id="newPassword" name="newPassword" class="form-control" required minlength="8" maxlength="72" autocomplete="new-password">
                            <div class="form-text">8+ characters, letters and digits</div></div>
                        <div class="mb-3"><label class="form-label" for="confirmPassword">Confirm new password</label>
                            <input type="password" id="confirmPassword" name="confirmPassword" class="form-control" required maxlength="72" autocomplete="new-password"></div>
                        <button class="btn btn-primary w-100 py-2" type="submit">Save password</button>
                    </form>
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
