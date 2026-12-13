package com.gitgud.app;

import java.util.UUID;

/** Process-local wake payload retained until the authenticated WebView acknowledges it. */
final class WakeHandoff {
    static final long TTL_MILLIS = 120_000L;
    private static String token;
    private static String correlationId;
    private static String command;
    private static String ownerScope;
    private static Float confidence;
    private static long expiresAt;

    static final class Payload {
        final String command;
        final String correlationId;
        final Float confidence;

        Payload(String command, String correlationId, Float confidence) {
            this.command = command;
            this.correlationId = correlationId;
            this.confidence = confidence;
        }
    }

    private WakeHandoff() {}

    static synchronized String publish(String value, Float score, String scope, long now) {
        clear();
        if (scope == null || scope.isEmpty()) return null;
        token = UUID.randomUUID().toString();
        correlationId = UUID.randomUUID().toString();
        command = value == null ? "" : value;
        confidence = score;
        ownerScope = scope;
        expiresAt = now + TTL_MILLIS;
        return token;
    }

    /** Repeated status polls can safely retrieve the event until UI state accepts it. */
    static synchronized Payload peek(String candidateToken, String currentScope, long now) {
        if (token == null) return null;
        if (now >= expiresAt) {
            clear();
            return null;
        }
        if (candidateToken == null || !token.equals(candidateToken)) return null;
        if (!WakeSessionScope.matches(ownerScope, currentScope)) {
            clear();
            return null;
        }
        return new Payload(command, correlationId, confidence);
    }

    /** Only the matching authenticated session can acknowledge the exact event. */
    static synchronized boolean acknowledge(String candidateId, String currentScope, long now) {
        if (token == null) return false;
        if (now >= expiresAt) {
            clear();
            return false;
        }
        if (candidateId == null || !candidateId.equals(correlationId) ||
            !WakeSessionScope.matches(ownerScope, currentScope)) return false;
        clear();
        return true;
    }

    static synchronized boolean isPending(long now) {
        if (token != null && now >= expiresAt) clear();
        return token != null;
    }

    static synchronized void clear() {
        token = null;
        correlationId = null;
        command = null;
        ownerScope = null;
        confidence = null;
        expiresAt = 0L;
    }
}
