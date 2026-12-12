package com.gitgud.app;

/** One-shot acknowledgement that the wake recorder has been released. */
final class WakeMicHandoff {
    private Runnable waiting;

    synchronized void awaitRelease(Runnable callback) {
        if (waiting != null) throw new IllegalStateException("A wake microphone handoff is already pending");
        waiting = callback;
    }

    synchronized Runnable takeReleasedCallback() {
        Runnable callback = waiting;
        waiting = null;
        return callback;
    }

    synchronized boolean isWaitingForRelease() {
        return waiting != null;
    }
}
