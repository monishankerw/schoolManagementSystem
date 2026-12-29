<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Students"/>
<c:set var="activeMenu" value="students"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/students'/>" role="search">
                <input type="search" name="q" value="<c:out value='${q}'/>" class="form-control" placeholder="Name or admission no" style="min-width:220px">
                <select name="classId" id="filterClass" class="form-select" data-autosubmit>
                    <option value="">All ${terms.units.toLowerCase()}</option>
                    <c:forEach var="c" items="${classes}">
                        <option value="${c.id}" ${c.id == classId ? 'selected' : ''}><c:out value="${c.name}"/></option>
                    </c:forEach>
                </select>
                <select name="sectionId" class="form-select" data-filter-source="filterClass" data-autosubmit>
                    <option value="">All ${terms.sections.toLowerCase()}</option>
                    <c:forEach var="s" items="${sections}">
                        <option value="${s.id}" data-parent="${s.schoolClass.id}" ${s.id == sectionId ? 'selected' : ''}><c:out value="${s.displayName}"/></option>
                    </c:forEach>
                </select>
                <select name="status" class="form-select" data-autosubmit>
                    <option value="">Any status</option>
                    <c:forEach var="st" items="${statuses}">
                        <option value="${st}" ${st == status ? 'selected' : ''}><c:out value="${st}"/></option>
                    </c:forEach>
                </select>
                <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
            </form>
            <div class="d-flex gap-2">
                <a class="btn btn-outline-success" href="<c:url value='/students/export'/>?<c:out value='${filterQuery}'/>"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
                <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                    <a class="btn btn-primary" href="<c:url value='/students/new'/>"><i class="bi bi-person-plus me-1"></i>New admission</a>
                </sec:authorize>
            </div>
        </div>

        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th><ui:sortLink field="admissionNo" label="Adm. no" baseUrl="/students" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="firstName" label="Student" baseUrl="/students" sort="${sort}" query="${filterQuery}"/></th>
                    <th>${terms.unit}</th>
                    <th><ui:sortLink field="rollNumber" label="Roll" baseUrl="/students" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Parent</th>
                    <th><ui:sortLink field="admissionDate" label="Admitted" baseUrl="/students" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="status" label="Status" baseUrl="/students" sort="${sort}" query="${filterQuery}"/></th>
                    <th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="s" items="${students.content}">
                    <tr>
                        <td class="fw-semibold"><c:out value="${s.admissionNo}"/></td>
                        <td>
                            <div class="ss-person">
                                <img src="<c:url value='${not empty s.photoUrl ? s.photoUrl : branding.studentPlaceholderUrl}'/>" alt="">
                                <div>
                                    <a href="<c:url value='/students/${s.id}'/>" class="fw-semibold text-decoration-none"><c:out value="${s.fullName}"/></a>
                                    <div class="small text-secondary"><c:out value="${s.gender}"/> &middot; DOB <c:out value="${s.dateOfBirth}"/></div>
                                </div>
                            </div>
                        </td>
                        <td><c:out value="${s.section.displayName}"/></td>
                        <td><c:out value="${s.rollNumber}"/></td>
                        <td>
                            <c:if test="${not empty s.parent}">
                                <c:out value="${s.parent.displayName}"/>
                                <div class="small text-secondary"><c:out value="${s.parent.primaryPhone}"/></div>
                            </c:if>
                        </td>
                        <td><c:out value="${s.admissionDate}"/></td>
                        <td><ui:statusBadge value="${s.status}"/></td>
                        <td class="text-end text-nowrap">
                            <a class="btn btn-sm btn-light" href="<c:url value='/students/${s.id}'/>" title="View"><i class="bi bi-eye"></i></a>
                            <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                                <a class="btn btn-sm btn-light" href="<c:url value='/students/${s.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                            </sec:authorize>
                            <sec:authorize access="hasRole('OWNER')">
                                <form method="post" action="<c:url value='/students/${s.id}/delete'/>" class="d-inline"
                                      data-confirm="Delete student <c:out value='${s.fullName}'/>? This cannot be undone.">
                                    <sec:csrfInput/>
                                    <button type="submit" class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button>
                                </form>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${students.totalElements == 0}">
                <div class="ss-empty"><i class="bi bi-search"></i>No students match your filters.</div>
            </c:if>
        </div>
        <ui:pagination page="${students}" baseUrl="/students" query="${pageQuery}"/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
