<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Timetable"/>
<c:set var="activeMenu" value="timetable"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card mb-3 ss-no-print">
    <div class="card-body ss-toolbar">
        <form method="get" action="<c:url value='/timetable'/>">
            <select name="sectionId" class="form-select" data-autosubmit aria-label="${terms.section}">
                <c:forEach var="s" items="${sections}">
                    <option value="${s.id}" ${mode == 'section' and s.id == sectionId ? 'selected' : ''}><c:out value="${s.displayName}"/></option>
                </c:forEach>
            </select>
            <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
        </form>
        <div class="d-flex flex-wrap gap-2">
            <sec:authorize access="hasRole('TEACHER')">
                <a class="btn ${mode == 'my' ? 'btn-primary' : 'btn-outline-primary'}" href="<c:url value='/timetable/my'/>"><i class="bi bi-person-workspace me-1"></i>My timetable</a>
            </sec:authorize>
            <div class="dropdown">
                <button class="btn btn-outline-secondary dropdown-toggle" type="button" data-bs-toggle="dropdown" aria-expanded="false"><i class="bi bi-person me-1"></i>${terms.teacher} view</button>
                <ul class="dropdown-menu dropdown-menu-end" style="max-height:320px;overflow:auto">
                    <c:forEach var="t" items="${teachers}">
                        <li><a class="dropdown-item" href="<c:url value='/timetable/teacher/${t.id}'/>"><c:out value="${t.fullName}"/></a></li>
                    </c:forEach>
                </ul>
            </div>
            <button type="button" class="btn btn-light" data-print><i class="bi bi-printer me-1"></i>Print</button>
        </div>
    </div>
</div>

<div class="card">
    <div class="card-header d-flex justify-content-between align-items-center">
        <span><i class="bi bi-calendar3-week me-2"></i>
            <c:choose>
                <c:when test="${mode == 'section'}">${terms.unit} timetable &ndash; <c:out value="${section.displayName}"/></c:when>
                <c:otherwise>${terms.teacher} timetable &ndash; <c:out value="${teacher.fullName}"/></c:otherwise>
            </c:choose>
        </span>
        <c:if test="${not empty grid}"><span class="small text-secondary">${grid.entryCount} periods scheduled</span></c:if>
    </div>
    <div class="card-body">
        <c:choose>
            <c:when test="${empty grid}">
                <div class="ss-empty"><i class="bi bi-calendar3-week"></i>No ${terms.sections.toLowerCase()} configured yet.</div>
            </c:when>
            <c:otherwise>
                <div class="table-responsive">
                    <table class="table table-bordered align-top ss-timetable">
                        <thead>
                        <tr>
                            <th>Day</th>
                            <c:forEach var="p" items="${grid.periods}"><th class="text-center">Period ${p}</th></c:forEach>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="row" items="${grid.rows}">
                            <tr>
                                <th class="text-nowrap"><c:out value="${fn:substring(row.day.name(), 0, 1)}${fn:toLowerCase(fn:substring(row.day.name(), 1, 9))}"/></th>
                                <c:forEach var="slot" items="${row.cells}" varStatus="vs">
                                    <td>
                                        <c:choose>
                                            <c:when test="${not empty slot}">
                                                <div class="ss-slot">
                                                    <div class="fw-semibold"><c:out value="${slot.subject.name}"/></div>
                                                    <div class="small text-secondary"><c:out value="${slot.startTime}"/>&ndash;<c:out value="${slot.endTime}"/></div>
                                                    <c:choose>
                                                        <c:when test="${mode == 'section'}">
                                                            <c:if test="${not empty slot.teacher}"><div class="small"><c:out value="${slot.teacher.fullName}"/></div></c:if>
                                                        </c:when>
                                                        <c:otherwise><div class="small"><c:out value="${slot.section.displayName}"/></div></c:otherwise>
                                                    </c:choose>
                                                    <c:if test="${not empty slot.roomNo}"><div class="small text-secondary">Room <c:out value="${slot.roomNo}"/></div></c:if>
                                                    <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                                                        <div class="mt-1 ss-no-print">
                                                            <a class="btn btn-sm btn-light py-0" href="<c:url value='/timetable/${slot.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                                                            <form method="post" action="<c:url value='/timetable/${slot.id}/delete'/>" class="d-inline" data-confirm="Remove this period from the timetable?">
                                                                <sec:csrfInput/>
                                                                <button type="submit" class="btn btn-sm btn-light py-0 text-danger" title="Delete"><i class="bi bi-trash"></i></button>
                                                            </form>
                                                        </div>
                                                    </sec:authorize>
                                                </div>
                                            </c:when>
                                            <c:when test="${mode == 'section'}">
                                                <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                                                    <a class="btn btn-sm btn-light text-secondary ss-no-print" title="Add period"
                                                       href="<c:url value='/timetable/new?sectionId=${section.id}&day=${row.day}&period=${vs.index + 1}'/>"><i class="bi bi-plus"></i></a>
                                                </sec:authorize>
                                            </c:when>
                                        </c:choose>
                                    </td>
                                </c:forEach>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
                <c:if test="${grid.entryCount == 0}">
                    <div class="small text-secondary">Nothing scheduled yet.</div>
                </c:if>
            </c:otherwise>
        </c:choose>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
