<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Dashboard"/>
<c:set var="activeMenu" value="dashboard"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="ss-hero ss-bg mb-4" data-bg-images="<c:out value='${branding.dashboardBackgroundsJson}'/>"
     data-bg-interval="${branding.rotationSeconds}" data-bg-base="${pageContext.request.contextPath}">
    <div class="ss-bg-layer is-visible" style="background-image:url('<c:url value='${branding.firstDashboardBackground}'/>')"></div>
    <div class="d-flex flex-column gap-3">
        <div>
            <h2>Welcome, <c:out value="${currentUser.fullName}"/></h2>
            <p><c:out value="${school.name}"/> &middot; Academic year <c:out value="${currentYear.name}"/></p>
        </div>
        <div class="d-flex flex-wrap gap-2 ss-no-print">
            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                <a href="<c:url value='/students/new'/>" class="btn btn-light"><i class="bi bi-person-plus me-1"></i>New admission</a>
            </sec:authorize>
            <sec:authorize access="hasAnyRole('OWNER','ACCOUNTANT')">
                <a href="<c:url value='/fees'/>" class="btn btn-warning"><i class="bi bi-cash-coin me-1"></i>Collect fee</a>
            </sec:authorize>
        </div>
    </div>
</div>

<div class="row g-3 mb-4">
    <div class="col-sm-6 col-xl-3">
        <div class="card ss-hover-lift h-100"><div class="card-body ss-stat">
            <div class="ss-stat-icon bg-soft-primary"><i class="bi bi-mortarboard"></i></div>
            <div><div class="ss-stat-label">Total students</div>
                <div class="ss-stat-value"><fmt:formatNumber value="${stats.totalStudents}"/></div>
                <div class="small text-secondary"><c:out value="${stats.totalClasses}"/>&#32;${terms.units.toLowerCase()}</div></div>
        </div></div>
    </div>
    <div class="col-sm-6 col-xl-3">
        <div class="card ss-hover-lift h-100"><div class="card-body ss-stat">
            <div class="ss-stat-icon bg-soft-purple"><i class="bi bi-person-video3"></i></div>
            <div><div class="ss-stat-label">Total ${terms.teachers.toLowerCase()}</div>
                <div class="ss-stat-value"><fmt:formatNumber value="${stats.totalTeachers}"/></div>
                <div class="small text-secondary"><c:out value="${stats.totalEmployees}"/> staff in all</div></div>
        </div></div>
    </div>
    <c:if test="${can.FEES}">
    <div class="col-sm-6 col-xl-3">
        <div class="card ss-hover-lift h-100"><div class="card-body ss-stat">
            <div class="ss-stat-icon bg-soft-success"><i class="bi bi-currency-rupee"></i></div>
            <div><div class="ss-stat-label">Fees collected</div>
                <div class="ss-stat-value">&#8377;<fmt:formatNumber value="${stats.feesCollectedYear}" maxFractionDigits="0"/></div>
                <div class="small text-secondary"><c:out value="${stats.feeCollectionPercent}"/>% of
                    &#8377;<fmt:formatNumber value="${stats.feesExpectedYear}" maxFractionDigits="0"/></div></div>
        </div></div>
    </div>
    </c:if>
    <div class="col-sm-6 col-xl-3">
        <div class="card ss-hover-lift h-100"><div class="card-body ss-stat">
            <div class="ss-stat-icon bg-soft-warning"><i class="bi bi-calendar-check"></i></div>
            <div><div class="ss-stat-label">Attendance today</div>
                <div class="ss-stat-value">
                    <c:choose>
                        <c:when test="${stats.attendanceTodayPercent != null}"><c:out value="${stats.attendanceTodayPercent}"/>%</c:when>
                        <c:otherwise>&mdash;</c:otherwise>
                    </c:choose>
                </div>
                <div class="small text-secondary"><c:out value="${stats.attendanceMarkedToday}"/> students marked</div></div>
        </div></div>
    </div>
</div>

