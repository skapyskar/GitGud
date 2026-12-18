package com.gitgud.app;

/** Bounded backoff for restarting the offline wake detector after recorder errors. */
final class WakeRecoveryPolicy {
    static final int MAX_RETRIES = 3;

    private WakeRecoveryPolicy() {}

    static boolean shouldRetry(int retryCount) {
        return retryCount < MAX_RETRIES;
    }

    static boolean shouldMarkUnexpectedServiceStop(String status) {
        return "starting".equals(status) || "preparing".equals(status) ||
            "listening".equals(status) || "reconnecting".equals(status);
    }

    /** A queued start is already an owner of the microphone transition and must be stopped before command capture. */
    static boolean requiresMicrophoneHandoff(String status) {
        return "starting".equals(status) || "preparing".equals(status) ||
            "listening".equals(status) || "reconnecting".equals(status) || "handoff".equals(status);
    }

    static long delayMillis(int retryNumber) {
        if (retryNumber < 1 || retryNumber > MAX_RETRIES) throw new IllegalArgumentException("Invalid wake retry number");
        return 1000L << (retryNumber - 1);
    }
}
