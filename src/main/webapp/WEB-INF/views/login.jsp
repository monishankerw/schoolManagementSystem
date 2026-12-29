<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<!DOCTYPE html>
<html lang="en" data-bs-theme="light" data-place="${terms}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Sign in | <c:out value="${not empty school and not school.platform ? school.name : productName}"/></title>
    <link rel="icon" href="<c:url value='${branding.faviconUrl}'/>">
    <script src="<c:url value='/js/theme.js'/>"></script>
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css"
          integrity="sha384-QWTKZyjpPEjISv5WaRU9OFeRpok6YctnYmDr5pNlyT2bRjXh0JMhjY6hW+ALEwIH" crossorigin="anonymous">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css"
          integrity="sha384-XGjxtQfXaH2tnPFa9x+ruJTuLE3Aa6LhHSWRr1XeTyhezb4abCG4ccI5AkVDxqC+" crossorigin="anonymous">
    <link rel="stylesheet" href="<c:url value='/css/app.css'/>">
    <style id="ssTheme">${branding.themeCss}</style>
</head>
<body>
<div class="ss-login">
    <section class="ss-login-art ss-bg" data-bg-images="<c:out value='${branding.loginBackgroundsJson}'/>"
             data-bg-interval="${branding.rotationSeconds}" data-bg-base="${pageContext.request.contextPath}">
        <div class="ss-bg-layer is-visible" style="background-image:url('<c:url value='${branding.firstLoginBackground}'/>')"></div>
        <div class="d-flex align-items-center gap-3">
            <img src="<c:url value='${branding.logoUrl}'/>" alt="" width="48" height="48">
            <span class="fs-4 fw-bold"><c:out value="${empty schoolName ? productName : schoolName}"/></span>
        </div>
        <div>
            <h1>School, college or coaching:<br>all in one place.</h1>
            <p class="lead text-white-50 mb-4">Admissions, attendance, fees, examinations, library, transport and payroll &mdash;
                built for India.</p>
            <div class="d-flex flex-wrap gap-4 small">
                <span><i class="bi bi-shield-lock me-1"></i>Role-based access</span>
                <span><i class="bi bi-receipt me-1"></i>Instant fee receipts</span>
                <span><i class="bi bi-graph-up me-1"></i>Live analytics</span>
            </div>
        </div>
        <div class="small text-white-50">Secure sign-in &middot; Sessions expire after 30 minutes of inactivity</div>
    </section>
    <section class="ss-login-form">
        <div class="ss-login-card">
            <div class="text-center mb-4">
                <img src="<c:url value='${branding.logoUrl}'/>" alt="" width="56" height="56" class="mb-3 d-lg-none">
                <h2 class="fw-bold mb-1">Welcome back</h2>
                <p class="text-secondary"><c:choose>
                    <c:when test="${not empty schoolName}">Sign in to <strong><c:out value="${schoolName}"/></strong></c:when>
                    <c:when test="${platformChosen}">Administrator sign-in</c:when>
                    <c:otherwise>Sign in to your account</c:otherwise>
                </c:choose></p>
            </div>
            <c:if test="${param.error != null}">
                <div class="alert alert-danger d-flex align-items-center" role="alert" data-old-message>
                    <i class="bi bi-exclamation-triangle me-2"></i>Wrong username or password, or the account is disabled or locked.
                </div>
            </c:if>
            <c:if test="${setupRequired}">
                <div class="alert alert-warning" role="status">
                    <i class="bi bi-tools me-2"></i><strong>First run:</strong> no accounts exist yet.
                    <a href="<c:url value='/setup'/>" class="alert-link">Create the first owner</a>.
                </div>
            </c:if>
            <c:if test="${superAdminMissing}">
                <div class="alert alert-warning" role="alert"><i class="bi bi-exclamation-triangle me-2"></i>The Administrator account does not exist yet. <a href="<c:url value='/setup/admin'/>" class="alert-link">Create the administrator account</a>.</div>
            </c:if>
            <c:if test="${param.paused != null}">
                <div class="alert alert-warning" role="alert"><i class="bi bi-pause-circle me-2"></i>Access is paused. Please contact the office.</div>
            </c:if>
            <c:if test="${param.chooseSchool != null}">
                <div class="alert alert-info" role="status">${param.unknown != null ? "We could not find that school. Check the spelling, or ask the office." : "Which school do you belong to?"}</div>
                <form method="get" action="<c:url value='${nextPage}'/>" class="input-group mb-3">
                    <input type="text" name="school" class="form-control" maxlength="150" placeholder="Full name of your school" aria-label="Full name of your school" required autofocus>
                    <button class="btn btn-outline-primary">Continue</button>
                </form>
            </c:if>
            <c:if test="${param.setup != null}">
                <div class="alert alert-success" role="status"><i class="bi bi-check-circle me-2"></i>Account created. Sign in to continue.</div>
            </c:if>
            <c:if test="${param.trialEnded != null}">
                <div class="alert alert-warning" role="alert"><i class="bi bi-lock me-2"></i>The free trial has ended.
                    Please ask the school office to activate a subscription.</div>
            </c:if>
            <c:if test="${param.reset != null}">
                <div class="alert alert-success" role="status"><i class="bi bi-check-circle me-2"></i>Your password has been changed. Sign in with the new password.</div>
            </c:if>
            <c:if test="${param.requested != null}">
                <div class="alert alert-success" role="status"><i class="bi bi-check-circle me-2"></i>Your request was sent. You can sign in with your username and password after the office approves it.</div>
            </c:if>
            <c:if test="${param.registered != null}">
                <div class="alert alert-success" role="status"><i class="bi bi-check-circle me-2"></i>Your account has been created. You can sign in now.</div>
            </c:if>
            <c:if test="${param.logout != null}">
                <div class="alert alert-success" role="status"><i class="bi bi-check-circle me-2"></i>You have been signed out.</div>
            </c:if>
            <c:if test="${param.expired != null}">
                <div class="alert alert-warning" role="status">Your session expired. Please sign in again.</div>
            </c:if>
            <div class="alert alert-danger" role="alert" id="loginError" hidden></div>
            <form method="post" action="<c:url value='/login'/>" id="loginForm" data-api="<c:url value='/api/auth/session'/>"
                  data-expired="<c:url value='/login?expired'/>" data-csrf-header="${_csrf.headerName}" data-csrf-name="${_csrf.parameterName}" novalidate>
                <sec:csrfInput/>
                <c:if test="${not askSchool and not empty schoolCode}"><input type="hidden" name="school" value="<c:out value='${schoolCode}'/>"></c:if>
                <div class="mb-3">
                    <label for="username" class="form-label">Username</label>
                    <div class="input-group">
                        <span class="input-group-text"><i class="bi bi-person"></i></span>
                        <input type="text" id="username" name="username" class="form-control" required autofocus
                               autocomplete="username" maxlength="60">
                    </div>
                </div>
                <div class="mb-4">
                    <label for="password" class="form-label">Password</label>
                    <div class="input-group">
                        <span class="input-group-text"><i class="bi bi-lock"></i></span>
                        <input type="password" id="password" name="password" class="form-control" required
                               autocomplete="current-password" maxlength="72">
                    </div>
                </div>
                <button type="submit" class="btn btn-primary w-100 py-2 fw-semibold" data-loading-text="Signing in...">
                    Sign in <i class="bi bi-arrow-right ms-1"></i>
                </button>
            </form>
            <c:if test="${otpEnabled}">
                <a class="btn btn-outline-primary w-100 mt-3" href="<c:url value='/login/otp'/>"><i class="bi bi-envelope-at me-1"></i>Sign in with an email code</a>
            </c:if>
            <c:choose>
                <c:when test="${platformChosen}"></c:when>
                <c:when test="${registrationEnabled}">
                    <p class="text-center small mt-4 mb-1">Parent or student without a login?
                        <a href="<c:url value='/register'/>" class="fw-semibold">Create your account</a></p>
                </c:when>
                <c:when test="${requestsEnabled and not setupRequired}">
                    <p class="text-center small mt-4 mb-1">No login yet?
                        <a href="<c:url value='/register/request'/>" class="fw-semibold">Register</a> and the office will approve it.</p>
                </c:when>
                <c:otherwise>
                    <p class="text-center small mt-4 mb-1">No login yet? Ask the office. The owner creates every account.</p>
                </c:otherwise>
            </c:choose>
            <c:if test="${ownersEnabled and not platformChosen}">
                <p class="text-center small mb-2">New school, college or coaching centre?
                    <a href="<c:url value='/register/school'/>" class="fw-semibold">Create owner account</a></p>
            </c:if>
            <p class="text-center small mb-0"><a href="<c:url value='/forgot-password'/>">Forgot your password?</a>
                &middot; <a href="<c:url value='/guide/getting-started.pdf'/>" target="_blank" rel="noopener"><i class="bi bi-file-earmark-pdf"></i> How to sign in (PDF)</a></p>
            <p class="text-center small mt-1 mb-0"><a href="<c:url value='/guide/about.pdf'/>" target="_blank" rel="noopener"><i class="bi bi-file-earmark-pdf"></i> About this system (PDF)</a></p>
        </div>
    </section>
</div>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-YvpcrYf0tY3lHB60NNkmXc5s9fDVZLESaAA55NDzOxhy9GkcIdslK1eN7N6jIeHz" crossorigin="anonymous"></script>
<script src="<c:url value='/js/login.js'/>"></script>
<script src="<c:url value='/js/app.js'/>"></script>
</body>
</html>
