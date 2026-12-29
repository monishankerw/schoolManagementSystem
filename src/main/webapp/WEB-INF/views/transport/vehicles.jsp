<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Vehicles"/>
<c:set var="activeMenu" value="transport"/>
<c:set var="transportTab" value="vehicles"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/transport/nav.jspf" %>

<c:if test="${not empty expiring}">
    <div class="alert alert-warning"><i class="bi bi-exclamation-triangle me-1"></i>
        <strong>${fn:length(expiring)}</strong> vehicle(s) have insurance or fitness expiring within ${warningDays} days.</div>
</c:if>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <div class="text-secondary small"><strong>${fn:length(vehicles)}</strong> vehicle(s)</div>
            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                <a class="btn btn-primary" href="<c:url value='/transport/vehicles/new'/>"><i class="bi bi-plus-lg me-1"></i>Add vehicle</a>
            </sec:authorize>
        </div>
        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th>Registration</th>
                    <th>Type</th>
                    <th class="text-end">Capacity</th>
                    <th>Driver</th>
                    <th>Insurance expiry</th>
                    <th>Fitness expiry</th>
                    <th>Status</th>
                    <th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="v" items="${vehicles}">
                    <tr class="${expiring.contains(v.id) ? 'table-warning' : ''}">
                        <td>
                            <div class="fw-semibold"><c:out value="${v.registrationNumber}"/></div>
                            <div class="small text-secondary"><c:out value="${v.model}"/></div>
                        </td>
                        <td><ui:statusBadge value="${v.vehicleType}"/></td>
                        <td class="text-end">${v.capacity}</td>
                        <td>
                            <c:out value="${v.driverName}"/>
                            <div class="small text-secondary"><c:out value="${v.driverPhone}"/><c:if test="${not empty v.driverLicenseNo}"> &middot; DL <c:out value="${v.driverLicenseNo}"/></c:if></div>
                        </td>
                        <td class="text-nowrap"><c:out value="${empty v.insuranceExpiry ? '-' : v.insuranceExpiry}"/></td>
                        <td class="text-nowrap"><c:out value="${empty v.fitnessExpiry ? '-' : v.fitnessExpiry}"/></td>
                        <td>
                            <ui:statusBadge value="${v.active ? 'ACTIVE' : 'INACTIVE'}"/>
                            <c:if test="${expiring.contains(v.id)}"><span class="badge text-bg-warning" title="Insurance or fitness expires within ${warningDays} days">Renewal due</span></c:if>
                        </td>
                        <td class="text-end text-nowrap">
                            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                                <a class="btn btn-sm btn-light" href="<c:url value='/transport/vehicles/${v.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                                <form method="post" action="<c:url value='/transport/vehicles/${v.id}/delete'/>" class="d-inline"
                                      data-confirm="Delete vehicle <c:out value='${v.registrationNumber}'/>? This cannot be undone.">
                                    <sec:csrfInput/>
                                    <button type="submit" class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button>
                                </form>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty vehicles}">
                <div class="ss-empty"><i class="bi bi-bus-front"></i>No vehicles registered yet.</div>
            </c:if>
        </div>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
