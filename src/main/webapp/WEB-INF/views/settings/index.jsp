<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Settings"/>
<c:set var="activeMenu" value="settings"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="d-flex justify-content-end mb-3">
    <a class="btn btn-outline-primary" href="<c:url value='/settings/branding'/>"><i class="bi bi-images me-1"></i>Branding &amp; images</a>
</div>
<div class="row g-3">
    <div class="col-lg-7">
        <div class="card">
            <div class="card-header"><i class="bi bi-building me-2"></i>${terms.label} profile</div>
            <div class="card-body">
                <form:form modelAttribute="schoolForm" action="${pageContext.request.contextPath}/settings/school" method="post">
                    <div class="row g-3">
            <div class="col-md-4">
                <form:label path="type" cssClass="form-label required">Type</form:label>
                <form:select path="type" cssClass="form-select" items="${types}" itemLabel="label"/>
                <div class="form-text">Changes the words and colours, not your data</div>
                <form:errors path="type" cssClass="invalid-feedback d-block" element="div"/>
            </div>
                        <ui:field path="name" label="Name" required="true" col="col-md-8" maxlength="150"/>
                        <ui:field path="board" label="${terms.board}" col="col-md-4" maxlength="40"/>
                        <ui:field path="affiliationNo" label="Affiliation no." col="col-md-4" maxlength="50"/>
                        <ui:field path="principalName" label="${terms.head}" col="col-md-8" maxlength="120"/>
                        <ui:field path="address" label="Address" col="col-12" maxlength="255"/>
                        <ui:field path="city" label="City" col="col-md-4" maxlength="80"/>
                        <ui:field path="state" label="State" col="col-md-4" maxlength="80"/>
                        <ui:field path="pincode" label="PIN code" col="col-md-4" maxlength="6"/>
                        <ui:field path="phone" label="Phone" col="col-md-4" maxlength="20"/>
                        <ui:field path="email" label="Email" type="email" col="col-md-8" maxlength="120"/>
                        <ui:field path="website" label="Website" col="col-md-6" maxlength="150"/>
                        <ui:field path="logoUrl" label="Logo URL" col="col-md-6" placeholder="/images/logo.svg" maxlength="255"
                                  help="An uploaded logo under Branding & images takes priority"/>
                    </div>
                    <button class="btn btn-primary mt-3"><i class="bi bi-check2 me-1"></i>Save profile</button>
                </form:form>
            </div>
        </div>
    </div>
    <div class="col-lg-5">
        <div class="card mb-3">
            <div class="card-header"><i class="bi bi-calendar-range me-2"></i>Academic years</div>
            <ul class="list-group list-group-flush">
                <c:forEach var="y" items="${years}">
                    <li class="list-group-item d-flex justify-content-between align-items-center">
                        <span><strong><c:out value="${y.name}"/></strong>
                            <span class="small text-secondary"><c:out value="${y.startDate}"/> to <c:out value="${y.endDate}"/></span></span>
                        <c:choose>
                            <c:when test="${y.current}"><span class="badge text-bg-success">Current</span></c:when>
                            <c:otherwise>
                                <form method="post" action="<c:url value='/settings/years/${y.id}/current'/>" data-confirm="Make <c:out value='${y.name}'/> the current academic year?">
                                    <sec:csrfInput/><button class="btn btn-sm btn-outline-primary">Make current</button>
                                </form>
                            </c:otherwise>
                        </c:choose>
                    </li>
                </c:forEach>
            </ul>
            <div class="card-body border-top">
                <form:form modelAttribute="yearForm" action="${pageContext.request.contextPath}/settings/years" method="post">
                    <div class="row g-2">
                        <ui:field path="name" label="Name" required="true" col="col-12" placeholder="2027-28" maxlength="7"/>
                        <ui:field path="startDate" label="Start" type="date" required="true" col="col-6"/>
                        <ui:field path="endDate" label="End" type="date" required="true" col="col-6"/>
                        <div class="col-12 form-check ms-1">
                            <form:checkbox path="current" cssClass="form-check-input" id="yearCurrent"/>
                            <label class="form-check-label" for="yearCurrent">Set as current year</label>
                        </div>
                    </div>
                    <button class="btn btn-outline-primary w-100 mt-2"><i class="bi bi-plus-lg me-1"></i>Add academic year</button>
                </form:form>
            </div>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
