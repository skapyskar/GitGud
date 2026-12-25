package com.gitgud.app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.concurrent.*;

public class GitGudNetworkLanesTest {
    @Test(timeout = 10000)
    public void slowBackgroundReadDoesNotOccupyOrderedLane() throws Exception {
        ThreadPoolExecutor background = GitGudNetworkExecutor.create("background-test");
        ThreadPoolExecutor ordered = GitGudNetworkExecutor.create("ordered-test");
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            Future<?> blocked = background.submit(() -> {
                started.countDown();
                release.await();
                return null;
            });
            assertTrue(started.await(3, TimeUnit.SECONDS));
            assertEquals(42, ordered.submit(() -> 42).get(3, TimeUnit.SECONDS).intValue());
            assertFalse(blocked.isDone());
        } finally {
            release.countDown();
            background.shutdownNow();
            ordered.shutdownNow();
        }
    }

    @Test public void onlyAllowlistedReadsCanUseBackgroundLane() {
        assertTrue(GitGudNetworkExecutor.isBackgroundRead("/api/sync/pull?after=10", "GET"));
        assertTrue(GitGudNetworkExecutor.isBackgroundRead("/api/sync/realtime-token", "GET"));
        assertTrue(GitGudNetworkExecutor.isBackgroundRead("/api/assistant/rules", "GET"));
        assertFalse(GitGudNetworkExecutor.isBackgroundRead("/api/sync/push", "POST"));
        assertFalse(GitGudNetworkExecutor.isBackgroundRead("/api/assistant/chat", "POST"));
        assertFalse(GitGudNetworkExecutor.isBackgroundRead("/api/assistant/rules", "POST"));
        assertFalse(GitGudNetworkExecutor.isBackgroundRead("/api/auth/session", "GET"));
        assertFalse(GitGudNetworkExecutor.isBackgroundRead("/api/sync/pull/other", "GET"));
    }

    @Test public void profileStatusDoesNotInvalidateBackgroundReads() {
        GitGudNetworkSessionGate gate = new GitGudNetworkSessionGate();
        long epoch = gate.snapshot();
        assertFalse(GitGudNetworkExecutor.isSessionChangingRequest("/api/auth/complete-profile", "GET"));
        assertFalse(GitGudNetworkExecutor.isSessionChangingRequest("/api/auth/complete-profile?check=1", "get"));
        assertFalse(GitGudNetworkExecutor.isBackgroundRead("/api/auth/complete-profile", "GET"));
        assertTrue(gate.isCurrent(epoch));
        for (String route : new String[]{"/api/auth/mobile-exchange", "/api/auth/credentials-login",
                "/api/auth/signup", "/api/auth/mobile-logout", "/api/auth/complete-profile"}) {
            assertTrue(GitGudNetworkExecutor.isSessionChangingRequest(route, "POST"));
        }
        assertTrue(GitGudNetworkExecutor.isSessionChangingRequest("/api/auth/session", "GET"));
        assertTrue(GitGudNetworkExecutor.isSessionChangingRequest("/api/auth/complete-profile/other", "GET"));
        assertTrue(GitGudNetworkExecutor.isSessionChangingRequest("/api/auth/complete-profile/../mobile-logout", "GET"));
    }

    @Test(timeout = 10000) public void interactiveReadsDoNotBlockOrderedOperations() throws Exception {
        ThreadPoolExecutor reads = GitGudNetworkExecutor.createInteractiveReads();
        ThreadPoolExecutor ordered = GitGudNetworkExecutor.create("ordered-test");
        CountDownLatch started = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        try {
            for (int i = 0; i < 2; i++) reads.submit(() -> { started.countDown(); release.await(); return null; });
            assertTrue(started.await(3, TimeUnit.SECONDS));
            assertEquals(42, ordered.submit(() -> 42).get(3, TimeUnit.SECONDS).intValue());
        } finally { release.countDown(); reads.shutdownNow(); ordered.shutdownNow(); }
    }

    @Test public void onlyExactSafeReadsCanUseInteractiveLane() {
        for (String route : new String[]{"/api/auth/complete-profile", "/api/assistant/connection", "/api/assistant/memory",
                "/api/assistant/availability", "/api/assistant/routines", "/api/assistant/sessions", "/api/fam/mine"}) {
            assertTrue(GitGudNetworkExecutor.isInteractiveRead(route + "?x=1", "GET"));
            assertFalse(GitGudNetworkExecutor.isInteractiveRead(route, "POST"));
            assertFalse(GitGudNetworkExecutor.isInteractiveRead(route, "PATCH"));
            assertFalse(GitGudNetworkExecutor.isInteractiveRead(route, "DELETE"));
        }
        assertFalse(GitGudNetworkExecutor.isInteractiveRead("/api/auth/session", "GET"));
        assertFalse(GitGudNetworkExecutor.isInteractiveRead("/api/assistant/workflow", "GET"));
        assertFalse(GitGudNetworkExecutor.isInteractiveRead("/api/assistant/chat", "POST"));
        assertFalse(GitGudNetworkExecutor.isInteractiveRead("/api/auth/complete-profile/../mobile-logout", "GET"));
    }

    @Test public void sessionTransitionsInvalidateOldReadsAndFenceNewReads() {
        GitGudNetworkSessionGate gate = new GitGudNetworkSessionGate();
        long before = gate.snapshot();
        assertTrue(gate.isCurrent(before));
        gate.beginChange();
        assertFalse(gate.isCurrent(before));
        assertEquals(-1L, gate.snapshot());
        gate.beginChange();
        gate.endChange();
        assertEquals(-1L, gate.snapshot());
        gate.endChange();
        long after = gate.snapshot();
        assertTrue(gate.isCurrent(after));
        assertFalse(gate.isCurrent(before));
    }
}
