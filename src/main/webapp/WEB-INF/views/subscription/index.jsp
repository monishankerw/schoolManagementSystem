<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Subscription"/>
<c:set var="activeMenu" value="subscription"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<c:if test="${restricted}">
    <div class="alert alert-danger"><i class="bi bi-lock me-1"></i>
        The free trial has ended. Activate a subscription to use <c:out value="${productName}"/> again. Other users cannot sign in until then.</div>
</c:if>

<div class="row g-3">
    <div class="col-lg-6">
        <div class="card h-100">
            <div class="card-header d-flex justify-content-between align-items-center">
                <span><i class="bi bi-patch-check me-2"></i>Current plan</span>
                <c:choose>
                    <c:when test="${sub.paidActive}"><span class="badge text-bg-success">Active</span></c:when>
                    <c:when test="${sub.blocked}"><span class="badge text-bg-danger">${sub.trial ? 'Trial ended' : 'Expired'}</span></c:when>
                    <c:otherwise><span class="badge text-bg-warning">Free trial</span></c:otherwise>
                </c:choose>
            </div>
            <div class="card-body">
                <c:choose>
                    <c:when test="${sub.trial}">
                        <div class="ss-stat-label">Free trial logins</div>
                        <div class="ss-stat-value mb-2"><c:out value="${sub.loginsUsed}"/> <span class="fs-6 text-secondary">of <c:out value="${sub.trialLimit}"/> used</span></div>
                        <div class="progress mb-2" role="progressbar" aria-label="Trial logins used" aria-valuenow="${sub.trialPercentUsed}" aria-valuemin="0" aria-valuemax="100" style="height:10px">
                            <div class="progress-bar ${sub.trialRemaining == 0 ? 'bg-danger' : (sub.trialRemaining <= 3 ? 'bg-warning' : '')}" style="width:${sub.trialPercentUsed}%"></div>
                        </div>
                        <p class="small text-secondary mb-0">Every sign-in by anyone uses one trial login (web or app).
                            <strong><c:out value="${sub.trialRemaining}"/></strong> left. After that, only an owner can sign in, to activate a plan.</p>
                    </c:when>
                    <c:otherwise>
                        <div class="ss-stat-label"><c:out value="${sub.plan}"/> plan</div>
                        <div class="ss-stat-value mb-1">${sub.paidActive ? 'Valid until' : 'Expired on'} <c:out value="${sub.expiresOn}"/></div>
                        <c:if test="${sub.paidActive}"><p class="text-secondary mb-0"><c:out value="${sub.daysLeft}"/> days left &middot; unlimited logins</p></c:if>
                    </c:otherwise>
                </c:choose>
                <hr>
                <dl class="row small mb-0 ss-definition">
                    <dt class="col-6">Institute code</dt><dd class="col-6"><code><c:out value="${school.code}"/></code></dd>
                    <dt class="col-6">Total sign-ins</dt><dd class="col-6"><c:out value="${sub.totalLogins}"/></dd>
                    <c:if test="${not sub.enforced}"><dt class="col-6">Enforcement</dt><dd class="col-6"><span class="badge text-bg-secondary">Off (SUBSCRIPTION_ENFORCE=false)</span></dd></c:if>
                </dl>
            </div>
        </div>
    </div>
    <div class="col-lg-6">
        <div class="card h-100">
            <div class="card-header"><i class="bi bi-key me-2"></i>Activate a subscription</div>
            <div class="card-body">
                <c:choose>
                    <c:when test="${sub.activationAvailable}">
                        <p class="small text-secondary">Enter the license key you received from your vendor for school code
                            <code><c:out value="${school.code}"/></code>. Each key can be used once.</p>
                        <form method="post" action="<c:url value='/subscription/activate'/>">
                            <sec:csrfInput/>
                            <label class="form-label required" for="licenseKey">License key</label>
                            <textarea id="licenseKey" name="licenseKey" class="form-control font-monospace" rows="4" required maxlength="2000" placeholder="SSL1...."></textarea>
                            <button class="btn btn-primary mt-3" type="submit" data-loading-text="Activating..."><i class="bi bi-unlock me-1"></i>Activate</button>
                        </form>
                    </c:when>
                    <c:otherwise>
                        <div class="alert alert-warning mb-0">License activation is not configured on this server: the vendor's public key
                            (<code>SUBSCRIPTION_LICENSE_PUBLIC_KEY</code>) is missing. Contact your vendor.</div>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </div>
</div>

<c:if test="${not empty licenses}">
<div class="card mt-3">
    <div class="card-header">Activation history</div>
    <div class="table-responsive">
        <table class="table mb-0">
            <thead><tr><th>Activated</th><th>Plan</th><th>Valid until</th><th>By</th><th>License id</th></tr></thead>
            <tbody>
            <c:forEach var="l" items="${licenses}">
                <tr><td><c:out value="${l.createdAt.toString().replace('T', ' ').substring(0, 16)}"/></td><td><c:out value="${l.plan}"/></td>
                    <td><c:out value="${l.expiresAt.toLocalDate()}"/></td><td><c:out value="${empty l.activatedBy ? '-' : l.activatedBy.fullName}"/></td>
                    <td class="small font-monospace"><c:out value="${l.licenseId}"/></td></tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
</div>
</c:if>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
