<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="${terms.units} & ${terms.sections.toLowerCase()}"/>
<c:set var="activeMenu" value="classes"/>
<c:set var="pageScript" value="/js/academics.js"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<c:set var="canEdit" value="false"/>
<sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')"><c:set var="canEdit" value="true"/></sec:authorize>

<div id="academicsPage" data-unit="${terms.unit}" data-units="${terms.units}" data-section="${terms.section}" data-sections="${terms.sections}" data-can-edit="${canEdit}" class="row g-3">
    <div class="col-lg-5">
        <div class="card">
            <div class="card-header d-flex justify-content-between align-items-center">
                <span><i class="bi bi-building me-2"></i>${terms.units}</span>
                <c:if test="${canEdit}"><button type="button" class="btn btn-sm btn-primary" data-open-form="class"><i class="bi bi-plus-lg"></i> Add ${terms.unit.toLowerCase()}</button></c:if>
            </div>
            <div class="table-responsive">
                <table class="table table-hover mb-0">
                    <thead><tr><th>Level</th><th>${terms.unit}</th><th>Description</th><th></th></tr></thead>
                    <tbody id="classRows"><tr><td colspan="4" class="ss-empty"><span class="spinner-border spinner-border-sm me-2"></span>Loading...</td></tr></tbody>
                </table>
            </div>
        </div>
    </div>
    <div class="col-lg-7">
        <div class="card">
            <div class="card-header d-flex justify-content-between align-items-center">
                <span><i class="bi bi-diagram-3 me-2"></i>${terms.sections}</span>
                <c:if test="${canEdit}"><button type="button" class="btn btn-sm btn-primary" data-open-form="section"><i class="bi bi-plus-lg"></i> Add ${terms.section.toLowerCase()}</button></c:if>
            </div>
            <div class="table-responsive">
                <table class="table table-hover mb-0">
                    <thead><tr><th>${terms.section}</th><th>${terms.classTeacher}</th><th>Room</th><th>Capacity</th><th></th></tr></thead>
                    <tbody id="sectionRows"><tr><td colspan="5" class="ss-empty"><span class="spinner-border spinner-border-sm me-2"></span>Loading...</td></tr></tbody>
                </table>
            </div>
        </div>
    </div>
</div>

<c:if test="${canEdit}">
<div class="modal fade" id="classModal" tabindex="-1" aria-labelledby="classModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered"><div class="modal-content">
        <form novalidate>
            <div class="modal-header"><h5 class="modal-title" id="classModalTitle">Add ${terms.unit.toLowerCase()}</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button></div>
            <div class="modal-body">
                <div class="alert alert-danger" data-form-alert hidden></div>
                <div class="row g-3">
                    <div class="col-8"><label class="form-label required" for="className">${terms.unit} name</label>
                        <input id="className" name="name" class="form-control" maxlength="40" placeholder="${terms.unitExample}" required>
                        <div class="invalid-feedback d-block" data-error-for="name"></div></div>
                    <div class="col-4"><label class="form-label required" for="classLevel">Order</label>
                        <input id="classLevel" name="numericLevel" data-type="number" type="number" min="0" max="99" class="form-control" required>
                        <div class="invalid-feedback d-block" data-error-for="numericLevel"></div></div>
                    <div class="col-12"><label class="form-label" for="classDescription">Description</label>
                        <input id="classDescription" name="description" class="form-control" maxlength="255">
                        <div class="invalid-feedback d-block" data-error-for="description"></div></div>
                </div>
            </div>
            <div class="modal-footer"><button type="button" class="btn btn-light" data-bs-dismiss="modal">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="bi bi-check2 me-1"></i>Save</button></div>
        </form>
    </div></div>
</div>

<div class="modal fade" id="sectionModal" tabindex="-1" aria-labelledby="sectionModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered"><div class="modal-content">
        <form novalidate>
            <div class="modal-header"><h5 class="modal-title" id="sectionModalTitle">Add ${terms.section.toLowerCase()}</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button></div>
            <div class="modal-body">
                <div class="alert alert-danger" data-form-alert hidden></div>
                <div class="row g-3">
                    <div class="col-6"><label class="form-label required" for="sectionClass">${terms.unit}</label>
                        <select id="sectionClass" name="classId" data-type="number" class="form-select" required>
                            <option value="">Select</option>
                            <c:forEach var="c" items="${classes}"><option value="${c.id}"><c:out value="${c.name}"/></option></c:forEach>
                        </select>
                        <div class="invalid-feedback d-block" data-error-for="classId"></div></div>
                    <div class="col-3"><label class="form-label required" for="sectionName">${terms.section}</label>
                        <input id="sectionName" name="name" class="form-control" maxlength="10" placeholder="A" required>
                        <div class="invalid-feedback d-block" data-error-for="name"></div></div>
                    <div class="col-3"><label class="form-label required" for="sectionCapacity">Capacity</label>
                        <input id="sectionCapacity" name="capacity" data-type="number" type="number" min="1" max="200" class="form-control" required>
                        <div class="invalid-feedback d-block" data-error-for="capacity"></div></div>
                    <div class="col-8"><label class="form-label" for="sectionTeacher">${terms.classTeacher}</label>
                        <select id="sectionTeacher" name="classTeacherId" data-type="number" class="form-select">
                            <option value="">None</option>
                            <c:forEach var="t" items="${teachers}"><option value="${t.id}"><c:out value="${t.fullName}"/></option></c:forEach>
                        </select>
                        <div class="invalid-feedback d-block" data-error-for="classTeacherId"></div></div>
                    <div class="col-4"><label class="form-label" for="sectionRoom">Room</label>
                        <input id="sectionRoom" name="roomNo" class="form-control" maxlength="20">
                        <div class="invalid-feedback d-block" data-error-for="roomNo"></div></div>
                </div>
            </div>
            <div class="modal-footer"><button type="button" class="btn btn-light" data-bs-dismiss="modal">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="bi bi-check2 me-1"></i>Save</button></div>
        </form>
    </div></div>
</div>
</c:if>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
