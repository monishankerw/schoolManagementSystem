<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Transport routes"/>
<c:set var="activeMenu" value="transport"/>
<c:set var="transportTab" value="routes"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/transport/nav.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <div class="text-secondary small"><strong>${fn:length(routes)}</strong> route(s)</div>
            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                <a class="btn btn-primary" href="<c:url value='/transport/routes/new'/>"><i class="bi bi-plus-lg me-1"></i>New route</a>
            </sec:authorize>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th>Code</th>
                    <th>Route</th>
                    <th>Stops</th>
                    <th class="text-end">Distance</th>
                    <th class="text-end">Monthly fee</th>
                    <th>Vehicle</th>
                    <th class="text-center">Students / capacity</th>
                    <th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="r" items="${routes}">
                    <c:set var="count" value="${empty studentCounts[r.id] ? 0 : studentCounts[r.id]}"/>
                    <tr>
                        <td class="fw-semibold"><c:out value="${r.routeCode}"/></td>
                        <td>
                            <div class="fw-semibold"><c:out value="${r.name}"/></div>
                            <div class="small text-secondary"><c:out value="${r.startPoint}"/> &rarr; <c:out value="${r.endPoint}"/></div>
                        </td>
                        <td class="small" style="max-width:260px"><c:out value="${r.stops}"/></td>
                        <td class="text-end text-nowrap"><c:if test="${not empty r.distanceKm}"><fmt:formatNumber value="${r.distanceKm}" maxFractionDigits="1"/> km</c:if></td>
                        <td class="text-end text-nowrap">&#8377;<fmt:formatNumber value="${r.monthlyFee}" minFractionDigits="2"/></td>
                        <td>
                            <c:choose>
                                <c:when test="${not empty r.vehicle}">
                                    <c:out value="${r.vehicle.registrationNumber}"/>
                                    <c:if test="${expiring.contains(r.vehicle.id)}"><span class="badge text-bg-warning ms-1" title="Insurance or fitness expires soon">Renewal due</span></c:if>
                                    <div class="small text-secondary"><c:out value="${r.vehicle.driverName}"/> &middot; <c:out value="${r.vehicle.driverPhone}"/></div>
                                </c:when>
                                <c:otherwise><span class="text-secondary">Not assigned</span></c:otherwise>
                            </c:choose>
                        </td>
                        <td class="text-center">
                            <a href="<c:url value='/transport/students?routeId=${r.id}'/>" class="text-decoration-none">
                                <span class="badge rounded-pill ${not empty r.vehicle and count >= r.vehicle.capacity ? 'text-bg-danger' : 'text-bg-light'}">
                                    ${count} / ${empty r.vehicle ? '-' : r.vehicle.capacity}
                                </span>
                            </a>
                        </td>
                        <td class="text-end text-nowrap">
                            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                                <a class="btn btn-sm btn-light" href="<c:url value='/transport/students/assign?routeId=${r.id}'/>" title="Assign student"><i class="bi bi-person-plus"></i></a>
                                <a class="btn btn-sm btn-light" href="<c:url value='/transport/routes/${r.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                                <form method="post" action="<c:url value='/transport/routes/${r.id}/delete'/>" class="d-inline"
                                      data-confirm="Delete route <c:out value='${r.routeCode}'/>? This cannot be undone.">
                                    <sec:csrfInput/>
                                    <button type="submit" class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button>
                                </form>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty routes}">
                <div class="ss-empty"><i class="bi bi-signpost-split"></i>No routes have been set up yet.</div>
            </c:if>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
