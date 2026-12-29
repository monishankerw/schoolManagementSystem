<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="Library"/>
<c:set var="activeMenu" value="library"/>
<c:set var="libraryTab" value="books"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/library/nav.jspf" %>

<c:if test="${overdueCount > 0}">
    <div class="alert alert-warning d-flex align-items-center gap-2">
        <i class="bi bi-exclamation-triangle"></i>
        <span><strong>${overdueCount}</strong> book(s) are overdue.</span>
        <a class="ms-auto btn btn-sm btn-outline-dark" href="<c:url value='/library/issues?overdue=true'/>">View overdue</a>
    </div>
</c:if>

<div class="card">
    <div class="card-body">
        <div class="ss-toolbar">
            <form method="get" action="<c:url value='/library/books'/>" role="search">
                <input type="search" name="q" value="<c:out value='${q}'/>" class="form-control" placeholder="Title, author or ISBN" style="min-width:220px">
                <select name="category" class="form-select" data-autosubmit>
                    <option value="">All categories</option>
                    <c:forEach var="cat" items="${categories}">
                        <option value="<c:out value='${cat}'/>" ${cat == category ? 'selected' : ''}><c:out value="${cat}"/></option>
                    </c:forEach>
                </select>
                <button class="btn btn-outline-primary" type="submit"><i class="bi bi-search"></i></button>
            </form>
            <div class="d-flex gap-2">
                <a class="btn btn-outline-success" href="<c:url value='/library/books/export'/>?<c:out value='${filterQuery}'/>"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
                <sec:authorize access="hasAnyRole('OWNER','LIBRARIAN')">
                    <a class="btn btn-primary" href="<c:url value='/library/books/new'/>"><i class="bi bi-plus-lg me-1"></i>Add book</a>
                </sec:authorize>
            </div>
        </div>

        <div class="table-responsive">
            <table class="table table-hover align-middle">
                <thead>
                <tr>
                    <th><ui:sortLink field="title" label="Title" baseUrl="/library/books" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="author" label="Author" baseUrl="/library/books" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="isbn" label="ISBN" baseUrl="/library/books" sort="${sort}" query="${filterQuery}"/></th>
                    <th><ui:sortLink field="category" label="Category" baseUrl="/library/books" sort="${sort}" query="${filterQuery}"/></th>
                    <th>Rack</th>
                    <th class="text-end"><ui:sortLink field="availableCopies" label="Available" baseUrl="/library/books" sort="${sort}" query="${filterQuery}"/></th>
                    <th class="text-end">Price</th>
                    <th class="text-end">Actions</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="b" items="${books.content}">
                    <tr>
                        <td>
                            <div class="fw-semibold"><c:out value="${b.title}"/></div>
                            <div class="small text-secondary"><c:out value="${b.publisher}"/><c:if test="${not empty b.edition}"> &middot; <c:out value="${b.edition}"/></c:if><c:if test="${not empty b.publishedYear}"> &middot; ${b.publishedYear}</c:if></div>
                        </td>
                        <td><c:out value="${b.author}"/></td>
                        <td class="text-nowrap"><c:out value="${b.isbn}"/></td>
                        <td><c:out value="${b.category}"/></td>
                        <td><c:out value="${b.rackNumber}"/></td>
                        <td class="text-end">
                            <span class="badge rounded-pill ${b.availableCopies > 0 ? 'text-bg-success' : 'text-bg-danger'}">${b.availableCopies} / ${b.totalCopies}</span>
                        </td>
                        <td class="text-end text-nowrap"><c:if test="${not empty b.price}">&#8377;<fmt:formatNumber value="${b.price}" minFractionDigits="2"/></c:if></td>
                        <td class="text-end text-nowrap">
                            <sec:authorize access="hasAnyRole('OWNER','LIBRARIAN')">
                                <c:if test="${b.availableCopies > 0}">
                                    <a class="btn btn-sm btn-light" href="<c:url value='/library/issue?bookId=${b.id}'/>" title="Issue"><i class="bi bi-box-arrow-up-right"></i></a>
                                </c:if>
                                <a class="btn btn-sm btn-light" href="<c:url value='/library/books/${b.id}/edit'/>" title="Edit"><i class="bi bi-pencil"></i></a>
                                <form method="post" action="<c:url value='/library/books/${b.id}/delete'/>" class="d-inline"
                                      data-confirm="Delete the book &quot;<c:out value='${b.title}'/>&quot;? This cannot be undone.">
                                    <sec:csrfInput/>
                                    <button type="submit" class="btn btn-sm btn-light text-danger" title="Delete"><i class="bi bi-trash"></i></button>
                                </form>
                            </sec:authorize>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${books.totalElements == 0}">
                <div class="ss-empty"><i class="bi bi-book"></i>No books match your filters.</div>
            </c:if>
        </div>
        <ui:pagination page="${books}" baseUrl="/library/books" query="${pageQuery}"/>
    </div>
</div>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
