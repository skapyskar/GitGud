package com.gitgud.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public final class WakeMicHandoffTest {
    @Test public void releaseAcknowledgementIsOneShotAndRunsOnlyAfterTake() {
        WakeMicHandoff handoff = new WakeMicHandoff();
        int[] calls = {0};
        handoff.awaitRelease(() -> calls[0]++);
        assertEquals(0, calls[0]);
        Runnable released = handoff.takeReleasedCallback();
        assertEquals(0, calls[0]);
        released.run();
        assertEquals(1, calls[0]);
        assertNull(handoff.takeReleasedCallback());
    }

    @Test public void aNewHandoffCanStartAfterThePreviousRelease() {
        WakeMicHandoff handoff = new WakeMicHandoff();
        handoff.awaitRelease(() -> {});
        assertTrue(handoff.takeReleasedCallback() != null);
        handoff.awaitRelease(() -> {});
        assertTrue(handoff.takeReleasedCallback() != null);
    }
}
