<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="${terms.teachers}"/>
<c:set var="activeMenu" value="teachers"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/teachers'/>" role="search">
                <input type="search" name="q" value="<c:out value='${q}'/>" class="form-control" placeholder="Name, code or specialization" style="min-width:240px">
                <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
            </form>
            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                <a class="btn btn-primary" href="<c:url value='/employees/new'/>"><i class="bi bi-person-plus me-1"></i>New ${terms.teacher.toLowerCase()}</a>
            </sec:authorize>
        </div>

        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th><ui:sortLink field="employee.employeeCode" label="Code" baseUrl="/teachers" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="employee.firstName" label="${terms.teacher}" baseUrl="/teachers" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Designation</th>
                    <th><ui:sortLink field="specialization" label="Specialization" baseUrl="/teachers" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Qualification</th>
                    <th><ui:sortLink field="experienceYears" label="Experience" baseUrl="/teachers" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Status</th>
                    <th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="t" items="${teachers.content}">
                    <tr>
                        <td class="fw-semibold"><c:out value="${t.employee.employeeCode}"/></td>
                        <td>
                            <a href="<c:url value='/teachers/${t.id}'/>" class="fw-semibold text-decoration-none"><c:out value="${t.fullName}"/></a>
                            <div class="small text-secondary"><c:out value="${t.employee.phone}"/></div>
                        </td>
                        <td><c:out value="${t.employee.designation}"/></td>
                        <td><c:out value="${empty t.specialization ? '-' : t.specialization}"/></td>
                        <td><c:out value="${empty t.qualification ? '-' : t.qualification}"/></td>
                        <td><c:out value="${empty t.experienceYears ? '-' : t.experienceYears}"/></td>
                        <td><ui:statusBadge value="${t.employee.status}"/></td>
                        <td class="text-end text-nowrap">
                            <a class="btn btn-sm btn-light" href="<c:url value='/teachers/${t.id}'/>" title="${terms.units} &amp; timetable"><i class="bi bi-calendar3-week"></i></a>
                            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL','ACCOUNTANT')">
                                <a class="btn btn-sm btn-light" href="<c:url value='/employees/${t.employee.id}'/>" title="Employee profile"><i class="bi bi-person-vcard"></i></a>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${teachers.totalElements == 0}">
                <div class="ss-empty"><i class="bi bi-search"></i>No ${terms.teachers.toLowerCase()} match your search.</div>
            </c:if>
        </div>
        <ui:pagination page="${teachers}" baseUrl="/teachers" query="${pageQuery}"/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
