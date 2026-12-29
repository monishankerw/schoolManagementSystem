<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="editing" value="${not empty employeeForm.id}"/>
<c:set var="pageTitle" value="${editing ? 'Edit employee' : 'New employee'}"/>
<c:set var="activeMenu" value="employees"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<c:url var="action" value="${editing ? '/employees/'.concat(employeeForm.id) : '/employees'}"/>
<form:form modelAttribute="employeeForm" action="${action}" method="post" novalidate="novalidate">
    <div class="card mb-3">
        <div class="card-header"><i class="bi bi-person-badge me-2"></i>Employee details</div>
        <div class="card-body">
            <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
            <div class="row g-3">
                <ui:field path="employeeCode" label="Employee code" col="col-md-4" help="Leave blank to generate automatically" maxlength="30"/>
                <ui:field path="firstName" label="First name" required="true" col="col-md-4" maxlength="60"/>
                <ui:field path="lastName" label="Last name" col="col-md-4" maxlength="60"/>
                <div class="col-md-3">
                    <form:label path="gender" cssClass="form-label required">Gender</form:label>
                    <form:select path="gender" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <form:options items="${genders}"/>
                    </form:select>
                    <form:errors path="gender" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="dateOfBirth" label="Date of birth" type="date" col="col-md-3"/>
                <ui:field path="phone" label="Mobile" type="tel" required="true" col="col-md-3" maxlength="10"/>
                <ui:field path="email" label="Email" type="email" col="col-md-3" maxlength="120"/>
                <ui:field path="address" label="Address" col="col-md-12" maxlength="255"/>
            </div>

            <div class="ss-form-section">Employment</div>
            <div class="row g-3">
                <ui:field path="designation" label="Designation" required="true" col="col-md-4" maxlength="80"/>
                <ui:field path="department" label="Department" col="col-md-4" maxlength="80"/>
                <div class="col-md-4">
                    <form:label path="employeeType" cssClass="form-label required">Employee type</form:label>
                    <form:select path="employeeType" id="employeeType" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <c:forEach var="t" items="${types}">
                            <form:option value="${t}"><c:out value="${fn:replace(t, '_', ' ')}"/></form:option>
                        </c:forEach>
                    </form:select>
                    <form:errors path="employeeType" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="joiningDate" label="Joining date" type="date" required="true" col="col-md-4"/>
                <div class="col-md-4">
                    <form:label path="status" cssClass="form-label required">Status</form:label>
                    <form:select path="status" cssClass="form-select">
                        <c:forEach var="st" items="${statuses}">
                            <form:option value="${st}"><c:out value="${fn:replace(st, '_', ' ')}"/></form:option>
                        </c:forEach>
                    </form:select>
                </div>
            </div>

            <div data-show-when="employeeType=TEACHING">
                <div class="ss-form-section">${terms.teacher} details</div>
                <div class="row g-3">
                    <ui:field path="qualification" label="Qualification" col="col-md-4" placeholder="M.Sc., B.Ed." maxlength="120"/>
                    <ui:field path="specialization" label="Specialization" col="col-md-4" placeholder="Mathematics" maxlength="120"/>
                    <ui:field path="experienceYears" label="Experience (years)" type="number" col="col-md-4"/>
                </div>
            </div>
        </div>
    </div>

    <div class="d-flex justify-content-end gap-2">
        <a href="<c:url value='${editing ? "/employees/".concat(employeeForm.id) : "/employees"}'/>" class="btn btn-light">Cancel</a>
        <button type="submit" class="btn btn-primary" data-loading-text="Saving..."><i class="bi bi-check2 me-1"></i>${editing ? 'Save changes' : 'Add employee'}</button>
    </div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
