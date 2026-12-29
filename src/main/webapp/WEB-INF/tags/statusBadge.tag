<%@ tag description="Coloured badge for enum status values" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="value" required="true" type="java.lang.Object" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- Compare on the string form: EL would otherwise try to coerce every literal into the enum type. --%>
<c:set var="v" value="${empty value ? '' : value.toString()}"/>
<c:set var="cls" value="secondary"/>
<c:choose>
    <c:when test="${v == 'ACTIVE' or v == 'PRESENT' or v == 'SUCCESS' or v == 'PASS' or v == 'RETURNED' or v == 'APPROVED' or v == 'SENT' or v == 'true'}"><c:set var="cls" value="success"/></c:when>
    <c:when test="${v == 'ABSENT' or v == 'CANCELLED' or v == 'FAIL' or v == 'LOST' or v == 'TERMINATED' or v == 'REJECTED' or v == 'FAILED'}"><c:set var="cls" value="danger"/></c:when>
    <c:when test="${v == 'LATE' or v == 'HALF_DAY' or v == 'ISSUED' or v == 'PENDING' or v == 'ON_LEAVE' or v == 'LEAVE' or v == 'PROCESSING'}"><c:set var="cls" value="warning"/></c:when>
    <c:when test="${v == 'TRANSFERRED' or v == 'ALUMNI' or v == 'RESIGNED' or v == 'INACTIVE'}"><c:set var="cls" value="info"/></c:when>
</c:choose>
<span class="badge rounded-pill text-bg-${cls}"><c:out value="${v == 'true' ? 'Yes' : (v == 'false' ? 'No' : fn:replace(v, '_', ' '))}"/></span>
