/*
 * Copyright (C) 2026 Ignite Realtime Foundation. All rights reserved.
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

import org.jivesoftware.openfire.SessionManager;
import org.jivesoftware.openfire.XMPPServer;
import org.jivesoftware.openfire.container.PluginManager;
import org.jivesoftware.openfire.group.Group;
import org.jivesoftware.openfire.group.GroupManager;
import org.jivesoftware.openfire.user.UserManager;
import org.jivesoftware.util.JiveGlobals;
import org.jivesoftware.util.SystemProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.xmpp.component.ComponentManager;
import org.xmpp.component.ComponentManagerFactory;
import org.xmpp.packet.JID;
import org.xmpp.packet.Message;
import org.xmpp.packet.Packet;
import org.xmpp.packet.PacketError;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * Verifies the delivery of broadcasts by {@link BroadcastPlugin}.
 */
public class BroadcastPluginTest
{
    private static final String JOHN = "john@example.org";
    private static final String JANE = "jane@example.org";
    private static final String STAFF_BROADCAST = "staff@broadcast.example.org";

    private final List<MockedStatic<?>> staticMocks = new ArrayList<>();
    private final List<String> recipients = new ArrayList<>();
    private GroupManager groupManager;
    private BroadcastPlugin plugin;

    /**
     * Starts a plugin in a mocked server.
     */
    @BeforeEach
    public void startPlugin() throws Exception
    {
        final PluginManager pluginManager = mock(PluginManager.class);
        final XMPPServer server = mock(XMPPServer.class);
        when(server.getPluginManager()).thenReturn(pluginManager);
        mockStaticOf(XMPPServer.class).when(XMPPServer::getInstance).thenReturn(server);
        groupManager = mock(GroupManager.class);
        mockStaticOf(GroupManager.class).when(GroupManager::getInstance).thenReturn(groupManager);
        mockStaticOf(SessionManager.class);
        mockStaticOf(UserManager.class);

        final ComponentManager componentManager = mock(ComponentManager.class);
        when(componentManager.getServerName()).thenReturn("example.org");
        doAnswer(invocation -> {
            final Packet packet = invocation.getArgument(1);
            recipients.add(packet.getTo().toString());
            return null;
        }).when(componentManager).sendPacket(any(), any());
        ComponentManagerFactory.setComponentManager(componentManager);

        plugin = new BroadcastPlugin();
        plugin.initializePlugin(pluginManager, new File("."));
    }

    /**
     * Stops the plugin and removes all global state that was introduced by the test.
     */
    @AfterEach
    public void stopPlugin()
    {
        if (plugin != null) {
            plugin.destroyPlugin();
        }
        SystemProperty.removePropertiesForPlugin("Broadcast");
        ComponentManagerFactory.setComponentManager(null);
        staticMocks.forEach(MockedStatic::close);
    }

    /**
     * Verifies that a message that contains text is broadcast to a group.
     */
    @Test
    public void testMessageWithText() throws Exception
    {
        // Setup test fixture.
        addGroup("staff", JOHN, JANE);

        // Execute system under test.
        plugin.processPacket(createBroadcast(STAFF_BROADCAST));

        // Verify result.
        assertEquals(Arrays.asList(JOHN, JANE), recipients, "Every member of the group should have received the broadcast.");
    }

    /**
     * Verifies that a message without text, such as a typing notification, is not broadcast.
     */
    @Test
    public void testMessageWithoutText() throws Exception
    {
        // Setup test fixture.
        addGroup("staff", JOHN, JANE);
        final Message message = createBroadcast(STAFF_BROADCAST);
        message.setBody(null);
        message.addChildElement("composing", "http://jabber.org/protocol/chatstates");

        // Execute system under test.
        plugin.processPacket(message);

        // Verify result.
        assertEquals(Collections.emptyList(), recipients, "Nothing should have been sent in response to a message without text.");
    }

    /**
     * Verifies that an error is not broadcast, even when it contains text.
     */
    @Test
    public void testErrorMessage() throws Exception
    {
        // Setup test fixture.
        addGroup("staff", JOHN, JANE);
        final Message message = createBroadcast(STAFF_BROADCAST);
        message.setError(PacketError.Condition.service_unavailable);

        // Execute system under test.
        plugin.processPacket(message);

        // Verify result.
        assertEquals(Collections.emptyList(), recipients, "Nothing should have been sent in response to an error.");
    }

    /**
     * Verifies that a group administrator can send a broadcast when regular members cannot.
     */
    @Test
    public void testAdminCanBroadcastWhenMembersAreNotAllowed() throws Exception
    {
        // Setup test fixture.
        addGroupWithAdmin("staff", JOHN, JANE);
        disallowGroupMembers();

        // Execute system under test.
        plugin.processPacket(createBroadcast(STAFF_BROADCAST));

        // Verify result.
        assertTrue(recipients.contains(JANE), "The member of the group should have received the broadcast that was sent by its administrator.");
    }

    /**
     * Verifies that a regular group member cannot send a broadcast when members are not allowed to.
     */
    @Test
    public void testMemberCannotBroadcastWhenMembersAreNotAllowed() throws Exception
    {
        // Setup test fixture.
        addGroupWithAdmin("staff", JANE, JOHN);
        disallowGroupMembers();

        // Execute system under test.
        plugin.processPacket(createBroadcast(STAFF_BROADCAST));

        // Verify result.
        assertEquals(Collections.singletonList(JOHN + "/desktop"), recipients, "Only an error, addressed to the sender, should have been sent.");
    }

    /**
     * Replaces the static methods of a class until the end of the test.
     */
    private <T> MockedStatic<T> mockStaticOf(final Class<T> type)
    {
        final MockedStatic<T> result = mockStatic(type);
        staticMocks.add(result);
        return result;
    }

    /**
     * Adds a group with the provided members to the server.
     */
    private void addGroup(final String name, final String... members) throws Exception
    {
        addGroupWithAdmin(name, null, members);
    }

    /**
     * Adds a group with the provided administrator (which can be null) and members to the server.
     */
    private void addGroupWithAdmin(final String name, final String admin, final String... members) throws Exception
    {
        final Set<JID> admins = admin == null ? Collections.emptySet() : Collections.singleton(new JID(admin));
        final Set<JID> jids = new LinkedHashSet<>();
        for (final String member : members) {
            jids.add(new JID(member));
        }
        final Group group = mock(Group.class);
        when(group.getName()).thenReturn(name);
        when(group.getMembers()).thenReturn(jids);
        when(group.getAdmins()).thenReturn(admins);
        when(group.isUser(any(JID.class))).thenAnswer(invocation -> jids.contains(invocation.<JID>getArgument(0)) || admins.contains(invocation.<JID>getArgument(0)));
        when(groupManager.getGroup(name)).thenReturn(group);
    }

    /**
     * Configures the plugin to not allow regular group members to send broadcasts.
     */
    private void disallowGroupMembers()
    {
        final MockedStatic<JiveGlobals> properties = mockStatic(JiveGlobals.class, Answers.CALLS_REAL_METHODS);
        staticMocks.add(properties);
        properties.when(() -> JiveGlobals.getProperty("plugin.broadcast.groupMembersAllowed")).thenReturn("false");
    }

    /**
     * Creates a message that John sends to a broadcast address.
     */
    private static Message createBroadcast(final String to)
    {
        final Message result = new Message();
        result.setType(Message.Type.chat);
        result.setFrom(JOHN + "/desktop");
        result.setTo(to);
        result.setBody("Hello!");
        return result;
    }
}
