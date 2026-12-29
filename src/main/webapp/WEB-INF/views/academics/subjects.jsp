<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Subjects"/>
<c:set var="activeMenu" value="subjects"/>
<c:set var="pageScript" value="/js/academics.js"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<c:set var="canEdit" value="false"/>
<sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')"><c:set var="canEdit" value="true"/></sec:authorize>

<div id="academicsPage" data-can-edit="${canEdit}" class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <div>
                <label class="visually-hidden" for="subjectClassFilter">${terms.unit}</label>
                <select id="subjectClassFilter" class="form-select">
                    <option value="">All ${terms.units.toLowerCase()}</option>
                    <c:forEach var="c" items="${classes}"><option value="${c.id}" ${c.id == classId ? 'selected' : ''}><c:out value="${c.name}"/></option></c:forEach>
                </select>
            </div>
            <c:if test="${canEdit}"><button type="button" class="btn btn-primary" data-open-form="subject"><i class="bi bi-plus-lg me-1"></i>Add subject</button></c:if>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead><tr><th>${terms.unit}</th><th>Code</th><th>Subject</th><th>Max marks</th><th>Pass marks</th><th></th></tr></thead>
                <tbody id="subjectRows"><tr><td colspan="6" class="ss-empty"><span class="spinner-border spinner-border-sm me-2"></span>Loading...</td></tr></tbody>
            </table>
        </div>
    </div>
</div>

<c:if test="${canEdit}">
<div class="modal fade" id="subjectModal" tabindex="-1" aria-labelledby="subjectModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered"><div class="modal-content">
        <form novalidate>
            <div class="modal-header"><h5 class="modal-title" id="subjectModalTitle">Add subject</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button></div>
            <div class="modal-body">
                <div class="alert alert-danger" data-form-alert hidden></div>
                <div class="row g-3">
                    <div class="col-12"><label class="form-label required" for="subjectClass">${terms.unit}</label>
                        <select id="subjectClass" name="classId" data-type="number" class="form-select" required>
                            <option value="">Select</option>
                            <c:forEach var="c" items="${classes}"><option value="${c.id}"><c:out value="${c.name}"/></option></c:forEach>
                        </select>
                        <div class="invalid-feedback d-block" data-error-for="classId"></div></div>
                    <div class="col-8"><label class="form-label required" for="subjectName">Subject name</label>
                        <input id="subjectName" name="name" class="form-control" maxlength="80" required>
                        <div class="invalid-feedback d-block" data-error-for="name"></div></div>
                    <div class="col-4"><label class="form-label required" for="subjectCode">Code</label>
                        <input id="subjectCode" name="code" class="form-control" maxlength="20" required>
                        <div class="invalid-feedback d-block" data-error-for="code"></div></div>
                    <div class="col-6"><label class="form-label required" for="subjectMax">Max marks</label>
                        <input id="subjectMax" name="maxMarks" data-type="number" type="number" min="1" max="1000" step="0.5" class="form-control" required>
                        <div class="invalid-feedback d-block" data-error-for="maxMarks"></div></div>
                    <div class="col-6"><label class="form-label required" for="subjectPass">Pass marks</label>
                        <input id="subjectPass" name="passMarks" data-type="number" type="number" min="0" max="1000" step="0.5" class="form-control" required>
                        <div class="invalid-feedback d-block" data-error-for="passMarks"></div></div>
                </div>
            </div>
            <div class="modal-footer"><button type="button" class="btn btn-light" data-bs-dismiss="modal">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="bi bi-check2 me-1"></i>Save</button></div>
        </form>
    </div></div>
</div>
</c:if>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
