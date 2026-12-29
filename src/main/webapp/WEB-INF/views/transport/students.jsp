<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Transport students"/>
<c:set var="activeMenu" value="transport"/>
<c:set var="transportTab" value="students"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/transport/nav.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/transport/students'/>">
                <select name="routeId" class="form-select" data-autosubmit>
                    <option value="">All routes</option>
                    <c:forEach var="r" items="${routes}">
                        <option value="${r.id}" ${r.id == routeId ? 'selected' : ''}><c:out value="${r.routeCode}"/> &middot; <c:out value="${r.name}"/></option>
                    </c:forEach>
                </select>
                <noscript><button class="btn btn-outline-primary" type="submit">Filter</button></noscript>
            </form>
            <div class="d-flex gap-2">
                <a class="btn btn-outline-success" href="<c:url value='/transport/students/export'/><c:if test='${not empty routeId}'>?routeId=${routeId}</c:if>"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
                <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                    <a class="btn btn-primary" href="<c:url value='/transport/students/assign'/><c:if test='${not empty routeId}'>?routeId=${routeId}</c:if>"><i class="bi bi-person-plus me-1"></i>Assign student</a>
                </sec:authorize>
            </div>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th>Student</th>
                    <th>${terms.unit}</th>
                    <th>Route</th>
                    <th>Pickup point</th>
                    <th class="text-end">Monthly fee</th>
                    <th>From</th>
                    <th>To</th>
                    <th>Status</th>
                    <th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="st" items="${assignments}">
                    <tr class="${st.active ? '' : 'text-secondary'}">
                        <td>
                            <a href="<c:url value='/students/${st.student.id}'/>" class="fw-semibold text-decoration-none"><c:out value="${st.student.fullName}"/></a>
                            <div class="small text-secondary"><c:out value="${st.student.admissionNo}"/></div>
                        </td>
                        <td><c:out value="${st.student.section.displayName}"/></td>
                        <td><c:out value="${st.route.routeCode}"/> <span class="small text-secondary"><c:out value="${st.route.name}"/></span></td>
                        <td><c:out value="${st.pickupPoint}"/></td>
                        <td class="text-end text-nowrap">&#8377;<fmt:formatNumber value="${st.route.monthlyFee}" minFractionDigits="2"/></td>
                        <td class="text-nowrap"><c:out value="${st.startDate}"/></td>
                        <td class="text-nowrap"><c:out value="${empty st.endDate ? '-' : st.endDate}"/></td>
                        <td><ui:statusBadge value="${st.active ? 'ACTIVE' : 'INACTIVE'}"/></td>
                        <td class="text-end text-nowrap">
                            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                                <a class="btn btn-sm btn-light" href="<c:url value='/transport/students/${st.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                                <c:if test="${st.active}">
                                    <form method="post" action="<c:url value='/transport/students/${st.id}/deactivate'/>" class="d-inline"
                                          data-confirm="Stop transport for <c:out value='${st.student.fullName}'/>?">
                                        <sec:csrfInput/>
                                        <button type="submit" class="btn btn-sm btn-light text-danger" title="Deactivate"><i class="bi bi-slash-circle"></i></button>
                                    </form>
                                </c:if>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty assignments}">
                <div class="ss-empty"><i class="bi bi-people"></i>No students are assigned<c:if test="${not empty routeId}"> to this route</c:if>.</div>
            </c:if>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
