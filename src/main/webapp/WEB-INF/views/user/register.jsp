<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Register"/>
<c:set var="activeMenu" value="users"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<c:if test="${not empty createdAccounts}">
    <div class="alert alert-warning">
        <h6 class="alert-heading"><i class="bi bi-key me-1"></i>Login details (shown only once)</h6>
        <c:forEach var="a" items="${createdAccounts}">
            <div><ui:signInAt code="${school.code}"/> &mdash; username <strong><c:out value="${a.key}"/></strong> &mdash;
                <c:choose>
                    <c:when test="${not empty a.value}">password <code><c:out value="${a.value}"/></code></c:when>
                    <c:otherwise>with the password you entered</c:otherwise>
                </c:choose></div>
        </c:forEach>
        <ui:loginMail/>
    </div>
</c:if>
<ul class="nav nav-tabs mb-3">
    <li class="nav-item"><a class="nav-link ${type == 'STUDENT' ? 'active' : ''}" href="<c:url value='/users/register?type=STUDENT'/>">Student</a></li>
    <li class="nav-item"><a class="nav-link ${type == 'PARENT' ? 'active' : ''}" href="<c:url value='/users/register?type=PARENT'/>">Parent</a></li>
    <li class="nav-item"><a class="nav-link ${type == 'TEACHER' ? 'active' : ''}" href="<c:url value='/users/register?type=TEACHER'/>">${terms.teacher}</a></li>
    <li class="nav-item"><a class="nav-link ${type == 'EMPLOYEE' ? 'active' : ''}" href="<c:url value='/users/register?type=EMPLOYEE'/>">Employee</a></li>
    <li class="nav-item"><a class="nav-link ${type == 'PRINCIPAL' ? 'active' : ''}" href="<c:url value='/users/register?type=PRINCIPAL'/>">${terms.head}</a></li>
    <li class="nav-item"><a class="nav-link ${type == 'OWNER' ? 'active' : ''}" href="<c:url value='/users/register?type=OWNER'/>">Owner</a></li>
