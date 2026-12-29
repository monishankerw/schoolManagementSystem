<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Email settings"/>
<c:set var="activeMenu" value="email"/>
<c:set var="emailTab" value="settings"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/email/nav.jspf" %>
<div class="row g-3">
    <div class="col-lg-7">
        <div class="card mb-3">
            <div class="card-header"><i class="bi bi-gear me-2"></i>Delivery settings</div>
            <div class="card-body">
                <form method="post" action="<c:url value='/email/settings'/>">
                    <sec:csrfInput/>
                    <div class="row g-3">
                        <div class="col-md-6">
                            <label class="form-label required" for="provider">Provider</label>
                            <select id="provider" name="provider" class="form-select">
                                <c:forEach var="p" items="${providers}">
                                    <option value="${p}" ${p == settings.provider ? 'selected' : ''}><c:out value="${p.label}"/></option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="col-md-6 d-flex align-items-end gap-4">
                            <div class="form-check form-switch">
                                <input class="form-check-input" type="checkbox" id="enabled" name="enabled" value="true" ${settings.enabled ? 'checked' : ''}>
                                <label class="form-check-label" for="enabled">Send notification emails</label>
                            </div>
                        </div>
                        <div class="col-md-6"><label class="form-label" for="fromEmail">From email</label>
                            <input type="email" id="fromEmail" name="fromEmail" class="form-control" maxlength="150" value="<c:out value='${settings.fromEmail}'/>" placeholder="office@school.example">
                            <div class="form-text">Must be a verified sender at your provider.</div></div>
                        <div class="col-md-6"><label class="form-label" for="fromName">From name</label>
                            <input type="text" id="fromName" name="fromName" class="form-control" maxlength="150" value="<c:out value='${settings.fromName}'/>" placeholder="<c:out value='${school.name}'/>"></div>
                        <div class="col-md-6"><label class="form-label" for="replyTo">Reply-to</label>
                            <input type="email" id="replyTo" name="replyTo" class="form-control" maxlength="150" value="<c:out value='${settings.replyTo}'/>"></div>
                        <div class="col-md-6 d-flex align-items-end">
                            <div class="form-check form-switch">
                                <input class="form-check-input" type="checkbox" id="feeReminders" name="feeRemindersEnabled" value="true" ${settings.feeRemindersEnabled ? 'checked' : ''}>
                                <label class="form-check-label" for="feeReminders">Weekly pending-fee reminders</label>
                            </div>
                        </div>
                    </div>
                    <button class="btn btn-primary mt-3" type="submit"><i class="bi bi-check2 me-1"></i>Save settings</button>
                </form>
            </div>
        </div>
        <div class="card">
            <div class="card-header"><i class="bi bi-send-check me-2"></i>Send a test email</div>
            <div class="card-body">
                <p class="small text-secondary">Sends immediately with the <strong>saved</strong> settings and shows the provider's response.</p>
                <form method="post" action="<c:url value='/email/settings/test'/>" class="d-flex gap-2">
                    <sec:csrfInput/>
                    <input type="email" name="to" class="form-control" required maxlength="150" placeholder="you@example.com" aria-label="Test recipient">
                    <button class="btn btn-outline-primary text-nowrap" type="submit" data-loading-text="Sending...">Send test</button>
                </form>
            </div>
        </div>
    </div>
    <div class="col-lg-5">
        <div class="card">
            <div class="card-header"><i class="bi bi-key me-2"></i>Provider credentials</div>
            <div class="card-body small">
                <p class="text-secondary">For security, SMTP usernames and passwords are read only from <strong>environment variables</strong>
                    on the server and are never stored in the database or shown here.</p>
                <table class="table table-sm align-middle mb-0">
                    <thead><tr><th>Provider</th><th>Server</th><th>Status</th></tr></thead>
                    <tbody>
                    <c:forEach var="s" items="${statuses}">
                        <c:if test="${s.provider != 'LOG'}">
                            <tr>
                                <td><strong><c:out value="${s.provider.label}"/></strong>
                                    <div class="text-secondary"><c:forEach var="v" items="${s.envVars}" varStatus="st"><code><c:out value="${v}"/></code><c:if test="${!st.last}">, </c:if></c:forEach></div></td>
                                <td><c:out value="${empty s.host ? '-' : s.host}"/><c:if test="${s.port > 0}">:<c:out value="${s.port}"/></c:if>
                                    <c:if test="${not empty s.username}"><div class="text-secondary"><c:out value="${s.username}"/></div></c:if></td>
                                <td><c:choose><c:when test="${s.configured}"><span class="badge text-bg-success">Configured</span></c:when>
                                    <c:otherwise><span class="badge text-bg-secondary">Not set</span></c:otherwise></c:choose></td>
                            </tr>
                        </c:if>
                    </c:forEach>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
