<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="${empty structureForm.id ? 'Add fee' : 'Edit fee'}"/>
<c:set var="activeMenu" value="fee-structure"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="card" style="max-width:720px">
    <div class="card-body">
        <form:form modelAttribute="structureForm" action="${pageContext.request.contextPath}/fees/structure" method="post">
            <form:hidden path="id"/>
            <div class="row g-3">
                <div class="col-md-6">
                    <form:label path="academicYearId" cssClass="form-label required">Academic year</form:label>
                    <form:select path="academicYearId" cssClass="form-select" items="${years}" itemValue="id" itemLabel="name"/>
                </div>
                <div class="col-md-6">
                    <form:label path="classId" cssClass="form-label required">${terms.unit}</form:label>
                    <form:select path="classId" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <form:options items="${classes}" itemValue="id" itemLabel="name"/>
                    </form:select>
                    <form:errors path="classId" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <div class="col-md-6">
                    <form:label path="feeType" cssClass="form-label required">Fee type</form:label>
                    <form:select path="feeType" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <form:options items="${feeTypes}"/>
                    </form:select>
                    <form:errors path="feeType" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="amount" label="Amount (Rs.)" type="number" step="0.01" required="true" col="col-md-3"/>
                <ui:field path="dueDate" label="Due date" type="date" required="true" col="col-md-3"/>
                <ui:field path="description" label="Description" col="col-12" maxlength="255"/>
            </div>
            <div class="d-flex justify-content-end gap-2 mt-3">
                <a class="btn btn-light" href="<c:url value='/fees/structure'/>">Cancel</a>
                <button class="btn btn-primary"><i class="bi bi-check2 me-1"></i>Save</button>
            </div>
        </form:form>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