<div class="row g-3 mb-4">
    <c:if test="${can.FEES}">
    <div class="col-lg-8">
        <div class="card h-100">
            <div class="card-header d-flex justify-content-between"><span>Monthly fee collection</span>
                <span class="text-secondary small">This month: &#8377;<fmt:formatNumber value="${stats.feesCollectedMonth}" maxFractionDigits="0"/></span></div>
            <div class="card-body"><div style="height:290px"><canvas data-chart="feeChartData" aria-label="Monthly fee collection chart"></canvas></div></div>
        </div>
    </div>
    </c:if>
    <div class="col-lg-4">
        <div class="card h-100">
            <div class="card-header">Recent admissions</div>
            <ul class="list-group list-group-flush">
                <c:forEach var="s" items="${recentAdmissions}">
                    <li class="list-group-item d-flex align-items-center gap-3">
                        <span class="ss-avatar"><c:out value="${fn:substring(s.firstName, 0, 1)}"/></span>
                        <div class="flex-grow-1">
                            <c:choose>
                                <c:when test="${can.STUDENTS}"><a class="fw-semibold text-decoration-none" href="<c:url value='/students/${s.id}'/>"><c:out value="${s.fullName}"/></a></c:when>
                                <c:otherwise><span class="fw-semibold"><c:out value="${s.fullName}"/></span></c:otherwise>
                            </c:choose>
                            <div class="small text-secondary"><c:out value="${s.section.displayName}"/></div>
                        </div>
                        <span class="small text-secondary"><c:out value="${s.admissionDate}"/></span>
                    </li>
                </c:forEach>
                <c:if test="${empty recentAdmissions}"><li class="list-group-item ss-empty"><i class="bi bi-inbox"></i>No admissions yet</li></c:if>
            </ul>
        </div>
    </div>
</div>

<div class="row g-3 mb-4">
    <div class="col-lg-6">
        <div class="card h-100"><div class="card-header">Attendance trend (%)</div>
            <div class="card-body"><div style="height:260px"><canvas data-chart="attendanceChartData"></canvas></div></div></div>
    </div>
    <div class="col-lg-6">
        <div class="card h-100"><div class="card-header">${terms.unit}-wise strength</div>
            <div class="card-body"><div style="height:260px"><canvas data-chart="classChartData"></canvas></div></div></div>
    </div>
</div>

<div class="row g-3">
    <div class="col-lg-4">
        <div class="card h-100"><div class="card-header">Gender ratio</div>
            <div class="card-body"><div style="height:230px"><canvas data-chart="genderChartData"></canvas></div></div></div>
    </div>
    <div class="col-lg-4">
        <div class="card h-100"><div class="card-header">At a glance</div>
            <ul class="list-group list-group-flush">
                <li class="list-group-item d-flex justify-content-between"><span><i class="bi bi-hourglass-split text-warning me-2"></i>Fees pending</span>
                    <strong>&#8377;<fmt:formatNumber value="${stats.feesPending}" maxFractionDigits="0"/></strong></li>
                <li class="list-group-item d-flex justify-content-between"><span><i class="bi bi-book text-primary me-2"></i>Books issued</span>
                    <strong><c:out value="${stats.booksIssued}"/></strong></li>
                <li class="list-group-item d-flex justify-content-between"><span><i class="bi bi-exclamation-circle text-danger me-2"></i>Books overdue</span>
                    <strong><c:out value="${stats.booksOverdue}"/></strong></li>
                <li class="list-group-item d-flex justify-content-between"><span><i class="bi bi-bus-front text-success me-2"></i>Transport users</span>
                    <strong><c:out value="${stats.transportStudents}"/></strong></li>
            </ul>
        </div>
    </div>
    <div class="col-lg-4">
        <div class="card h-100"><div class="card-header d-flex justify-content-between"><span>Notice board</span>
            <a href="<c:url value='/notices'/>" class="small">View all</a></div>
            <ul class="list-group list-group-flush">
                <c:forEach var="n" items="${notices}">
                    <li class="list-group-item">
                        <c:if test="${n.pinned}"><i class="bi bi-pin-angle-fill text-danger me-1"></i></c:if>
                        <a class="fw-semibold text-decoration-none" href="<c:url value='/notices/${n.id}'/>"><c:out value="${n.title}"/></a>
                        <div class="small text-secondary"><c:out value="${n.publishDate}"/> &middot; <c:out value="${n.audience}"/></div>
                    </li>
                </c:forEach>
                <c:if test="${empty notices}"><li class="list-group-item ss-empty"><i class="bi bi-megaphone"></i>No active notices</li></c:if>
            </ul>
        </div>
    </div>
</div>

<script type="application/json" id="feeChartData">${feeChart}</script>
<script type="application/json" id="classChartData">${classChart}</script>
<script type="application/json" id="attendanceChartData">${attendanceChart}</script>
<script type="application/json" id="genderChartData">${genderChart}</script>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
