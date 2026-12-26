<%--@elvariable id="csrf" type="java.lang.String"--%>
<%--@elvariable id="csrfval" type="java.lang.String"--%>
<%--@elvariable id="errors" type="java.util.Map<java.lang.String,java.lang.Object>"--%>
<%--@elvariable id="xmppDomainName" type="java.lang.String"--%>
<%--@elvariable id="serviceName" type="java.lang.String"--%>
<%--@elvariable id="serviceNamePlaceholder" type="java.lang.String"--%>
<%--@elvariable id="disableGroupPermissions" type="java.lang.Boolean"--%>
<%--@elvariable id="allowedUsers" type="java.util.List<org.xmpp.packet.JID>"--%>
<%--@elvariable id="groupMembersAllowed" type="java.lang.Boolean"--%>
<%--@elvariable id="all2offline" type="java.lang.Boolean"--%>
<%--@elvariable id="messagePrefix" type="java.lang.String"--%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn" %>
<%@ taglib uri="admin" prefix="admin" %>
<html>
<head>
    <title><fmt:message key="plugin.broadcast.config.title"/></title>
    <meta name="pageID" content="plugin-broadcast-config"/>
</head>
<body>

<c:choose>
    <c:when test="${not empty errors}">
        <c:forEach items="${errors}" var="errorEntry">
            <admin:infobox type="error">
                <c:choose>
                    <c:when test="${errorEntry.key eq 'csrf' or errorEntry.key eq 'csrfval'}">
                        <fmt:message key="global.csrf.failed" />
                    </c:when>
                    <c:when test="${errorEntry.key eq 'serviceName'}">
                        <fmt:message key="plugin.broadcast.config.errors.serviceName" />
                    </c:when>
                    <c:when test="${errorEntry.key eq 'allowedUsers'}">
                        <fmt:message key="plugin.broadcast.config.errors.allowedUsers" />
                    </c:when>
                    <c:otherwise>
                        <fmt:message key="plugin.broadcast.config.errors.generic" /> (<c:out value="${errorEntry.key}"/>)
                    </c:otherwise>
                </c:choose>
            </admin:infobox>
        </c:forEach>
    </c:when>
    <c:when test="${param.success}">
        <admin:infobox type="success">
            <fmt:message key="plugin.broadcast.config.successful-save"/>
        </admin:infobox>
    </c:when>
</c:choose>

<p>
    <fmt:message key="plugin.broadcast.config.info" />
</p>
<p>
    <fmt:message key="plugin.broadcast.config.usage">
        <fmt:param><c:out value="${xmppDomainName}"/></fmt:param>
        <fmt:param><c:out value="${empty serviceName ? serviceNamePlaceholder : serviceName}"/></fmt:param>
    </fmt:message>
</p>

<form action="broadcast-config.jsp" method="post">
    <input type="hidden" name="csrf" value="${fn:escapeXml(csrf)}"/>
    <input type="hidden" name="csrfval" value="${fn:escapeXml(csrfval)}"/>

    <c:set var="globaltitle"><fmt:message key="plugin.broadcast.config.global.title" /></c:set>
    <admin:contentBox title="${globaltitle}">
        <div>
            <table>
                <tbody>
                <tr>
                    <td class="c1">
                        <label for="serviceName" class="jive-label"><fmt:message key="plugin.broadcast.config.serviceName" /></label>
                        <br>
                        <fmt:message key="plugin.broadcast.config.serviceName.description"/>
                    </td>
                    <td>
                        <input type="text" name="serviceName" id="serviceName" placeholder="${fn:escapeXml(serviceNamePlaceholder)}" value="${fn:escapeXml(serviceName)}">
                    </td>
                </tr>
                <tr>
                    <td class="c1">
                        <label for="messagePrefix" class="jive-label"><fmt:message key="plugin.broadcast.config.messagePrefix" /></label>
                        <br>
                        <fmt:message key="plugin.broadcast.config.messagePrefix.description"/>
                    </td>
                    <td>
                        <input type="text" size="60" name="messagePrefix" id="messagePrefix" value="${fn:escapeXml(messagePrefix)}">
                    </td>
                </tr>
                <tr>
                    <td class="c1" colspan="2">
                        <input type="checkbox" id="all2offline" name="all2offline" ${all2offline ? 'checked' : ''}>
                        <label for="all2offline" style="display: unset"><fmt:message key="plugin.broadcast.config.all2offline"/></label>
                    </td>
                </tr>
                <tr>
                    <td class="c1" colspan="2">
                        <label for="allowedUsers"><fmt:message key="plugin.broadcast.config.allowedUsers"><fmt:param><c:out value="${xmppDomainName}"/></fmt:param></fmt:message></label>
                        <br/>
                        <textarea id="allowedUsers" name="allowedUsers" cols="80" rows="5"><c:forEach items="${allowedUsers}" var="allowedUser" varStatus="status"><c:out value="${allowedUser}"/><c:if test="${not status.last}">, </c:if></c:forEach></textarea>
                    </td>
                </tr>
                </tbody>
            </table>
        </div>
    </admin:contentBox>

    <c:set var="grouptitle"><fmt:message key="plugin.broadcast.config.group.title" /></c:set>
    <admin:contentBox title="${grouptitle}">
        <div>
            <table>
                <tbody>
                <tr>
                    <td class="c1">
                        <input type="checkbox" id="disableGroupPermissions" name="disableGroupPermissions" ${disableGroupPermissions ? 'checked' : ''} onchange="document.getElementById('groupMembersAllowed').disabled = this.checked; if (this.checked) document.getElementById('groupMembersAllowed').checked = true">
                        <label for="disableGroupPermissions" style="display: unset"><fmt:message key="plugin.broadcast.config.disableGroupPermissions"/></label>
                    </td>
                </tr>
                <tr>
                    <td class="c1">
                        <input type="checkbox" id="groupMembersAllowed" name="groupMembersAllowed" ${groupMembersAllowed or disableGroupPermissions ? 'checked' : ''} ${disableGroupPermissions ? 'disabled' : ''}>
                        <label for="groupMembersAllowed" style="display: unset"><fmt:message key="plugin.broadcast.config.groupMembersAllowed"/></label>
                    </td>
                </tr>
                </tbody>
            </table>
        </div>
    </admin:contentBox>

    <input type="submit" value="<fmt:message key="global.save_changes" />">
</form>

</body>
</html>
