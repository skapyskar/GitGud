package com.gitgud.app;

import static org.junit.Assert.*;
import org.junit.After;
import org.junit.Test;

public final class WakeHandoffTest {
    private static final String SESSION = "f47ac10b-58cc-4372-a567-0e02b2c3d479";
    private static final String SCOPE = WakeSessionScope.create("account-a", SESSION);

    @After public void clear() { WakeHandoff.clear(); }

    @Test public void payloadSurvivesRepeatedPollsUntilAcknowledged() {
        String token = WakeHandoff.publish("show my tasks", 0.91f, SCOPE, 1000L);
        WakeHandoff.Payload first = WakeHandoff.peek(token, SCOPE, 1001L);
        WakeHandoff.Payload second = WakeHandoff.peek(token, SCOPE, 1002L);
        assertNotNull(first);
        assertEquals("show my tasks", first.command);
        assertEquals(first.correlationId, second.correlationId);
        assertEquals(Float.valueOf(0.91f), second.confidence);
        assertFalse(WakeHandoff.acknowledge("other-event", SCOPE, 1003L));
        assertNotNull(WakeHandoff.peek(token, SCOPE, 1004L));
        assertTrue(WakeHandoff.acknowledge(first.correlationId, SCOPE, 1005L));
        assertNull(WakeHandoff.peek(token, SCOPE, 1006L));
    }

    @Test public void wrongSessionCannotReadOrAcknowledgeWakeCommand() {
        String token = WakeHandoff.publish("complete my task", null, SCOPE, 2000L);
        String otherScope = WakeSessionScope.create("account-a", "a47ac10b-58cc-4372-a567-0e02b2c3d479");
        WakeHandoff.Payload pending = WakeHandoff.peek(token, SCOPE, 2000L);
        assertNotNull(pending);
        assertFalse(WakeHandoff.acknowledge(pending.correlationId, otherScope, 2000L));
        assertNotNull(WakeHandoff.peek(token, SCOPE, 2000L));
        assertNull(WakeHandoff.peek(token, otherScope, 2001L));
        assertFalse(WakeHandoff.isPending(2002L));
        assertFalse(WakeHandoff.acknowledge("unrelated", otherScope, 2003L));
    }

    @Test public void expiredWakeCannotBeReadOrAcknowledged() {
        String token = WakeHandoff.publish("start focus", 0.8f, SCOPE, 3000L);
        WakeHandoff.Payload pending = WakeHandoff.peek(token, SCOPE, 3001L);
        assertNotNull(pending);
        long expiry = 3000L + WakeHandoff.TTL_MILLIS;
        assertNull(WakeHandoff.peek(token, SCOPE, expiry));
        assertFalse(WakeHandoff.acknowledge(pending.correlationId, SCOPE, expiry));
        assertFalse(WakeHandoff.isPending(expiry));
    }

    @Test public void publishingAnotherWakeInvalidatesEarlierAcknowledgement() {
        String firstToken = WakeHandoff.publish("first", null, SCOPE, 4000L);
        String firstId = WakeHandoff.peek(firstToken, SCOPE, 4001L).correlationId;
        String secondToken = WakeHandoff.publish("second", null, SCOPE, 4002L);
        assertFalse(WakeHandoff.acknowledge(firstId, SCOPE, 4003L));
        assertEquals("second", WakeHandoff.peek(secondToken, SCOPE, 4004L).command);
    }
}
