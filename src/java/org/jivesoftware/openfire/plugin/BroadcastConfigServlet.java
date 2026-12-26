/*
 * Copyright (C) 2024-2026 Ignite Realtime Foundation. All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jivesoftware.openfire.plugin;

import org.apache.logging.log4j.util.Strings;
import org.jivesoftware.openfire.XMPPServer;
import org.jivesoftware.util.CookieUtils;
import org.jivesoftware.util.ParamUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xmpp.packet.JID;

import javax.servlet.ServletException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Backs the admin console page on which the settings of the Broadcast plugin can be viewed and changed.
 */
public class BroadcastConfigServlet extends HttpServlet
{
    private static final Logger Log = LoggerFactory.getLogger(BroadcastConfigServlet.class);

    /**
     * Name of the cookie, parameter and attribute that hold the value used to protect against cross-site request forgery.
     */
    public static final String CSRF = "csrfval"; // 'csrf' is used by the generic protection that's in place in newer versions of Openfire.

    /**
     * Name of the request attribute that holds the errors to be shown on the page.
     */
    public static final String ERRORS = "errors";

    /**
     * Shows the page with the current settings.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException
    {
        final String csrfParam = org.jivesoftware.util.StringUtils.randomString(15);
        CookieUtils.setCookie(request, response, CSRF, csrfParam, -1);
        request.setAttribute(CSRF, csrfParam);

        setDefaultAttributeValues(request);

        final Map<String, Object> errors = new HashMap<>();
        request.setAttribute(ERRORS, errors);

        request.getRequestDispatcher("broadcast-config-page.jsp").forward(request, response);
    }

    /**
     * Saves the submitted settings, or shows the page again when they cannot be saved.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException
    {
        // In case this errors out, ensure that at least the default values are set.
        setDefaultAttributeValues(request);

        final Map<String, Object> errors = new HashMap<>();
        request.setAttribute(ERRORS, errors);

        final Cookie csrfCookie = CookieUtils.getCookie(request, CSRF);
        String csrfParam = ParamUtils.getParameter(request, CSRF);
        if (csrfCookie == null || csrfParam == null || !csrfCookie.getValue().equals(csrfParam)) {
            errors.put(CSRF, CSRF);
        } else {
            // Validate input
            errors.putAll(validateInput(request));

            // When there are no input validation errors, process the input.
            if (errors.isEmpty()) {
                errors.putAll(processInput(request));

                // When there are no processing errors, redirect to the success page.
                if (errors.isEmpty()) {
                    response.sendRedirect("broadcast-config.jsp?success=true");
                    return;
                }
            }

            // Errors were detected.

            // If the user has already provided data (eg: a form was submitted that triggered some kind of validation
            // error) then set the user-input back on the request scope. This way, the end-user does not have to fill
            // out everything again. Beware to NOT do this on an CSRF error, is that might signal that an attacker is
            // trying to inject malicious values.
            setUserProvidedAttributeValues(request);
        }

        Log.debug("Not saving the submitted settings, as these checks failed: {}", errors.keySet());

        // Errors were detected. Forward the user back to the input-providing page.
        csrfParam = org.jivesoftware.util.StringUtils.randomString(15);
        CookieUtils.setCookie(request, response, CSRF, csrfParam, -1);
        request.setAttribute(CSRF, csrfParam);

        request.getRequestDispatcher("broadcast-config-page.jsp").forward(request, response);
    }

    /**
     * Sets values for all request attributes that are generically used by most/all requests (both GET and POST). This
     * typically includes data that is used by the JSP page to render lists of options that an end-user can select from,
     * as well as data that is needed to render the pages, that may include static data, or data representing the
     * pre-existing state.
     *
     * Some attribute values set by this method may be overridden by an invocation of {@link #setUserProvidedAttributeValues(HttpServletRequest)}
     */
    protected void setDefaultAttributeValues(HttpServletRequest request)
    {
        final BroadcastPlugin plugin = (BroadcastPlugin) XMPPServer.getInstance().getPluginManager().getPluginByName("Broadcast").get();
        request.setAttribute("xmppDomainName", XMPPServer.getInstance().getServerInfo().getXMPPDomain());
        request.setAttribute("serviceName", plugin.SERVICE_NAME.getValue());
        request.setAttribute("serviceNamePlaceholder", plugin.SERVICE_NAME.getDefaultDisplayValue());
        request.setAttribute("disableGroupPermissions", plugin.DISABLE_GROUP_PERMISSIONS.getValue());
        request.setAttribute("allowedUsers", plugin.ALLOWED_USERS.getValue());
        request.setAttribute("groupMembersAllowed", plugin.GROUP_MEMBERS_ALLOWED.getValue());
        request.setAttribute("all2offline", plugin.ALL2OFFLINE.getValue());
        request.setAttribute("messagePrefix", plugin.MESSAGE_PREFIX.getValue());
    }

