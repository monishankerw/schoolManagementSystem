<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Add school, college or coaching centre"/>
<c:set var="activeMenu" value="schools"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<form:form modelAttribute="schoolForm" action="${pageContext.request.contextPath}/admin/schools" method="post" novalidate="novalidate">
<div class="card">
    <div class="card-body">
        <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
        <div class="row g-3">
            <div class="col-md-4">
                <form:label path="type" cssClass="form-label required">Type</form:label>
                <form:select path="type" cssClass="form-select" items="${types}" itemLabel="label"/>
                <div class="form-text">Sets the words, colours and first classes or courses</div>
                <form:errors path="type" cssClass="invalid-feedback d-block" element="div"/>
            </div>
            <ui:field path="name" label="Name" required="true" col="col-md-8" maxlength="150"/>
            <ui:field path="code" label="Short code (optional)" col="col-md-4" maxlength="20" placeholder="Made from the name" help="Part of the sign-in address. Nobody has to type it."/>
            <div class="col-md-4">
                <form:label path="board" cssClass="form-label">Board or university</form:label>
                <form:select path="board" cssClass="form-select"><form:option value="" label="Select"/><form:options items="${boards}"/></form:select>
            </div>
            <div class="col-md-4">
                <form:label path="state" cssClass="form-label required">State</form:label>
                <form:select path="state" cssClass="form-select" cssErrorClass="form-select is-invalid"><form:option value="" label="Select"/><form:options items="${states}"/></form:select>
                <form:errors path="state" cssClass="invalid-feedback d-block" element="div"/>
            </div>
            <ui:field path="city" label="City" col="col-md-4" maxlength="80"/>
            <ui:field path="pincode" label="PIN code" col="col-md-4" maxlength="6"/>
            <ui:field path="phone" label="Phone" type="tel" col="col-md-4" maxlength="20"/>
            <ui:field path="email" label="Office email" type="email" col="col-md-4" maxlength="120"/>
        </div>
        <div class="ss-form-section">First owner</div>
        <div class="row g-3">
            <ui:field path="adminName" label="Full name" required="true" col="col-md-6" maxlength="120"/>
            <ui:field path="adminEmail" label="Email" type="email" col="col-md-6" maxlength="120" help="Needed for &quot;Forgot your password?&quot;"/>
            <ui:field path="adminUsername" label="Username" required="true" col="col-md-4" maxlength="60"/>
            <ui:field path="adminPassword" label="Password" type="password" col="col-md-4" maxlength="72" help="Leave blank for a temporary password"/>
            <ui:field path="confirmPassword" label="Re-enter password" type="password" col="col-md-4" maxlength="72" help="The same password again"/>
        </div>
        <div class="d-flex justify-content-end gap-2 mt-4">
            <a class="btn btn-light" href="<c:url value='/admin/schools'/>">Cancel</a>
            <button class="btn btn-primary" type="submit" data-loading-text="Saving...">Add</button>
        </div>
    </div>
</div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
