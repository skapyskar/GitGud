package com.gitgud.app;

import android.app.KeyguardManager;
import android.content.Intent;
import android.os.Bundle;
import android.service.voice.VoiceInteractionSession;
import android.service.voice.VoiceInteractionSessionService;

public final class SkarSessionService extends VoiceInteractionSessionService {
    @Override public VoiceInteractionSession onNewSession(Bundle args) {
        return new VoiceInteractionSession(this) {
            @Override public void onPrepareShow(Bundle input, int flags) {
                super.onPrepareShow(input, flags);
                setUiEnabled(false);
            }

            @Override public void onShow(Bundle input, int flags) {
                super.onShow(input, flags);
                if (getContext().getSystemService(KeyguardManager.class).isDeviceLocked()) {
                    GitGudWakeService.clearWake();
                    GitGudWakeService.resumeIfEnabled(getContext());
                    hide();
                    return;
                }
                Intent launch = new Intent(getContext(), MainActivity.class);
                if (input != null && input.containsKey(GitGudWakeService.WAKE_TOKEN)) {
                    launch.putExtra(GitGudWakeService.WAKE_TOKEN, input.getString(GitGudWakeService.WAKE_TOKEN));
                    launch.putExtra(GitGudWakeService.WAKE_CORRELATION_ID, input.getString(GitGudWakeService.WAKE_CORRELATION_ID));
                    launch.putExtra(GitGudWakeService.WAKE_COMMAND, input.getString(GitGudWakeService.WAKE_COMMAND));
                    boolean hasConfidence = input.getBoolean(GitGudWakeService.WAKE_HAS_CONFIDENCE, false);
                    launch.putExtra(GitGudWakeService.WAKE_HAS_CONFIDENCE, hasConfidence);
                    if (hasConfidence) launch.putExtra(GitGudWakeService.WAKE_CONFIDENCE,
                        input.getFloat(GitGudWakeService.WAKE_CONFIDENCE, Float.NaN));
                    launch.putExtra(GitGudWakeService.WAKE_OWNER_SCOPE, input.getString(GitGudWakeService.WAKE_OWNER_SCOPE));
                    launch.putExtra(GitGudWakeService.WAKE_EXPIRES_AT, input.getLong(GitGudWakeService.WAKE_EXPIRES_AT, 0L));
                }
                try {
                    startAssistantActivity(launch);
                } catch (RuntimeException error) {
                    GitGudWakeService.clearWake();
                    GitGudWakeService.resumeIfEnabled(getContext());
                } finally {
                    hide();
                }
            }
        };
    }
}
