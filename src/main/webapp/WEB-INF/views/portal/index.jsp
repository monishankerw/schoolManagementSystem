<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="My portal"/>
<c:set var="activeMenu" value="portal"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<div class="ss-hero ss-bg mb-4" data-bg-images="<c:out value='${branding.dashboardBackgroundsJson}'/>"
     data-bg-interval="${branding.rotationSeconds}" data-bg-base="${pageContext.request.contextPath}">
    <div class="ss-bg-layer is-visible" style="background-image:url('<c:url value='${branding.firstDashboardBackground}'/>')"></div>
    <h2>Hello, <c:out value="${currentUser.fullName}"/></h2>
    <p><c:out value="${school.name}"/> &middot; Academic year <c:out value="${currentYear.name}"/></p>
</div>
<c:if test="${empty cards}">
    <div class="alert alert-info">No student is linked to your account yet. Please contact the office.</div>
</c:if>
<c:forEach var="card" items="${cards}">
    <c:set var="s" value="${card.student}"/>
    <div class="card mb-4">
        <div class="card-header d-flex align-items-center gap-3">
            <img src="<c:url value='${not empty s.photoUrl ? s.photoUrl : branding.studentPlaceholderUrl}'/>" alt="" width="40" height="40" class="rounded-circle">
            <div><div class="fw-semibold"><c:out value="${s.fullName}"/></div>
                <div class="small text-secondary"><c:out value="${s.section.displayName}"/> &middot; <c:out value="${s.admissionNo}"/></div></div>
        </div>
        <div class="card-body">
            <div class="row g-3">
                <c:if test="${can.ATTENDANCE}">
                <div class="col-sm-6 col-xl-3">
                    <a class="card ss-hover-lift h-100 text-decoration-none" href="<c:url value='/portal/attendance?studentId=${s.id}'/>"><div class="card-body ss-stat">
                        <div class="ss-stat-icon bg-soft-success"><i class="bi bi-calendar-check"></i></div>
                        <div><div class="ss-stat-label">Attendance</div>
                            <div class="ss-stat-value"><c:out value="${card.attendance.hasData ? card.attendance.percent : '-'}"/><c:if test="${card.attendance.hasData}">%</c:if></div>
                            <div class="small text-secondary"><c:out value="${card.attendance.absent}"/> absent days</div></div>
                    </div></a>
                </div>
                </c:if>
                <c:if test="${can.FEES}">
                <div class="col-sm-6 col-xl-3">
                    <a class="card ss-hover-lift h-100 text-decoration-none" href="<c:url value='/portal/fees?studentId=${s.id}'/>"><div class="card-body ss-stat">
                        <div class="ss-stat-icon ${card.overdue ? 'bg-soft-danger' : 'bg-soft-primary'}"><i class="bi bi-wallet2"></i></div>
                        <div><div class="ss-stat-label">Fees pending</div>
                            <div class="ss-stat-value">&#8377;<fmt:formatNumber value="${card.feeBalance}" maxFractionDigits="0"/></div>
                            <div class="small ${card.overdue ? 'text-danger' : 'text-secondary'}">${card.overdue ? 'Overdue' : 'Up to date'}</div></div>
                    </div></a>
                </div>
                </c:if>
                <c:if test="${can.EXAMS}">
                <div class="col-sm-6 col-xl-3">
                    <a class="card ss-hover-lift h-100 text-decoration-none" href="<c:url value='/portal/results?studentId=${s.id}'/>"><div class="card-body ss-stat">
                        <div class="ss-stat-icon bg-soft-purple"><i class="bi bi-award"></i></div>
                        <div><div class="ss-stat-label">Latest result</div>
                            <c:choose>
                                <c:when test="${not empty card.results}">
                                    <div class="ss-stat-value"><c:out value="${card.results[0].percentage}"/>%</div>
                                    <div class="small text-secondary"><c:out value="${card.results[0].exam.name}"/> &middot; Grade <c:out value="${card.results[0].grade}"/></div>
                                </c:when>
                                <c:otherwise><div class="ss-stat-value">-</div><div class="small text-secondary">No published results</div></c:otherwise>
                            </c:choose></div>
                    </div></a>
                </div>
                </c:if>
                <div class="col-sm-6 col-xl-3">
                    <div class="card h-100"><div class="card-body ss-stat">
                        <div class="ss-stat-icon bg-soft-warning"><i class="bi bi-bus-front"></i></div>
                        <div><div class="ss-stat-label">Transport</div>
                            <c:choose>
                                <c:when test="${not empty card.transport}">
                                    <div class="fw-semibold"><c:out value="${card.transport.route.name}"/></div>
                                    <div class="small text-secondary">Pickup: <c:out value="${card.transport.pickupPoint}"/>
                                        <c:if test="${not empty card.transport.route.vehicle}"><br>Driver: <c:out value="${card.transport.route.vehicle.driverName}"/> (<c:out value="${card.transport.route.vehicle.driverPhone}"/>)</c:if></div>
                                </c:when>
                                <c:otherwise><div class="small text-secondary">Not using transport</div></c:otherwise>
                            </c:choose></div>
                    </div></div>
                </div>
            </div>
        </div>
    </div>
</c:forEach>
<div class="card">
    <div class="card-header d-flex justify-content-between"><span><i class="bi bi-megaphone me-2"></i>Notice board</span><a class="small" href="<c:url value='/notices'/>">View all</a></div>
    <ul class="list-group list-group-flush">
        <c:forEach var="n" items="${notices}">
            <li class="list-group-item"><c:if test="${n.pinned}"><i class="bi bi-pin-angle-fill text-danger me-1"></i></c:if>
                <a class="fw-semibold text-decoration-none" href="<c:url value='/notices/${n.id}'/>"><c:out value="${n.title}"/></a>
                <div class="small text-secondary"><c:out value="${n.publishDate}"/></div></li>
        </c:forEach>
        <c:if test="${empty notices}"><li class="list-group-item ss-empty">No notices.</li></c:if>
    </ul>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