    /**
     * Sets values for request attributes based on user-provided input. This typically overrides attribute values set by
     * {@link #setDefaultAttributeValues(HttpServletRequest)} when a request, that contained user-provided input, had a
     * (validation) issue causing it to error. The attribute values set in this method are intended to be presented back
     * to the end user, so that the user does not have to fill out everything again (and instead needs to only correct
     * any mistake that was made).
     */
    protected void setUserProvidedAttributeValues(HttpServletRequest request)
    {
        // Checkboxes that are unchecked do not register as a parameter. Thus, if the parameter is absent, then the user unchecked the checkbox!
        request.setAttribute("serviceName", ParamUtils.getStringParameter(request,"serviceName", null));
        request.setAttribute("disableGroupPermissions", ParamUtils.getBooleanParameter(request, "disableGroupPermissions", false));
        request.setAttribute("allowedUsers", toList(ParamUtils.getParameter(request, "allowedUsers")));
        request.setAttribute("groupMembersAllowed", ParamUtils.getBooleanParameter(request, "groupMembersAllowed", false));
        request.setAttribute("all2offline", ParamUtils.getBooleanParameter(request, "all2offline", false));
        request.setAttribute("messagePrefix", ParamUtils.getStringParameter(request,"messagePrefix", null));
    }

    /**
     * Validates user-provided input. For every validation issue, an entry is added to the returned map.
     *
     * @return A map of validation errors (can be empty, must not be null).
     */
    protected Map<String, Object> validateInput(HttpServletRequest request)
    {
        final Map<String, Object> errors = new HashMap<>();

        try {
            final JID address = new JID(ParamUtils.getStringParameter(request,"serviceName", null) + "." + XMPPServer.getInstance().getServerInfo().getXMPPDomain());
            if (address.getNode() != null || address.getResource() != null) {
                // The name contains a '@' or '/', which makes it something other than the name of a (sub)domain.
                errors.put("serviceName", "invalid");
            }
        } catch (Exception e) {
            errors.put("serviceName", "invalid");
        }

        try {
            for (String value : toList(ParamUtils.getParameter(request, "allowedUsers"))) {
                if (value.contains("@")) {
                    new JID(value);
                } else {
                    XMPPServer.getInstance().createJID(value, null);
                }
            }
        } catch (Exception e) {
            errors.put("allowedUsers", "invalid-jid");
        }
        return errors;
    }


    /**
     * Processes user-provided input (which is assumed to be validated before this method is invoked).
     *
     * Implementations of this method typically persist changes requested by an end-user.
     *
     * When input cannot be processed, errors must be added to the map that is returned by this method. A non-empty
     * return value is indicative of a processing problem, while an empty map signifies success.
     *
     * @return A map of errors (can be empty, must not be null).
     */
    protected Map<String, Object> processInput(HttpServletRequest request)
    {
        final Map<String, Object> errors = new HashMap<>();

        final String serviceName = ParamUtils.getStringParameter(request,"serviceName", null);
        final boolean disableGroupPermissions = ParamUtils.getBooleanParameter(request, "disableGroupPermissions", false);
        final List<JID> allowedUsers = toList(ParamUtils.getParameter(request, "allowedUsers")).stream().map(v->v.contains("@") ? new JID(v) : XMPPServer.getInstance().createJID(v, null)).collect(Collectors.toList());
        final boolean groupMembersAllowed = ParamUtils.getBooleanParameter(request, "groupMembersAllowed", false);
        final boolean all2offline = ParamUtils.getBooleanParameter(request, "all2offline", false);
        final String messagePrefix = ParamUtils.getStringParameter(request,"messagePrefix", null);

        final BroadcastPlugin plugin = (BroadcastPlugin) XMPPServer.getInstance().getPluginManager().getPluginByName("Broadcast").get();
        plugin.SERVICE_NAME.setValue(serviceName);
        plugin.DISABLE_GROUP_PERMISSIONS.setValue(disableGroupPermissions);
        plugin.ALLOWED_USERS.setValue(allowedUsers);
        if (!disableGroupPermissions) {
            // When anyone can broadcast to a group, this checkbox is disabled. Browsers do not submit disabled fields: keep the existing value.
            plugin.GROUP_MEMBERS_ALLOWED.setValue(groupMembersAllowed);
        }
        plugin.ALL2OFFLINE.setValue(all2offline);
        plugin.MESSAGE_PREFIX.setValue(messagePrefix);

        return errors;
    }

    /**
     * Creates a list of strings from a comma-separated value.
     *
     * @param value the comma-separated value to be turned into a list
     * @return A list of values
     */
    public static List<String> toList(final String value) {
        return Arrays.stream((value == null ? "": value).trim().split("[\\s,]+"))
            .filter(Objects::nonNull)
            .filter(Strings::isNotEmpty)
            .collect(Collectors.toList());
    }
}
