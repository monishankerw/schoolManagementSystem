<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Email details"/>
<c:set var="activeMenu" value="email"/>
<c:set var="emailTab" value="history"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/email/nav.jspf" %>
<div class="row g-3">
    <div class="col-lg-4">
        <div class="card">
            <div class="card-header d-flex justify-content-between align-items-center">
                <span>Delivery</span><ui:statusBadge value="${email.status}"/>
            </div>
            <div class="card-body">
                <dl class="ss-definition mb-0">
                    <dt>Type</dt><dd><c:out value="${email.templateKey.label}"/></dd>
                    <dt>To</dt><dd><c:out value="${email.recipientName}"/> &lt;<c:out value="${email.recipientEmail}"/>&gt;</dd>
                    <dt>Event id</dt><dd class="small font-monospace text-break"><c:out value="${email.eventId}"/></dd>
                    <dt>Attempts</dt><dd><c:out value="${email.attempts}"/> of <c:out value="${email.maxAttempts}"/> (1 + <c:out value="${email.maxAttempts - 1}"/> retries)</dd>
                    <dt>Created</dt><dd><c:out value="${email.createdAt.toString().replace('T', ' ').substring(0, 19)}"/></dd>
                    <c:if test="${email.status == 'PENDING'}"><dt>Next attempt</dt><dd><c:out value="${email.nextAttemptAt.toString().replace('T', ' ').substring(0, 19)}"/></dd></c:if>
                    <c:if test="${not empty email.sentAt}"><dt>Sent</dt><dd><c:out value="${email.sentAt.toString().replace('T', ' ').substring(0, 19)}"/></dd></c:if>
                    <c:if test="${not empty email.providerMessageId}"><dt>Message id</dt><dd class="small text-break"><c:out value="${email.providerMessageId}"/></dd></c:if>
                    <c:if test="${not empty email.lastError}"><dt>Last error</dt><dd class="small text-danger text-break"><c:out value="${email.lastError}"/></dd></c:if>
                    <dt>Attachments</dt>
                    <dd><c:forEach var="a" items="${attachments}"><div><i class="bi bi-paperclip"></i> <c:out value="${a.fileName}"/>
                        <c:if test="${not empty a.sourceType}"><span class="small text-secondary">(generated when sent)</span></c:if></div></c:forEach>
                        <c:if test="${empty attachments}">None</c:if></dd>
                </dl>
            </div>
            <div class="card-footer bg-transparent d-flex gap-2">
                <c:if test="${email.status == 'FAILED' or email.status == 'CANCELLED'}">
                    <form method="post" action="<c:url value='/email/${email.id}/retry'/>"><sec:csrfInput/>
                        <button class="btn btn-primary btn-sm" type="submit"><i class="bi bi-arrow-clockwise me-1"></i>Retry</button></form>
                </c:if>
                <c:if test="${email.status == 'PENDING'}">
                    <form method="post" action="<c:url value='/email/${email.id}/cancel'/>" data-confirm="Cancel this email?"><sec:csrfInput/>
                        <button class="btn btn-outline-danger btn-sm" type="submit">Cancel</button></form>
                </c:if>
                <a class="btn btn-light btn-sm ms-auto" href="<c:url value='/email'/>">Back</a>
            </div>
        </div>
    </div>
    <div class="col-lg-8">
        <div class="card">
            <div class="card-header"><c:out value="${email.subject}"/></div>
            <div class="card-body p-0">
                <c:choose>
                    <c:when test="${email.templateKey.secret}"><p class="p-3 mb-0 text-secondary"><i class="bi bi-lock me-1"></i>This email contains a code or link that opens an account, so its text is not shown.</p></c:when>
                    <c:when test="${not empty email.htmlBody}">
                        <iframe title="Email preview" sandbox="" style="width:100%;height:640px;border:0" srcdoc="<c:out value='${email.htmlBody}'/>"></iframe>
                    </c:when>
                    <c:otherwise><pre class="p-3 mb-0" style="white-space:pre-wrap"><c:out value="${email.textBody}"/></pre></c:otherwise>
                </c:choose>
            </div>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
