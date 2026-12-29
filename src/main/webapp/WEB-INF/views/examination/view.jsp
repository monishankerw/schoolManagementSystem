<%@ include file="/WEB-INF/views/common/taglibs.jspf" %>
<c:set var="pageTitle" value="${exam.name}"/>
<c:set var="activeMenu" value="exams"/>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="card mb-3">
    <div class="card-body d-flex flex-wrap justify-content-between align-items-center gap-3">
        <div>
            <h4 class="mb-1"><c:out value="${exam.name}"/></h4>
            <div class="text-secondary">
                <c:out value="${exam.schoolClass.name}"/> &middot; <c:out value="${exam.academicYear.name}"/> &middot;
                <c:out value="${fn:replace(exam.examType.name(), '_', ' ')}"/> &middot;
                <c:out value="${exam.startDate}"/> &ndash; <c:out value="${exam.endDate}"/>
            </div>
        </div>
        <div class="d-flex flex-wrap gap-2 ss-no-print">
            <c:choose>
                <c:when test="${exam.published}">
                    <span class="badge rounded-pill text-bg-success align-self-center">Results published</span>
                    <a class="btn btn-outline-success" href="<c:url value='/exams/${exam.id}/results/export'/>"><i class="bi bi-file-earmark-excel me-1"></i>Excel</a>
                    <sec:authorize access="hasRole('OWNER')">
                        <form method="post" action="<c:url value='/exams/${exam.id}/unpublish'/>" data-confirm="Unpublish results? Students will no longer see them until republished.">
                            <sec:csrfInput/>
                            <button type="submit" class="btn btn-outline-danger"><i class="bi bi-arrow-counterclockwise me-1"></i>Unpublish</button>
                        </form>
                    </sec:authorize>
                </c:when>
                <c:otherwise>
                    <sec:authorize access="hasAnyRole('OWNER','PRINCIPAL')">
                        <a class="btn btn-light" href="<c:url value='/exams/${exam.id}/edit'/>"><i class="bi bi-pencil me-1"></i>Edit</a>
                        <form method="post" action="<c:url value='/exams/${exam.id}/publish'/>" data-confirm="Publish results? Marks will be locked and students and parents notified.">
                            <sec:csrfInput/>
                            <button type="submit" class="btn btn-success"><i class="bi bi-megaphone me-1"></i>Publish results</button>
                        </form>
                    </sec:authorize>
                </c:otherwise>
            </c:choose>
            <a class="btn btn-light" href="<c:url value='/exams'/>">Back</a>
        </div>
    </div>
</div>

<div class="card mb-3">
    <div class="card-header"><i class="bi bi-journal-check me-2"></i>Subjects &amp; marks entry</div>
    <div class="card-body">
        <div class="table-responsive">
            <table class="table align-middle">
                <thead><tr><th>Subject</th><th>Code</th><th class="text-end">Max / pass</th><th>Marks entered</th><th class="text-end">Action</th></tr></thead>
                <tbody>
                <c:forEach var="st" items="${subjectStatus}">
                    <tr>
                        <td class="fw-semibold"><c:out value="${st.subject.name}"/></td>
                        <td><c:out value="${st.subject.code}"/></td>
                        <td class="text-end"><fmt:formatNumber value="${st.subject.maxMarks}" maxFractionDigits="2"/> / <fmt:formatNumber value="${st.subject.passMarks}" maxFractionDigits="2"/></td>
                        <td>
                            <span class="badge rounded-pill text-bg-${st.complete ? 'success' : (st.entered > 0 ? 'warning' : 'secondary')}">${st.entered} / ${st.total}</span>
                        </td>
                        <td class="text-end">
                            <a class="btn btn-sm ${exam.published ? 'btn-light' : 'btn-primary'}" href="<c:url value='/exams/${exam.id}/marks?subjectId=${st.subject.id}'/>">
                                <i class="bi ${exam.published ? 'bi-eye' : 'bi-pencil-square'} me-1"></i>${exam.published ? 'View' : 'Enter marks'}</a>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
            <c:if test="${empty subjectStatus}">
                <div class="ss-empty"><i class="bi bi-journal"></i>No subjects configured for this ${terms.unit.toLowerCase()}.</div>
            </c:if>
        </div>
    </div>
</div>

<c:if test="${exam.published}">
    <div class="row g-3">
        <div class="col-lg-8">
            <div class="card">
                <div class="card-header d-flex justify-content-between">
                    <span><i class="bi bi-trophy me-2"></i>Results</span>
                    <span class="small text-secondary">Passed ${passedCount} &middot; Failed ${failedCount}</span>
                </div>
                <div class="card-body">
                    <div class="table-responsive">
                        <table class="table table-hover align-middle">
                            <thead><tr><th>Rank</th><th>Student</th><th>${terms.section}</th><th class="text-end">Total</th><th class="text-end">%</th><th>Grade</th><th>Result</th><th class="text-end">Report card</th></tr></thead>
                            <tbody>
                            <c:forEach var="r" items="${results}">
                                <tr>
                                    <td class="fw-bold">${r.classRank}</td>
                                    <td><div class="fw-semibold"><c:out value="${r.student.fullName}"/></div>
                                        <div class="small text-secondary"><c:out value="${r.student.admissionNo}"/></div></td>
                                    <td><c:out value="${r.student.section.displayName}"/></td>
                                    <td class="text-end"><fmt:formatNumber value="${r.totalObtained}" maxFractionDigits="2"/> / <fmt:formatNumber value="${r.totalMax}" maxFractionDigits="2"/></td>
                                    <td class="text-end"><fmt:formatNumber value="${r.percentage}" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td><c:out value="${r.grade}"/></td>
                                    <td><ui:statusBadge value="${r.status}"/></td>
                                    <td class="text-end"><a class="btn btn-sm btn-light" target="_blank" rel="noopener" href="<c:url value='/exams/${exam.id}/report-card/${r.student.id}'/>" title="Report card PDF"><i class="bi bi-file-earmark-pdf"></i></a></td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>
        </div>
        <div class="col-lg-4">
            <div class="card">
                <div class="card-header"><i class="bi bi-bar-chart me-2"></i>Grade distribution</div>
                <div class="card-body" style="height:280px">
                    <canvas data-chart="gradeChartData"></canvas>
                    <script type="application/json" id="gradeChartData">${gradeChartJson}</script>
                </div>
            </div>
        </div>
    </div>
</c:if>
<%@ include file="/WEB-INF/views/common/footer.jspf" %>
