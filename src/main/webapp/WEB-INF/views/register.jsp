<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<!DOCTYPE html>
<html lang="en" data-bs-theme="light" data-place="${terms}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Create account | <c:out value="${not empty school and not school.platform ? school.name : productName}"/></title>
    <link rel="icon" href="<c:url value='${branding.faviconUrl}'/>">
    <script src="<c:url value='/js/theme.js'/>"></script>
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css"
          integrity="sha384-QWTKZyjpPEjISv5WaRU9OFeRpok6YctnYmDr5pNlyT2bRjXh0JMhjY6hW+ALEwIH" crossorigin="anonymous">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css"
          integrity="sha384-XGjxtQfXaH2tnPFa9x+ruJTuLE3Aa6LhHSWRr1XeTyhezb4abCG4ccI5AkVDxqC+" crossorigin="anonymous">
    <link rel="stylesheet" href="<c:url value='/css/app.css'/>">
    <style id="ssTheme">${branding.themeCss}</style>
</head><body>
<div class="ss-login">
    <section class="ss-login-art ss-bg" data-bg-images="<c:out value='${branding.loginBackgroundsJson}'/>"
             data-bg-interval="${branding.rotationSeconds}" data-bg-base="${pageContext.request.contextPath}">
        <div class="ss-bg-layer is-visible" style="background-image:url('<c:url value='${branding.firstLoginBackground}'/>')"></div>
        <div class="d-flex align-items-center gap-3">
            <img src="<c:url value='${branding.logoUrl}'/>" alt="" width="48" height="48">
            <span class="fs-4 fw-bold"><c:out value="${productName}"/></span>
        </div>
        <div>
            <h1>Stay connected with<br>your child's ${terms.label.toLowerCase()}.</h1>
            <p class="lead text-white-50 mb-4">Attendance, results, report cards, fee receipts, timetable and notices &mdash; in one place.</p>
            <ul class="list-unstyled small text-white-50">
                <li class="mb-2"><i class="bi bi-1-circle me-2"></i>Keep the admission number handy (it is on the fee receipt).</li>
                <li class="mb-2"><i class="bi bi-2-circle me-2"></i>Parents verify with the mobile number registered with the office.</li>
                <li><i class="bi bi-3-circle me-2"></i>Students verify with their date of birth.</li>
            </ul>
        </div>
        <div class="small text-white-50">Staff accounts are created by the owner.</div>
    </section>
    <section class="ss-login-form">
        <div class="ss-login-card" style="max-width:460px">
            <div class="text-center mb-4">
                <h2 class="fw-bold mb-1">Create your account</h2>
                <p class="text-secondary">For parents and students</p>
            </div>
            <c:choose>
                <c:when test="${not registrationEnabled}">
                    <div class="alert alert-info">Online registration is currently closed. Please contact the office for a login.</div>
                </c:when>
                <c:otherwise>
                    <c:if test="${not empty registrationError}">
                        <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-triangle me-2"></i><c:out value="${registrationError}"/></div>
                    </c:if>
                    <form:form modelAttribute="registrationForm" action="${pageContext.request.contextPath}/register" method="post" novalidate="novalidate">
                        <div class="mb-3">
                            <span class="form-label d-block required">I am a</span>
                            <div class="btn-group w-100" role="group" aria-label="Account type">
                                <form:radiobutton path="accountType" value="PARENT" id="typeParent" cssClass="btn-check" data-sync="accountTypeValue"/>
                                <label class="btn btn-outline-primary" for="typeParent"><i class="bi bi-people me-1"></i>Parent</label>
                                <form:radiobutton path="accountType" value="STUDENT" id="typeStudent" cssClass="btn-check" data-sync="accountTypeValue"/>
                                <label class="btn btn-outline-primary" for="typeStudent"><i class="bi bi-mortarboard me-1"></i>Student</label>
                            </div>
                            <input type="hidden" id="accountTypeValue" value="${registrationForm.accountType}">
                        </div>
                        <div class="row g-3">
                            <ui:field path="admissionNo" label="Admission number" required="true" col="col-12" placeholder="ADM202600001" maxlength="30"/>
                            <div class="col-12" data-show-when="accountTypeValue=PARENT">
                                <form:label path="parentPhone" cssClass="form-label required">Registered mobile number</form:label>
                                <form:input path="parentPhone" type="tel" cssClass="form-control" cssErrorClass="form-control is-invalid" maxlength="10" autocomplete="tel"/>
                                <form:errors path="parentPhone" cssClass="invalid-feedback d-block" element="div"/>
                            </div>
                            <div class="col-12" data-show-when="accountTypeValue=STUDENT">
                                <form:label path="dateOfBirth" cssClass="form-label required">Date of birth</form:label>
                                <form:input path="dateOfBirth" type="date" cssClass="form-control" cssErrorClass="form-control is-invalid"/>
                                <form:errors path="dateOfBirth" cssClass="invalid-feedback d-block" element="div"/>
                            </div>
                            <div class="col-12"><form:errors path="verificationProvided" cssClass="invalid-feedback d-block" element="div"/></div>
                            <ui:field path="username" label="Choose a username" required="true" col="col-12" maxlength="60"/>
                            <ui:field path="email" label="Email (optional)" type="email" col="col-12" maxlength="120"/>
                            <ui:field path="password" label="Password" type="password" required="true" col="col-md-6"
                                      help="8+ characters, letters and digits" maxlength="72"/>
                            <ui:field path="confirmPassword" label="Confirm password" type="password" required="true" col="col-md-6" maxlength="72"/>
                            <div class="col-12"><form:errors path="passwordConfirmed" cssClass="invalid-feedback d-block" element="div"/></div>
                        </div>
                        <button type="submit" class="btn btn-primary w-100 py-2 fw-semibold mt-3" data-loading-text="Creating account...">
                            Create account <i class="bi bi-arrow-right ms-1"></i>
                        </button>
                    </form:form>
                </c:otherwise>
            </c:choose>
            <p class="text-center small mt-4 mb-0">Already have an account? <a href="<c:url value='/login'/>" class="fw-semibold">Sign in</a></p>
        </div>
    </section>
</div>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-YvpcrYf0tY3lHB60NNkmXc5s9fDVZLESaAA55NDzOxhy9GkcIdslK1eN7N6jIeHz" crossorigin="anonymous"></script>
<script src="<c:url value='/js/app.js'/>"></script>
</body>
</html>
