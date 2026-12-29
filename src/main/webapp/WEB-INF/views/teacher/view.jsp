<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="${terms.teacher}"/>
<c:set var="activeMenu" value="teachers"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="row g-3">
    <div class="col-lg-4">
        <div class="card mb-3">
            <div class="card-body text-center">
                <div class="rounded-circle bg-soft-primary d-inline-flex align-items-center justify-content-center mb-3" style="width:88px;height:88px">
                    <i class="bi bi-person-video3 fs-1"></i>
                </div>
                <h4 class="mb-0"><c:out value="${teacher.fullName}"/></h4>
                <div class="text-secondary mb-2"><c:out value="${teacher.employee.designation}"/></div>
                <ui:statusBadge value="${teacher.employee.status}"/>
                <hr>
                <dl class="row ss-definition text-start mb-0">
                    <dt class="col-6">Code</dt><dd class="col-6"><c:out value="${teacher.employee.employeeCode}"/></dd>
                    <dt class="col-6">Qualification</dt><dd class="col-6"><c:out value="${empty teacher.qualification ? '-' : teacher.qualification}"/></dd>
                    <dt class="col-6">Specialization</dt><dd class="col-6"><c:out value="${empty teacher.specialization ? '-' : teacher.specialization}"/></dd>
                    <dt class="col-6">Experience</dt><dd class="col-6"><c:out value="${empty teacher.experienceYears ? '-' : teacher.experienceYears}"/> years</dd>
                    <dt class="col-6">Mobile</dt><dd class="col-6"><c:out value="${teacher.employee.phone}"/></dd>
                    <dt class="col-6">Periods / week</dt><dd class="col-6">${weeklyPeriods}</dd>
                </dl>
            </div>
            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL','ACCOUNTANT')">
                <div class="card-footer bg-transparent text-center ss-no-print">
                    <a class="btn btn-sm btn-outline-primary" href="<c:url value='/employees/${teacher.employee.id}'/>"><i class="bi bi-person-vcard me-1"></i>Employee profile</a>
                </div>
            </sec:authorize>
        </div>
        <div class="card">
            <div class="card-header"><i class="bi bi-people me-2"></i>${terms.classTeacher} of</div>
            <ul class="list-group list-group-flush">
                <c:forEach var="s" items="${sections}">
                    <li class="list-group-item d-flex justify-content-between">
                        <span><c:out value="${s.displayName}"/></span>
                        <span class="text-secondary small">Room <c:out value="${empty s.roomNo ? '-' : s.roomNo}"/></span>
                    </li>
                </c:forEach>
                <c:if test="${empty sections}"><li class="list-group-item text-secondary">No ${terms.classTeacher.toLowerCase()} role.</li></c:if>
            </ul>
        </div>
    </div>
    <div class="col-lg-8">
        <div class="card">
            <div class="card-header d-flex justify-content-between align-items-center">
                <span><i class="bi bi-calendar3-week me-2"></i>Weekly timetable</span>
                <button type="button" class="btn btn-sm btn-light ss-no-print" data-print><i class="bi bi-printer"></i></button>
            </div>
            <c:choose>
                <c:when test="${empty periods}">
                    <div class="card-body"><div class="ss-empty"><i class="bi bi-calendar-x"></i>No periods assigned.</div></div>
                </c:when>
                <c:otherwise>
                    <div class="table-responsive">
                        <table class="table table-bordered ss-timetable mb-0 align-top">
                            <thead>
                            <tr>
                                <th>Period</th>
                                <c:forEach var="d" items="${days}"><th><c:out value="${fn:substring(d, 0, 3)}"/></th></c:forEach>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach var="p" items="${periods}">
                                <tr>
                                    <th class="text-nowrap">${p}</th>
                                    <c:forEach var="d" items="${days}">
                                        <c:set var="slotKey" value="${d}-${p}"/>
                                        <c:set var="slot" value="${grid[slotKey]}"/>
                                        <td>
                                            <c:if test="${not empty slot}">
                                                <div class="ss-slot">
                                                    <div class="fw-semibold"><c:out value="${slot.subject.name}"/></div>
                                                    <div><c:out value="${slot.section.displayName}"/></div>
                                                    <div class="text-secondary"><c:out value="${slot.startTime}"/>&ndash;<c:out value="${slot.endTime}"/><c:if test="${not empty slot.roomNo}"> &middot; <c:out value="${slot.roomNo}"/></c:if></div>
                                                </div>
                                            </c:if>
                                        </td>
                                    </c:forEach>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
