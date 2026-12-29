<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Email notifications"/>
<c:set var="activeMenu" value="email"/>
<c:set var="emailTab" value="history"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/email/nav.jspf" %>

<c:if test="${settings.provider == 'LOG'}">
    <div class="alert alert-warning"><i class="bi bi-exclamation-triangle me-1"></i>
        Emails are only <strong>logged</strong>, not delivered (development mode).
        <a href="<c:url value='/email/settings'/>" class="alert-link">Choose Gmail, Brevo or Amazon SES</a> to deliver them.</div>
</c:if>
<c:if test="${not settings.enabled}">
    <div class="alert alert-secondary"><i class="bi bi-pause-circle me-1"></i>Email notifications are switched off; only security emails are sent.</div>
</c:if>

<div class="row g-3 mb-3">
    <c:forEach var="card" items="${['PENDING:bg-soft-warning:bi-hourglass-split','PROCESSING:bg-soft-info:bi-send','SENT:bg-soft-success:bi-check2-circle','FAILED:bg-soft-danger:bi-x-octagon']}">
        <c:set var="parts" value="${fn:split(card, ':')}"/>
        <div class="col-6 col-xl-3">
            <a class="card ss-hover-lift text-decoration-none h-100" href="<c:url value='/email?status=${parts[0]}'/>">
                <div class="card-body ss-stat">
                    <div class="ss-stat-icon ${parts[1]}"><i class="bi ${parts[2]}"></i></div>
                    <div><div class="ss-stat-label"><c:out value="${fn:toLowerCase(parts[0])}"/></div>
                        <div class="ss-stat-value"><c:forEach var="e" items="${counts}"><c:if test="${e.key == parts[0]}"><c:out value="${e.value}"/></c:if></c:forEach></div></div>
                </div>
            </a>
        </div>
    </c:forEach>
</div>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/email'/>">
                <input type="search" name="q" class="form-control" value="<c:out value='${q}'/>" placeholder="Recipient or subject">
                <select name="status" class="form-select" data-autosubmit>
                    <option value="">Any status</option>
                    <c:forEach var="s" items="${statuses}"><option value="${s}" ${s == status ? 'selected' : ''}><c:out value="${s}"/></option></c:forEach>
                </select>
                <select name="template" class="form-select" data-autosubmit>
                    <option value="">Any type</option>
                    <c:forEach var="t" items="${templates}"><option value="${t}" ${t == template ? 'selected' : ''}><c:out value="${t.label}"/></option></c:forEach>
                </select>
                <button class="btn btn-outline-primary"><i class="bi bi-search"></i></button>
            </form>
            <div class="d-flex gap-2">
                <form method="post" action="<c:url value='/email/retry-failed'/>" data-confirm="Queue all failed emails again?">
                    <sec:csrfInput/><button class="btn btn-outline-danger" type="submit"><i class="bi bi-arrow-clockwise me-1"></i>Retry all failed</button>
                </form>
                <button class="btn btn-primary" data-bs-toggle="modal" data-bs-target="#composeModal"><i class="bi bi-pencil-square me-1"></i>Compose</button>
            </div>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead><tr>
                    <th><ui:sortLink field="createdAt" label="Created" baseUrl="/email" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Type</th>
                    <th><ui:sortLink field="recipientEmail" label="Recipient" baseUrl="/email" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Subject</th>
                    <th><ui:sortLink field="status" label="Status" baseUrl="/email" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Attempts</th>
                    <th class="text-end"></th>
                </tr></thead>
                <tbody>
                <c:forEach var="m" items="${emails.content}">
                    <tr>
                        <td class="small text-nowrap"><c:out value="${m.createdAt.toString().replace('T', ' ').substring(0, 16)}"/></td>
                        <td><span class="badge text-bg-light border"><c:out value="${m.templateKey.label}"/></span></td>
                        <td><c:out value="${m.recipientEmail}"/><div class="small text-secondary"><c:out value="${m.recipientName}"/></div></td>
                        <td class="text-truncate" style="max-width:280px"><a class="text-decoration-none" href="<c:url value='/email/${m.id}'/>"><c:out value="${m.subject}"/></a></td>
                        <td><ui:statusBadge value="${m.status}"/>
                            <c:if test="${m.status == 'PENDING' and m.attempts > 0}"><div class="small text-secondary">retry at <c:out value="${m.nextAttemptAt.toLocalTime().withNano(0)}"/></div></c:if></td>
                        <td><c:out value="${m.attempts}"/>/<c:out value="${m.maxAttempts}"/></td>
                        <td class="text-end text-nowrap">
                            <c:if test="${m.status == 'FAILED' or m.status == 'CANCELLED'}">
                                <form method="post" action="<c:url value='/email/${m.id}/retry'/>" class="d-inline">
                                    <sec:csrfInput/><button class="btn btn-sm btn-outline-primary" type="submit" title="Retry"><i class="bi bi-arrow-clockwise"></i> Retry</button>
                                </form>
                            </c:if>
                            <a class="btn btn-sm btn-light" href="<c:url value='/email/${m.id}'/>" title="Details"><i class="bi bi-eye"></i></a>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${emails.totalElements == 0}"><div class="ss-empty"><i class="bi bi-envelope"></i>No emails match.</div></c:if>
        </div>
        <ui:pagination page="${emails}" baseUrl="/email" query="${pageQuery}"/>
    </div>
</div>

<div class="modal fade" id="composeModal" tabindex="-1" aria-hidden="true">
    <div class="modal-dialog modal-lg"><div class="modal-content">
        <form method="post" action="<c:url value='/email/send'/>">
            <sec:csrfInput/>
            <div class="modal-header"><h5 class="modal-title">Send a message</h5><button type="button" class="btn-close" data-bs-dismiss="modal"></button></div>
            <div class="modal-body">
                <div class="mb-3"><label class="form-label required" for="composeTo">To</label>
                    <input type="email" id="composeTo" name="to" class="form-control" required maxlength="150"></div>
                <div class="mb-3"><label class="form-label required" for="composeSubject">Subject</label>
                    <input type="text" id="composeSubject" name="subject" class="form-control" required maxlength="200"></div>
                <div><label class="form-label required" for="composeMessage">Message</label>
                    <textarea id="composeMessage" name="message" class="form-control" rows="8" required maxlength="10000"></textarea></div>
                <div class="form-text">Sent with the standard email layout through the outbox.</div>
            </div>
            <div class="modal-footer"><button type="button" class="btn btn-light" data-bs-dismiss="modal">Cancel</button>
                <button class="btn btn-primary" type="submit"><i class="bi bi-send me-1"></i>Queue email</button></div>
        </form>
    </div></div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
