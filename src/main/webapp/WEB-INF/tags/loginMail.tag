<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Below the passwords of new logins: who gets an email. --%>
<c:forEach var="note" items="${requestScope.mailNotes}">
    <div class="small mt-1"><i class="bi bi-envelope me-1"></i><c:out value="${note}"/></div>
</c:forEach>
