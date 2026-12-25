package com.gitgud.app;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.gitgud.app.GitGudNetworkPolicy.Lane.*;
import java.util.concurrent.*;

public class GitGudNetworkPolicyTest {
    @Test public void routeSpecificLanesAndDeadlines() {
        assertEquals(ASSISTANT, GitGudNetworkPolicy.lane("/api/assistant/chat", "POST"));
        assertEquals(ASSISTANT, GitGudNetworkPolicy.lane("/api/assistant/background-text", "POST"));
        assertEquals(HISTORY, GitGudNetworkPolicy.lane("/api/assistant/sessions", "PUT"));
        assertEquals(HISTORY, GitGudNetworkPolicy.lane("/api/assistant/sessions", "GET"));
        assertEquals(CANCEL, GitGudNetworkPolicy.lane("/api/assistant/workflow/cancel", "POST"));
        assertEquals(CONTROL, GitGudNetworkPolicy.lane("/api/assistant/workflow?requestId=x", "GET"));
        assertEquals(CONTROL, GitGudNetworkPolicy.lane("/api/sync/realtime-token", "GET"));
        assertEquals(SYNC, GitGudNetworkPolicy.lane("/api/sync/pull?after=1", "GET"));
        assertEquals(READ, GitGudNetworkPolicy.lane("/api/auth/complete-profile", "GET"));
        assertEquals(READ, GitGudNetworkPolicy.lane("/api/fam/mine", "GET"));
        assertEquals(ORDERED, GitGudNetworkPolicy.lane("/api/auth/complete-profile", "POST"));
        assertEquals(ORDERED, GitGudNetworkPolicy.lane("/api/sync/push", "POST"));
        assertEquals(ORDERED, GitGudNetworkPolicy.lane("/api/assistant/approve", "POST"));
        assertEquals(ORDERED, GitGudNetworkPolicy.lane("/api/assistant/chat/other", "POST"));
        assertTrue(GitGudNetworkPolicy.callTimeoutMillis(ASSISTANT) > 60_000);
        assertTrue(GitGudNetworkPolicy.callTimeoutMillis(READ) < 30_000);
        assertTrue(GitGudNetworkPolicy.queueTimeoutMillis(CANCEL) < GitGudNetworkPolicy.queueTimeoutMillis(ORDERED));
        assertFalse(GitGudNetworkPolicy.cancelInFlight("POST", ORDERED));
        assertFalse(GitGudNetworkPolicy.cancelInFlight("PUT", HISTORY));
        assertTrue(GitGudNetworkPolicy.cancelInFlight("GET", READ));
        assertTrue(GitGudNetworkPolicy.cancelInFlight("POST", ASSISTANT));
    }
    @Test(timeout=10000) public void heldAssistantAndHistoryCannotBlockOtherWorkers() throws Exception {
        CountDownLatch started = new CountDownLatch(2), release = new CountDownLatch(1);
        ThreadPoolExecutor ai = GitGudNetworkExecutor.createBounded("ai",1,2);
        ThreadPoolExecutor history = GitGudNetworkExecutor.createBounded("history",1,4);
        ThreadPoolExecutor[] others = {GitGudNetworkExecutor.create(),GitGudNetworkExecutor.create("sync"),
            GitGudNetworkExecutor.createInteractiveReads(),GitGudNetworkExecutor.createBounded("control",2,8),GitGudNetworkExecutor.createBounded("cancel",1,4)};
        try {
            Callable<Void> hold=()->{started.countDown(); release.await();return null;};
            ai.submit(hold); history.submit(hold);
            assertTrue(started.await(2,TimeUnit.SECONDS));
            for (ThreadPoolExecutor worker: others) assertEquals(42,worker.submit(()->42).get(2,TimeUnit.SECONDS).intValue());
        } finally {release.countDown();ai.shutdownNow();history.shutdownNow();for(ThreadPoolExecutor worker:others) worker.shutdownNow();}
    }
    @Test public void expiredOrCancelledTicketCannotStart() {
        GitGudQueuedRequest ticket = new GitGudQueuedRequest(100,20);
        assertFalse(ticket.tryStart(120));
        assertTrue(ticket.cancelBeforeStart());
        assertFalse(ticket.tryStart(110));
        GitGudQueuedRequest dispatched = new GitGudQueuedRequest(100,20);
        assertTrue(dispatched.tryStart(119));
        assertFalse(dispatched.cancelBeforeStart());
        assertFalse(dispatched.tryStart(119));
    }
}
