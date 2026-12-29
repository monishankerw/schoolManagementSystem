<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="editing" value="${not empty examForm.id}"/>
<c:set var="pageTitle" value="${editing ? 'Edit exam' : 'New exam'}"/>
<c:set var="activeMenu" value="exams"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<c:url var="action" value="${editing ? '/exams/'.concat(examForm.id) : '/exams'}"/>
<form:form modelAttribute="examForm" action="${action}" method="post" novalidate="novalidate">
    <div class="card mb-3">
        <div class="card-header"><i class="bi bi-clipboard-data me-2"></i>Exam details</div>
        <div class="card-body">
            <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
            <div class="row g-3">
                <ui:field path="name" label="Exam name" required="true" col="col-md-6" maxlength="100" placeholder="Half Yearly Examination"/>
                <div class="col-md-3">
                    <form:label path="examType" cssClass="form-label required">Type</form:label>
                    <form:select path="examType" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <c:forEach var="t" items="${examTypes}">
                            <form:option value="${t}"><c:out value="${fn:replace(t.name(), '_', ' ')}"/></form:option>
                        </c:forEach>
                    </form:select>
                    <form:errors path="examType" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <div class="col-md-3">
                    <form:label path="academicYearId" cssClass="form-label required">Academic year</form:label>
                    <form:select path="academicYearId" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <c:forEach var="y" items="${years}">
                            <form:option value="${y.id}"><c:out value="${y.name}"/></form:option>
                        </c:forEach>
                    </form:select>
                    <form:errors path="academicYearId" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <div class="col-md-4">
                    <form:label path="classId" cssClass="form-label required">${terms.unit}</form:label>
                    <form:select path="classId" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <c:forEach var="c" items="${classes}">
                            <form:option value="${c.id}"><c:out value="${c.name}"/></form:option>
                        </c:forEach>
                    </form:select>
                    <form:errors path="classId" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="startDate" label="Start date" type="date" required="true" col="col-md-4"/>
                <ui:field path="endDate" label="End date" type="date" required="true" col="col-md-4"/>
            </div>
        </div>
    </div>
    <div class="d-flex justify-content-end gap-2">
        <a href="<c:url value='${editing ? "/exams/".concat(examForm.id) : "/exams"}'/>" class="btn btn-light">Cancel</a>
        <button type="submit" class="btn btn-primary" data-loading-text="Saving..."><i class="bi bi-check2 me-1"></i>${editing ? 'Save changes' : 'Create exam'}</button>
    </div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
