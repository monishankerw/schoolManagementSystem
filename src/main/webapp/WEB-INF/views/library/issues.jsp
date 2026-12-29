<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Library issue register"/>
<c:set var="activeMenu" value="library"/>
<c:set var="libraryTab" value="${overdue ? 'overdue' : 'issues'}"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/library/nav.jspf" %>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/library/issues'/>" role="search">
                <input type="search" name="q" value="<c:out value='${q}'/>" class="form-control" placeholder="Book, ISBN or borrower" style="min-width:220px">
                <select name="status" class="form-select" data-autosubmit>
                    <option value="">Any status</option>
                    <c:forEach var="st" items="${statuses}">
                        <option value="${st}" ${st == status ? 'selected' : ''}><c:out value="${st}"/></option>
                    </c:forEach>
                </select>
                <div class="form-check ms-1">
                    <input class="form-check-input" type="checkbox" name="overdue" value="true" id="overdueOnly" ${overdue ? 'checked' : ''} data-autosubmit>
                    <label class="form-check-label" for="overdueOnly">Overdue only</label>
                </div>
                <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
            </form>
            <sec:authorize access="hasAnyRole('OWNER','LIBRARIAN')">
                <a class="btn btn-primary" href="<c:url value='/library/issue'/>"><i class="bi bi-box-arrow-up-right me-1"></i>Issue a book</a>
            </sec:authorize>
        </div>

        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th>Book</th>
                    <th>Borrower</th>
                    <th><ui:sortLink field="issueDate" label="Issued" baseUrl="/library/issues" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="dueDate" label="Due" baseUrl="/library/issues" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="returnDate" label="Returned" baseUrl="/library/issues" sort="${sort}" query="${filterQuery}"/></th>
                    <th class="text-end"><ui:sortLink field="fineAmount" label="Fine" baseUrl="/library/issues" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="status" label="Status" baseUrl="/library/issues" sort="${sort}" query="${filterQuery}"/></th>
                    <th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="i" items="${issues.content}">
                    <c:set var="isIssued" value="${i.status.toString() == 'ISSUED'}"/>
                    <c:set var="isLate" value="${isIssued and i.dueDate.isBefore(today)}"/>
                    <tr class="${isLate ? 'table-danger' : ''}">
                        <td>
                            <div class="fw-semibold"><c:out value="${i.book.title}"/></div>
                            <div class="small text-secondary"><c:out value="${i.book.isbn}"/></div>
                        </td>
                        <td>
                            <c:out value="${i.borrowerName}"/>
                            <div class="small text-secondary">
                                <c:choose>
                                    <c:when test="${not empty i.student}">Student &middot; <c:out value="${i.student.admissionNo}"/></c:when>
                                    <c:otherwise>Staff &middot; <c:out value="${i.employee.employeeCode}"/></c:otherwise>
                                </c:choose>
                            </div>
                        </td>
                        <td class="text-nowrap"><c:out value="${i.issueDate}"/></td>
                        <td class="text-nowrap">
                            <c:out value="${i.dueDate}"/>
                            <c:if test="${isLate}"><span class="badge text-bg-danger ms-1">Overdue</span></c:if>
                        </td>
                        <td class="text-nowrap"><c:out value="${empty i.returnDate ? '-' : i.returnDate}"/></td>
                        <td class="text-end text-nowrap">
                            <c:choose>
                                <c:when test="${i.fineAmount > 0}">
                                    &#8377;<fmt:formatNumber value="${i.fineAmount}" minFractionDigits="2"/>
                                    <div class="small ${i.finePaid ? 'text-success' : 'text-danger'}">${i.finePaid ? 'Paid' : 'Unpaid'}</div>
                                </c:when>
                                <c:otherwise>-</c:otherwise>
                            </c:choose>
                        </td>
                        <td><ui:statusBadge value="${i.status}"/></td>
                        <td class="text-end text-nowrap">
                            <sec:authorize access="hasAnyRole('OWNER','LIBRARIAN')">
                                <c:if test="${isIssued}">
                                    <form method="post" action="<c:url value='/library/issues/${i.id}/return'/>" class="d-inline"
                                          data-confirm="Record the return of &quot;<c:out value='${i.book.title}'/>&quot;? Any late fine is calculated automatically.">
                                        <sec:csrfInput/>
                                        <button type="submit" class="btn btn-sm btn-light text-success" title="Return"><i class="bi bi-box-arrow-in-down-left"></i></button>
                                    </form>
                                    <form method="post" action="<c:url value='/library/issues/${i.id}/lost'/>" class="d-inline"
                                          data-confirm="Mark &quot;<c:out value='${i.book.title}'/>&quot; as lost? The book price is charged as the fine.">
                                        <sec:csrfInput/>
                                        <button type="submit" class="btn btn-sm btn-light text-danger" title="Mark lost"><i class="bi bi-x-octagon"></i></button>
                                    </form>
                                </c:if>
                                <c:if test="${not isIssued and i.fineAmount > 0 and not i.finePaid}">
                                    <form method="post" action="<c:url value='/library/issues/${i.id}/fine-paid'/>" class="d-inline"
                                          data-confirm="Confirm that the fine has been collected?">
                                        <sec:csrfInput/>
                                        <button type="submit" class="btn btn-sm btn-light text-primary" title="Mark fine paid"><i class="bi bi-cash-coin"></i></button>
                                    </form>
                                </c:if>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${issues.totalElements == 0}">
                <div class="ss-empty"><i class="bi bi-journal-x"></i>No issue records match your filters.</div>
            </c:if>
        </div>
        <ui:pagination page="${issues}" baseUrl="/library/issues" query="${pageQuery}"/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
