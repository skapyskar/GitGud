package com.gitgud.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public final class WakeRecoveryPolicyTest {
    @Test public void retriesThreeTimesWithIncreasingDelays() {
        assertTrue(WakeRecoveryPolicy.shouldRetry(0));
        assertTrue(WakeRecoveryPolicy.shouldRetry(2));
        assertFalse(WakeRecoveryPolicy.shouldRetry(3));
        assertEquals(1000L, WakeRecoveryPolicy.delayMillis(1));
        assertEquals(2000L, WakeRecoveryPolicy.delayMillis(2));
        assertEquals(4000L, WakeRecoveryPolicy.delayMillis(3));
    }

    @Test public void destroyedActiveServiceNeverLeavesAStaleBusyState() {
        assertTrue(WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop("starting"));
        assertTrue(WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop("preparing"));
        assertTrue(WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop("listening"));
        assertTrue(WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop("reconnecting"));
        assertFalse(WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop("handoff"));
        assertFalse(WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop("off"));
        assertFalse(WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop("unavailable"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidRetryNumber() {
        WakeRecoveryPolicy.delayMillis(0);
    }
}
    @Test public void commandMicrophoneWaitsForWakeServiceAcrossQueuedStartAndActiveStates() {
        assertTrue(WakeRecoveryPolicy.requiresMicrophoneHandoff("starting"));
        assertTrue(WakeRecoveryPolicy.requiresMicrophoneHandoff("preparing"));
        assertTrue(WakeRecoveryPolicy.requiresMicrophoneHandoff("listening"));
        assertTrue(WakeRecoveryPolicy.requiresMicrophoneHandoff("reconnecting"));
        assertTrue(WakeRecoveryPolicy.requiresMicrophoneHandoff("handoff"));
        assertFalse(WakeRecoveryPolicy.requiresMicrophoneHandoff("off"));
        assertFalse(WakeRecoveryPolicy.requiresMicrophoneHandoff("unavailable"));
    }
