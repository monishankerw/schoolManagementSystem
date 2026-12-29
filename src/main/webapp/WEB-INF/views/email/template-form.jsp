<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Edit template: ${type.label}"/>
<c:set var="activeMenu" value="email"/>
<c:set var="emailTab" value="templates"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/email/nav.jspf" %>
<div class="row g-3">
    <div class="col-xl-6">
        <div class="card">
            <div class="card-header d-flex justify-content-between align-items-center">
                <span><c:out value="${type.label}"/> <span class="badge ${customised ? 'text-bg-primary' : 'text-bg-light border'} ms-1">${customised ? 'Customised' : 'Built-in'}</span></span>
                <c:if test="${customised}">
                    <form method="post" action="<c:url value='/email/templates/${type}/reset'/>" data-confirm="Discard your changes and use the built-in template?">
                        <sec:csrfInput/><button class="btn btn-sm btn-outline-secondary" type="submit">Reset to built-in</button>
                    </form>
                </c:if>
            </div>
            <div class="card-body">
                <form method="post" action="<c:url value='/email/templates/${type}'/>" id="templateForm">
                    <sec:csrfInput/>
                    <div class="mb-3"><label class="form-label required" for="subject">Subject</label>
                        <input type="text" id="subject" name="subject" class="form-control" required maxlength="200" value="<c:out value='${subject}'/>"></div>
                    <div class="mb-3"><label class="form-label required" for="htmlBody">Body (HTML)</label>
                        <textarea id="htmlBody" name="htmlBody" class="form-control font-monospace" rows="16" required maxlength="100000"><c:out value="${htmlBody}"/></textarea></div>
                    <div class="form-check form-switch mb-3">
                        <input class="form-check-input" type="checkbox" id="enabled" name="enabled" value="true" ${enabled ? 'checked' : ''} ${type.mandatory ? 'disabled' : ''}>
                        <label class="form-check-label" for="enabled">Send this email${type.mandatory ? ' (always on: security email)' : ''}</label>
                        <c:if test="${type.mandatory}"><input type="hidden" name="enabled" value="true"></c:if>
                    </div>
                    <div class="d-flex gap-2">
                        <button class="btn btn-primary" type="submit"><i class="bi bi-check2 me-1"></i>Save</button>
                        <button class="btn btn-outline-primary" type="submit" formaction="<c:url value='/email/templates/${type}/preview'/>" data-allow-resubmit="true"><i class="bi bi-eye me-1"></i>Preview</button>
                        <a class="btn btn-light ms-auto" href="<c:url value='/email/templates'/>">Back</a>
                    </div>
                </form>
            </div>
            <div class="card-footer bg-transparent small">
                <strong>Variables:</strong>
                <c:forEach var="v" items="${type.variables}"><code class="me-2">{{<c:out value="${v}"/>}}</code></c:forEach>
                <div class="text-secondary mt-1"><code>{{name}}</code> inserts escaped text; <code>{{{name}}}</code> inserts HTML built by the system
                    (detailsTable, duesTable, portalButton, resetButton, contentHtml, messageHtml).</div>
            </div>
        </div>
    </div>
    <div class="col-xl-6">
        <div class="card">
            <div class="card-header">Preview with sample data: <span class="fw-normal"><c:out value="${previewSubject}"/></span></div>
            <div class="card-body p-0">
                <iframe title="Template preview" sandbox="" style="width:100%;height:680px;border:0" srcdoc="<c:out value='${previewHtml}'/>"></iframe>
            </div>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