</ul>
<form:form modelAttribute="registerForm" action="${pageContext.request.contextPath}/users/register/${type == 'TEACHER' ? 'employee' : fn:toLowerCase(type)}" method="post" novalidate="novalidate">
<div class="card">
    <div class="card-body">
        <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
        <c:choose>
        <c:when test="${type == 'STUDENT'}">
            <c:if test="${empty sections}">
                <div class="alert alert-info">Add a ${terms.section.toLowerCase()} to a ${terms.unit.toLowerCase()} first: <a href="<c:url value='/academics/classes'/>">${terms.units} &amp; ${terms.sections.toLowerCase()}</a>.</div>
            </c:if>
            <div class="row g-3">
                <ui:field path="firstName" label="First name" required="true" col="col-md-4" maxlength="60"/>
                <ui:field path="lastName" label="Last name" col="col-md-4" maxlength="60"/>
                <div class="col-md-4">
                    <form:label path="gender" cssClass="form-label required">Gender</form:label>
                    <form:select path="gender" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <form:options items="${genders}"/>
                    </form:select>
                    <form:errors path="gender" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="dateOfBirth" label="Date of birth" type="date" required="true" col="col-md-4"/>
                <div class="col-md-4">
                    <form:label path="sectionId" cssClass="form-label required">${terms.unit} &amp; ${terms.section.toLowerCase()}</form:label>
                    <form:select path="sectionId" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <c:forEach var="s" items="${sections}">
                            <form:option value="${s.id}"><c:out value="${s.displayName}"/></form:option>
                        </c:forEach>
                    </form:select>
                    <form:errors path="sectionId" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="admissionDate" label="Admission date" type="date" required="true" col="col-md-4"/>
                <ui:field path="admissionNo" label="Admission number" col="col-md-4" help="Leave blank to generate automatically" maxlength="30"/>
                <ui:field path="phone" label="Student mobile" type="tel" col="col-md-4" maxlength="10"/>
                <ui:field path="email" label="Student email" type="email" col="col-md-4" maxlength="120"/>
            </div>
            <div class="ss-form-section">Parent / guardian</div>
            <div class="row g-3">
                <ui:field path="fatherName" label="Father's name" col="col-md-4" maxlength="120"/>
                <ui:field path="motherName" label="Mother's name" col="col-md-4" maxlength="120"/>
                <ui:field path="guardianName" label="Guardian's name" col="col-md-4" maxlength="120"/>
                <ui:field path="parentPhone" label="Parent mobile" type="tel" required="true" col="col-md-4" maxlength="10"
                          help="Brothers and sisters with the same number share one parent"/>
                <ui:field path="parentEmail" label="Parent email" type="email" col="col-md-4" maxlength="120"/>
                <div class="col-md-4 d-flex align-items-center">
                    <div class="form-check form-switch">
                        <form:checkbox path="parentLogin" cssClass="form-check-input" id="parentLogin"/>
                        <label class="form-check-label" for="parentLogin">Create a parent login too</label>
                    </div>
                </div>
            </div>
        </c:when>
        <c:when test="${type == 'PARENT'}">
            <div class="row g-3">
                <ui:field path="childAdmissionNo" label="Child's admission number" required="true" col="col-md-4" maxlength="30"
                          help="The child must be admitted already"/>
                <ui:field path="parentPhone" label="Mobile" type="tel" required="true" col="col-md-4" maxlength="10"/>
                <ui:field path="parentEmail" label="Email" type="email" col="col-md-4" maxlength="120"/>
                <ui:field path="fatherName" label="Father's name" col="col-md-4" maxlength="120"/>
                <ui:field path="motherName" label="Mother's name" col="col-md-4" maxlength="120"/>
                <ui:field path="guardianName" label="Guardian's name" col="col-md-4" maxlength="120"/>
            </div>
        </c:when>
        <c:when test="${type == 'PRINCIPAL' || type == 'OWNER'}">
            <div class="row g-3">
                <ui:field path="fullName" label="Full name" required="true" col="col-md-6" maxlength="120"/>
                <ui:field path="email" label="Email" type="email" col="col-md-6" maxlength="120" help="Needed for &quot;Forgot your password?&quot;"/>
            </div>
            <c:if test="${type == 'OWNER'}"><p class="small text-secondary mt-3 mb-0">An owner can manage everything here, including all logins.</p></c:if>
        </c:when>
        <c:otherwise>
            <div class="row g-3">
                <ui:field path="firstName" label="First name" required="true" col="col-md-4" maxlength="60"/>
                <ui:field path="lastName" label="Last name" col="col-md-4" maxlength="60"/>
                <div class="col-md-4">
                    <form:label path="gender" cssClass="form-label required">Gender</form:label>
                    <form:select path="gender" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <form:options items="${genders}"/>
                    </form:select>
                    <form:errors path="gender" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="phone" label="Mobile" type="tel" required="true" col="col-md-4" maxlength="10"/>
                <ui:field path="email" label="Email" type="email" col="col-md-4" maxlength="120"/>
                <ui:field path="employeeCode" label="Employee code" col="col-md-4" help="Leave blank to generate automatically" maxlength="30"/>
                <ui:field path="designation" label="Designation" required="true" col="col-md-4" maxlength="80"/>
                <ui:field path="joiningDate" label="Joining date" type="date" required="true" col="col-md-4"/>
                <form:hidden path="employeeType"/>
                <c:if test="${type == 'EMPLOYEE'}">
                <div class="col-md-4">
                    <form:label path="loginRole" cssClass="form-label required">Login role</form:label>
                    <form:select path="loginRole" cssClass="form-select">
                        <form:option value="" label="Select"/>
                        <form:option value="ACCOUNTANT" label="Accountant"/>
                        <form:option value="LIBRARIAN" label="Librarian"/>
                        <form:option value="EMPLOYEE" label="Employee"/>
                    </form:select>
                    <form:errors path="loginRoleChosen" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                </c:if>
            </div>
        </c:otherwise>
        </c:choose>
        <div class="ss-form-section">${type == 'STUDENT' ? 'Student login' : 'Login'}</div>
        <div class="row g-3">
            <ui:field path="username" label="Username" col="col-md-4" maxlength="60" required="${type == 'PRINCIPAL' || type == 'OWNER'}"
                      help="${type == 'PRINCIPAL' || type == 'OWNER' ? '' : 'Leave blank to generate automatically'}"/>
            <ui:field path="password" label="Password" type="password" col="col-md-4" maxlength="72"
                      help="Leave blank for a temporary password. Otherwise at least 8 characters with letters and digits."/>
            <ui:field path="confirmPassword" label="Re-enter password" type="password" col="col-md-4" maxlength="72" help="The same password again"/>
        </div>
        <div class="d-flex justify-content-end gap-2 mt-4">
            <a class="btn btn-light" href="<c:url value='/users'/>">Cancel</a>
            <button class="btn btn-primary" type="submit" data-loading-text="Saving..."><i class="bi bi-person-plus me-1"></i>Register</button>
        </div>
    </div>
</div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
