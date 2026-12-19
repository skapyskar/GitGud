package com.gitgud.app;

import android.content.Intent;
import android.os.Bundle;
import android.service.voice.VoiceInteractionService;

public final class SkarInteractionService extends VoiceInteractionService {
    private static SkarInteractionService ready;

    @Override public void onReady() {
        super.onReady();
        ready = this;
        GitGudWakeService.resumeIfEnabled(this);
    }

    @Override public void onShutdown() {
        if (ready == this) ready = null;
        stopService(new Intent(this, GitGudWakeService.class));
        super.onShutdown();
    }

    static boolean openSession(WakeHandoff.Payload wake) {
        if (ready == null || wake == null) return false;
        Bundle args = new Bundle();
        putPayload(args, wake);
        try {
            // No screenshot or app contents are needed from the foreground app.
            ready.showSession(args, 0);
            return true;
        } catch (RuntimeException error) {
            return false;
        }
    }

    static void putPayload(Bundle bundle, WakeHandoff.Payload wake) {
        bundle.putString(GitGudWakeService.WAKE_TOKEN, wake.token);
        bundle.putString(GitGudWakeService.WAKE_CORRELATION_ID, wake.correlationId);
        bundle.putString(GitGudWakeService.WAKE_COMMAND, wake.command);
        bundle.putBoolean(GitGudWakeService.WAKE_HAS_CONFIDENCE, wake.confidence != null);
        if (wake.confidence != null) bundle.putFloat(GitGudWakeService.WAKE_CONFIDENCE, wake.confidence);
        bundle.putString(GitGudWakeService.WAKE_OWNER_SCOPE, wake.ownerScope);
        bundle.putLong(GitGudWakeService.WAKE_EXPIRES_AT, wake.expiresAt);
    }
}
