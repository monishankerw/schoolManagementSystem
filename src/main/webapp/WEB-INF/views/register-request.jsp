<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<!DOCTYPE html>
<html lang="en" data-bs-theme="light" data-place="${terms}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Register | <c:out value="${not empty school and not school.platform ? school.name : productName}"/></title>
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
            <h1>Ask for your<br>account.</h1>
            <p class="lead text-white-50 mb-4">For students, parents and staff.</p>
            <ul class="list-unstyled small text-white-50">
                <li class="mb-2"><i class="bi bi-1-circle me-2"></i>Fill in your details and choose a username and password.</li>
                <li class="mb-2"><i class="bi bi-2-circle me-2"></i>The office checks and approves your request.</li>
                <li><i class="bi bi-3-circle me-2"></i>Then sign in with your username and password.</li>
            </ul>
        </div>
        <div class="small text-white-50">Students and parents: the admission number is on the fee receipt.</div>
    </section>
    <section class="ss-login-form">
        <div class="ss-login-card" style="max-width:460px">
            <div class="text-center mb-4">
                <h2 class="fw-bold mb-1">Register</h2>
                <p class="text-secondary">The office approves every account</p>
            </div>
            <c:if test="${not empty requestError}">
                <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-triangle me-2"></i><c:out value="${requestError}"/></div>
            </c:if>
            <form:form modelAttribute="requestForm" action="${pageContext.request.contextPath}/register/request" method="post" novalidate="novalidate">
                <div class="mb-3">
                    <span class="form-label d-block required">I am a</span>
                    <div class="btn-group w-100" role="group" aria-label="Account type">
                        <form:radiobutton path="personType" value="STUDENT" id="typeSTUDENT" cssClass="btn-check" data-sync="personTypeValue"/>
                        <label class="btn btn-outline-primary" for="typeSTUDENT"><i class="bi bi-mortarboard me-1"></i>Student</label>
                        <form:radiobutton path="personType" value="PARENT" id="typePARENT" cssClass="btn-check" data-sync="personTypeValue"/>
                        <label class="btn btn-outline-primary" for="typePARENT"><i class="bi bi-people me-1"></i>Parent</label>
                        <form:radiobutton path="personType" value="EMPLOYEE" id="typeEMPLOYEE" cssClass="btn-check" data-sync="personTypeValue"/>
                        <label class="btn btn-outline-primary" for="typeEMPLOYEE"><i class="bi bi-briefcase me-1"></i>Employee</label>
                    </div>
                    <form:errors path="personType" cssClass="invalid-feedback d-block" element="div"/>
                    <input type="hidden" id="personTypeValue" value="${requestForm.personType}">
                </div>
                <div class="row g-3">
                    <ui:field path="firstName" label="First name" required="true" col="col-md-6" maxlength="60"/>
                    <ui:field path="lastName" label="Last name" col="col-md-6" maxlength="60"/>
                    <ui:field path="phone" label="Mobile" type="tel" required="true" col="col-md-6" maxlength="10"/>
                    <ui:field path="email" label="Email" type="email" col="col-md-6" maxlength="120"/>
                    <div class="col-md-6" data-show-when="personTypeValue=STUDENT|PARENT">
                        <form:label path="admissionNo" cssClass="form-label required">Admission number</form:label>
                        <form:input path="admissionNo" type="text" cssClass="form-control" cssErrorClass="form-control is-invalid" maxlength="30"/>
                        <form:errors path="admissionNo" cssClass="invalid-feedback d-block" element="div"/>
                        <form:errors path="admissionNoGiven" cssClass="invalid-feedback d-block" element="div"/>
                    </div>
                    <div class="col-md-6" data-show-when="personTypeValue=STUDENT">
                        <form:label path="dateOfBirth" cssClass="form-label required">Date of birth</form:label>
                        <form:input path="dateOfBirth" type="date" cssClass="form-control" cssErrorClass="form-control is-invalid"/>
                        <form:errors path="dateOfBirth" cssClass="invalid-feedback d-block" element="div"/>
                        <form:errors path="dateOfBirthGiven" cssClass="invalid-feedback d-block" element="div"/>
                    </div>
                    <div class="col-md-6" data-show-when="personTypeValue=EMPLOYEE">
                        <form:label path="designation" cssClass="form-label required">Your job</form:label>
                        <form:input path="designation" type="text" cssClass="form-control" cssErrorClass="form-control is-invalid" maxlength="80" placeholder="Teacher, Clerk..."/>
                        <form:errors path="designation" cssClass="invalid-feedback d-block" element="div"/>
                        <form:errors path="designationGiven" cssClass="invalid-feedback d-block" element="div"/>
                    </div>
                    <div class="col-md-6" data-show-when="personTypeValue=EMPLOYEE">
                        <form:label path="gender" cssClass="form-label required">Gender</form:label>
                        <form:select path="gender" cssClass="form-select" cssErrorClass="form-select is-invalid">
                            <form:option value="" label="Select"/>
                            <form:options items="${genders}"/>
                        </form:select>
                        <form:errors path="genderGiven" cssClass="invalid-feedback d-block" element="div"/>
                    </div>
                    <ui:field path="username" label="Choose a username" required="true" col="col-12" maxlength="60"/>
                    <ui:field path="password" label="Password" type="password" required="true" col="col-md-6"
                              help="8+ characters, letters and digits" maxlength="72"/>
                    <ui:field path="confirmPassword" label="Re-enter password" type="password" required="true" col="col-md-6" maxlength="72"/>
                    <div class="col-12 mt-0">
                        <form:errors path="passwordStrong" cssClass="invalid-feedback d-block" element="div"/>
                        <form:errors path="passwordConfirmed" cssClass="invalid-feedback d-block" element="div"/>
                    </div>
                </div>
                <button type="submit" class="btn btn-primary w-100 py-2 fw-semibold mt-3" data-loading-text="Sending...">
                    Send request <i class="bi bi-arrow-right ms-1"></i>
                </button>
            </form:form>
            <p class="text-center small mt-4 mb-0">Already have an account? <a href="<c:url value='/login'/>" class="fw-semibold">Sign in</a></p>
        </div>
    </section>
</div>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-YvpcrYf0tY3lHB60NNkmXc5s9fDVZLESaAA55NDzOxhy9GkcIdslK1eN7N6jIeHz" crossorigin="anonymous"></script>
<script src="<c:url value='/js/app.js'/>"></script>
</body>
</html>
