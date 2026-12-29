<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="editing" value="${not empty timetableForm.id}"/>
<c:set var="pageTitle" value="${editing ? 'Edit period' : 'Add period'}"/>
<c:set var="activeMenu" value="timetable"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<c:url var="action" value="${editing ? '/timetable/'.concat(timetableForm.id) : '/timetable'}"/>
<form:form modelAttribute="timetableForm" action="${action}" method="post" novalidate="novalidate">
    <div class="card mb-3">
        <div class="card-header"><i class="bi bi-calendar3-week me-2"></i>Timetable entry</div>
        <div class="card-body">
            <form:errors path="*" cssClass="alert alert-danger d-block" element="div"/>
            <div class="row g-3">
                <div class="col-md-4">
                    <form:label path="sectionId" cssClass="form-label required">${terms.unit} &amp; ${terms.section.toLowerCase()}</form:label>
                    <form:select path="sectionId" id="ttSection" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <c:forEach var="s" items="${sections}">
                            <option value="${s.id}" data-class="${s.schoolClass.id}" ${s.id == timetableForm.sectionId ? 'selected' : ''}><c:out value="${s.displayName}"/></option>
                        </c:forEach>
                    </form:select>
                    <form:errors path="sectionId" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <div class="col-md-4">
                    <form:label path="dayOfWeek" cssClass="form-label required">Day</form:label>
                    <form:select path="dayOfWeek" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <form:options items="${days}"/>
                    </form:select>
                    <form:errors path="dayOfWeek" cssClass="invalid-feedback d-block" element="div"/>
                </div>
                <ui:field path="periodNumber" label="Period (1-8)" type="number" required="true" col="col-md-4"/>
                <ui:field path="startTime" label="Start time" type="time" required="true" col="col-md-3"/>
                <ui:field path="endTime" label="End time" type="time" required="true" col="col-md-3"/>
                <ui:field path="roomNo" label="Room" col="col-md-2" maxlength="20"/>
                <div class="col-md-4">
                    <form:label path="subjectId" cssClass="form-label required">Subject</form:label>
                    <form:select path="subjectId" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Select"/>
                        <c:forEach var="sub" items="${subjects}">
                            <option value="${sub.id}" ${sub.id == timetableForm.subjectId ? 'selected' : ''}><c:out value="${sub.schoolClass.name}"/> &ndash; <c:out value="${sub.name}"/></option>
                        </c:forEach>
                    </form:select>
                    <form:errors path="subjectId" cssClass="invalid-feedback d-block" element="div"/>
                    <div class="form-text">Pick a subject of the same ${terms.unit.toLowerCase()} as the ${terms.section.toLowerCase()}.</div>
                </div>
                <div class="col-md-6">
                    <form:label path="teacherId" cssClass="form-label">${terms.teacher}</form:label>
                    <form:select path="teacherId" cssClass="form-select" cssErrorClass="form-select is-invalid">
                        <form:option value="" label="Not assigned"/>
                        <c:forEach var="t" items="${teachers}">
                            <form:option value="${t.id}"><c:out value="${t.fullName}"/><c:if test="${not empty t.specialization}"> (<c:out value="${t.specialization}"/>)</c:if></form:option>
                        </c:forEach>
                    </form:select>
                    <form:errors path="teacherId" cssClass="invalid-feedback d-block" element="div"/>
                </div>
            </div>
        </div>
    </div>
    <div class="d-flex justify-content-end gap-2">
        <a href="<c:url value='/timetable'/>${not empty timetableForm.sectionId ? '?sectionId='.concat(timetableForm.sectionId) : ''}" class="btn btn-light">Cancel</a>
        <button type="submit" class="btn btn-primary" data-loading-text="Saving..."><i class="bi bi-check2 me-1"></i>${editing ? 'Save changes' : 'Add period'}</button>
    </div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
