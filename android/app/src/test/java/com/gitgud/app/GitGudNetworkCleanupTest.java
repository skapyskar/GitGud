package com.gitgud.app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.concurrent.*;

public class GitGudNetworkCleanupTest {
    @Test(timeout = 10000)
    public void regularTrafficLeavesCleanupSlotAvailable() throws Exception {
        ThreadPoolExecutor executor = GitGudNetworkExecutor.create();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            executor.submit(() -> { started.countDown(); release.await(); return null; });
            assertTrue(started.await(3, TimeUnit.SECONDS));
            for (int i = 0; i < 31; i++) {
                assertTrue(GitGudNetworkExecutor.hasRegularCapacity(executor));
                executor.execute(() -> {});
            }
            assertFalse(GitGudNetworkExecutor.hasRegularCapacity(executor));
            Future<Integer> cleanup = executor.submit(() -> 42);
            release.countDown();
            assertEquals(42, cleanup.get(3, TimeUnit.SECONDS).intValue());
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test public void successfulCleanupUnblocksRequestsOnlyAfterBothPartsFinish() {
        GitGudSessionCleanupGate gate = new GitGudSessionCleanupGate();
        assertTrue(gate.allowsRequests());
        assertTrue(gate.begin());
        assertFalse(gate.allowsRequests());
        assertFalse(gate.begin());
        gate.callbackFinished();
        assertFalse(gate.allowsRequests());
        gate.workerFinished(true);
        assertTrue(gate.allowsRequests());
    }

    @Test public void timedOutCleanupFencesNewSessionUntilSafeRetry() {
        GitGudSessionCleanupGate gate = new GitGudSessionCleanupGate();
        assertTrue(gate.begin());
        gate.workerFinished(false);
        assertFalse(gate.allowsRequests());
        assertFalse(gate.begin());
        gate.callbackFinished();
        assertFalse(gate.allowsRequests());
        assertTrue(gate.begin());
        gate.callbackFinished();
        gate.workerFinished(true);
        assertTrue(gate.allowsRequests());
    }
}
