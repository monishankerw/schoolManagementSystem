<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="${empty homeworkForm.id ? 'New homework' : 'Edit homework'}"/>
<c:set var="activeMenu" value="homework"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<form:form modelAttribute="homeworkForm" method="post" enctype="multipart/form-data"
           action="${pageContext.request.contextPath}/homework${empty homeworkForm.id ? '' : '/'}${homeworkForm.id}">
    <div class="card"><div class="card-body">
        <form:errors path="" cssClass="alert alert-danger" element="div"/>
        <div class="row g-3">
            <div class="col-md-4"><form:label path="sectionId" cssClass="form-label required"><c:out value="${terms.section}"/></form:label>
                <form:select path="sectionId" cssClass="form-select" data-filters="subjectId"><option value="">Choose</option>
                    <c:forEach var="s" items="${sections}"><option value="${s.id}" data-group="${s.schoolClass.id}" ${s.id == homeworkForm.sectionId ? 'selected' : ''}><c:out value="${s.displayName}"/></option></c:forEach></form:select>
                <form:errors path="sectionId" cssClass="text-danger small" element="div"/></div>
            <div class="col-md-4"><form:label path="subjectId" cssClass="form-label required">Subject</form:label>
                <form:select path="subjectId" cssClass="form-select"><option value="">Choose</option>
                    <c:forEach var="s" items="${subjects}"><option value="${s.id}" data-group="${s.schoolClass.id}" ${s.id == homeworkForm.subjectId ? 'selected' : ''}><c:out value="${s.name} (${s.schoolClass.name})"/></option></c:forEach></form:select>
                <form:errors path="subjectId" cssClass="text-danger small" element="div"/></div>
            <ui:field path="dueDate" label="Due date" type="date" required="true" col="col-md-4"/>
            <ui:field path="title" label="Title" required="true" col="col-12" maxlength="200"/>
            <div class="col-12"><form:label path="description" cssClass="form-label required">What to do</form:label>
                <form:textarea path="description" cssClass="form-control" rows="6" maxlength="4000"/>
                <form:errors path="description" cssClass="text-danger small" element="div"/></div>
            <div class="col-12"><label class="form-label" for="file">Attachment</label>
                <input class="form-control" type="file" id="file" name="file" accept="application/pdf,image/png,image/jpeg,image/webp" data-preview="none" data-max-bytes="5242880">
                <div class="form-text">PDF, JPG, PNG or WebP, up to 5 MB.<c:if test="${not empty homeworkForm.id}"> A new file replaces the old one.</c:if></div></div>
        </div>
        <div class="mt-3"><button class="btn btn-primary" data-loading-text="Saving...">Save</button> <a class="btn btn-light" href="<c:url value='/homework'/>">Cancel</a></div>
    </div></div>
</form:form>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
