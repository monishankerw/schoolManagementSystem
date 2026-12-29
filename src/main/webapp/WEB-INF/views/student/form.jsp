<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="editing" value="${not empty studentForm.id}"/>
<c:set var="pageTitle" value="${editing ? 'Edit student' : 'New admission'}"/>
<c:set var="activeMenu" value="students"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<c:url var="action" value="${editing ? '/students/'.concat(studentForm.id) : '/students'}"/>
<form:form modelAttribute="studentForm" action="${action}" method="post" novalidate="novalidate">
    <div class="card mb-3">
        <div class="card-header"><i class="bi bi-person-badge me-2"></i>Student details</div>
        <div class="card-body">
            <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
            <div class="row g-3">
                <ui:field path="admissionNo" label="Admission number" col="col-md-4" help="Leave blank to generate automatically" maxlength="30"/>
                <ui:field path="firstName" label="First name" required="true" col="col-md-4" maxlength="60"/>
                <ui:field path="lastName" label="Last name" col="col-md-4" maxlength="60"/>
                <ui:field path="dateOfBirth" label="Date of birth" type="date" required="true" col="col-md-3"/>
                <div class="col-md-3">
                    <form:label path="gender" cssClass="form-label required">Gender</form:label>
                    <form:select path="gender" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <form:options items="${genders}"/>
                    </form:select>
                    <form:errors path="gender" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="bloodGroup" label="Blood group" col="col-md-2" placeholder="B+" maxlength="3"/>
                <ui:field path="phone" label="Student mobile" type="tel" col="col-md-4" maxlength="10"/>
                <ui:field path="email" label="Student email" type="email" col="col-md-6" maxlength="120"/>
                <ui:field path="photoUrl" label="Photo URL" col="col-md-6" placeholder="https://..." maxlength="255"/>
            </div>

            <div class="ss-form-section">Admission</div>
            <div class="row g-3">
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
                <ui:field path="rollNumber" label="Roll number" type="number" col="col-md-2" help="Auto if blank"/>
                <ui:field path="admissionDate" label="Admission date" type="date" required="true" col="col-md-3"/>
                <div class="col-md-3">
                    <form:label path="status" cssClass="form-label required">Status</form:label>
                    <form:select path="status" cssClass="form-select" items="${statuses}"/>
                </div>
                <ui:field path="previousSchool" label="Previous school or college" col="col-md-6" maxlength="150"/>
                <ui:field path="remarks" label="Remarks" col="col-md-6" maxlength="500"/>
            </div>

            <div class="ss-form-section">Address</div>
            <div class="row g-3">
                <ui:field path="address" label="Address" col="col-md-6" maxlength="255"/>
                <ui:field path="city" label="City" col="col-md-2" maxlength="80"/>
                <ui:field path="state" label="State" col="col-md-2" maxlength="80"/>
                <ui:field path="pincode" label="PIN code" col="col-md-2" maxlength="6"/>
            </div>
        </div>
    </div>

    <div class="card mb-3">
        <div class="card-header"><i class="bi bi-people me-2"></i>Parent / guardian</div>
        <div class="card-body">
            <div class="row g-3">
                <ui:field path="fatherName" label="Father's name" col="col-md-4" maxlength="120"/>
                <ui:field path="motherName" label="Mother's name" col="col-md-4" maxlength="120"/>
                <ui:field path="guardianName" label="Guardian's name" col="col-md-4" maxlength="120"/>
                <ui:field path="parentPhone" label="Primary mobile" type="tel" required="true" col="col-md-3" maxlength="10"
                          help="Siblings with the same number share one parent record"/>
                <ui:field path="parentSecondaryPhone" label="Alternate mobile" type="tel" col="col-md-3" maxlength="10"/>
                <ui:field path="parentEmail" label="Parent email" type="email" col="col-md-3" maxlength="120"/>
                <ui:field path="parentOccupation" label="Occupation" col="col-md-3" maxlength="100"/>
            </div>
        </div>
    </div>

    <div class="d-flex justify-content-end gap-2">
        <a href="<c:url value='${editing ? "/students/".concat(studentForm.id) : "/students"}'/>" class="btn btn-light">Cancel</a>
        <button type="submit" class="btn btn-primary" data-loading-text="Saving..."><i class="bi bi-check2 me-1"></i>${editing ? 'Save changes' : 'Admit student'}</button>
    </div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
