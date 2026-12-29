<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Exams and results"/>
<c:set var="activeMenu" value="exams"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/exams'/>">
                <select name="yearId" class="form-select" data-autosubmit aria-label="Academic year">
                    <c:forEach var="y" items="${years}">
                        <option value="${y.id}" ${y.id == yearId ? 'selected' : ''}><c:out value="${y.name}"/></option>
                    </c:forEach>
                </select>
                <select name="classId" class="form-select" data-autosubmit aria-label="${terms.unit}">
                    <option value="">All ${terms.units.toLowerCase()}</option>
                    <c:forEach var="c" items="${classes}">
                        <option value="${c.id}" ${c.id == classId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                    </c:forEach>
                </select>
                <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
            </form>
            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                <a class="btn btn-primary" href="<c:url value='/exams/new'/>"><i class="bi bi-plus-lg me-1"></i>New exam</a>
            </sec:authorize>
        </div>

        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr><th>Exam</th><th>${terms.unit}</th><th>Type</th><th>Dates</th><th>Results</th><th class="text-end">Actions</th></tr>
                </thead>
                <tbody>
                <c:forEach var="e" items="${exams}">
                    <tr>
                        <td><a class="fw-semibold text-decoration-none" href="<c:url value='/exams/${e.id}'/>"><c:out value="${e.name}"/></a>
                            <div class="small text-secondary"><c:out value="${e.academicYear.name}"/></div></td>
                        <td><c:out value="${e.schoolClass.name}"/></td>
                        <td><c:out value="${fn:replace(e.examType.name(), '_', ' ')}"/></td>
                        <td><c:out value="${e.startDate}"/> &ndash; <c:out value="${e.endDate}"/></td>
                        <td>
                            <c:choose>
                                <c:when test="${e.published}"><span class="badge rounded-pill text-bg-success">Published</span></c:when>
                                <c:otherwise><span class="badge rounded-pill text-bg-secondary">Draft</span></c:otherwise>
                            </c:choose>
                        </td>
                        <td class="text-end text-nowrap">
                            <a class="btn btn-sm btn-light" href="<c:url value='/exams/${e.id}'/>" title="Open"><i class="bi bi-eye"></i></a>
                            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                                <c:if test="${not e.published}">
                                    <a class="btn btn-sm btn-light" href="<c:url value='/exams/${e.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                                    <form method="post" action="<c:url value='/exams/${e.id}/delete'/>" class="d-inline"
                                          data-confirm="Delete exam <c:out value='${e.name}'/> and all its marks?">
                                        <sec:csrfInput/>
                                        <button type="submit" class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button>
                                    </form>
                                </c:if>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty exams}">
                <div class="ss-empty"><i class="bi bi-clipboard-data"></i>No exams scheduled for this selection.</div>
            </c:if>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
