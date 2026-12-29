<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ attribute name="code" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- The sign-in address of one school, to pass on with a new login. --%>
<c:set var="r" value="${pageContext.request}"/>
<c:url var="path" value="/school/${code}/login"/>
<c:set var="port" value="${r.serverPort == 80 or r.serverPort == 443 ? '' : ':'.concat(r.serverPort)}"/>
Sign in at <a href="<c:out value='${path}'/>" class="alert-link"><c:out value="${r.scheme}://${r.serverName}${port}${path}"/></a>
