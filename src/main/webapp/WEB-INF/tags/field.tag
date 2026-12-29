<%@ tag description="Bootstrap form field bound with Spring form tags (must be used inside form:form)" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="path" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="type" required="false" description="text, number, date, email, tel, password, time, textarea" %>
<%@ attribute name="required" required="false" type="java.lang.Boolean" %>
<%@ attribute name="col" required="false" description="Bootstrap column class, default col-md-6" %>
<%@ attribute name="placeholder" required="false" %>
<%@ attribute name="help" required="false" %>
<%@ attribute name="step" required="false" %>
<%@ attribute name="maxlength" required="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<c:set var="t" value="${empty pageScope.type ? 'text' : pageScope.type}"/>
<div class="${empty col ? 'col-md-6' : col}">
    <form:label path="${path}" cssClass="form-label ${required ? 'required' : ''}"><c:out value="${label}"/></form:label>
    <c:choose>
        <c:when test="${t == 'textarea'}">
            <form:textarea path="${path}" cssClass="form-control" cssErrorClass="form-control is-invalid" rows="3"
                           placeholder="${placeholder}" required="${required ? 'required' : null}" maxlength="${maxlength}"/>
        </c:when>
        <c:when test="${t == 'password'}">
            <form:password path="${path}" cssClass="form-control" cssErrorClass="form-control is-invalid"
                           placeholder="${placeholder}" autocomplete="new-password" maxlength="${maxlength}"/>
        </c:when>
        <c:otherwise>
            <form:input path="${path}" type="${t}" cssClass="form-control" cssErrorClass="form-control is-invalid"
                        placeholder="${placeholder}" required="${required ? 'required' : null}" step="${step}" maxlength="${maxlength}"/>
        </c:otherwise>
    </c:choose>
    <form:errors path="${path}" cssClass="invalid-feedback d-block" element="div"/>
    <c:if test="${not empty help}"><div class="form-text"><c:out value="${help}"/></div></c:if>
</div>
