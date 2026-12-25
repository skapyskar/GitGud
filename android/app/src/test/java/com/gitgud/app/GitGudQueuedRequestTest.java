package com.gitgud.app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class GitGudQueuedRequestTest {
    @Test public void cancellationBeforeDispatchPreventsExecution() {
        GitGudQueuedRequest request = new GitGudQueuedRequest(0);
        assertTrue(request.cancelBeforeStart());
        assertFalse(request.tryStart(1));
        assertFalse(request.cancelBeforeStart());
    }

    @Test public void dispatchedRequestCannotBeReportedCancelled() {
        GitGudQueuedRequest request = new GitGudQueuedRequest(0);
        assertTrue(request.tryStart(1));
        assertFalse(request.cancelBeforeStart());
        assertFalse(request.tryStart(2));
    }

    @Test public void expiredQueuedRequestNeverDispatches() {
        GitGudQueuedRequest request = new GitGudQueuedRequest(100);
        assertFalse(request.tryStart(100 + GitGudQueuedRequest.MAX_QUEUE_NANOS));
    }

    @Test(timeout = 10000) public void blockedWorkerCannotExecuteCancelledMutation() throws Exception {
        ThreadPoolExecutor executor = GitGudNetworkExecutor.create();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean executed = new AtomicBoolean();
        GitGudQueuedRequest request = new GitGudQueuedRequest(System.nanoTime());
        try {
            executor.submit(() -> { started.countDown(); release.await(); return null; });
            assertTrue(started.await(3, TimeUnit.SECONDS));
            Future<?> queued = executor.submit(() -> {
                if (request.tryStart(System.nanoTime())) executed.set(true);
            });
            assertTrue(request.cancelBeforeStart());
            release.countDown();
            queued.get(3, TimeUnit.SECONDS);
            assertFalse(executed.get());
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }
}
