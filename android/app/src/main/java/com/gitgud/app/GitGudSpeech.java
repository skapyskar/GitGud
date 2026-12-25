package com.gitgud.app;

import android.Manifest;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.annotation.ActivityCallback;
import android.os.Build;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(name = "GitGudSpeech", permissions = {
    @Permission(alias = "mic", strings = {Manifest.permission.RECORD_AUDIO}),
    @Permission(alias = "notifications", strings = {Manifest.permission.POST_NOTIFICATIONS})
})
public class GitGudSpeech extends Plugin {
    private final Object speechOwner = new Object();
    private boolean destroyed;
    private PluginCall permissionCall;
    private Runnable permissionContinuation;

    private void withSpeech(PluginCall call, java.util.function.Consumer<NovaSpeechEngine> action) {
        if (destroyed) { call.reject("Speech interface closed."); return; }
        NovaSpeechEngine engine = NovaSpeechRuntime.acquireUi(getContext(), speechOwner);
        if (engine == null) { call.reject("Another assistant voice session is active."); return; }
        action.accept(engine);
    }

    private NovaSpeechEngine ownedSpeech() { return NovaSpeechRuntime.ownedBy(speechOwner); }

    @PluginMethod
    public void answerReadyCue(PluginCall call) {
        getActivity().runOnUiThread(() -> withSpeech(call, engine -> engine.answerReadyCue(call::resolve)));
    }

    @PluginMethod
    public void startWake(PluginCall call) {
        if (GitGudWakeService.calibrationActive()) { call.reject("Finish calibration first."); return; }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            call.reject("Hands-free assistant requires Android 12 or newer.");
            return;
        }
        var role = getContext().getSystemService(RoleManager.class);
        if (role == null || !role.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
            call.reject("This device does not offer a default assistant role.");
            return;
        }
        if (!GitGudWakeService.isSelected(getContext())) {
            startActivityForResult(call, role.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), "afterAssistantRole");
            return;
        }
        requestWakePermissions(call);
    }

    @ActivityCallback
    private void afterAssistantRole(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (!GitGudWakeService.isSelected(getContext())) {
            call.reject("Choose GitGud as your default digital assistant to use hands-free assistant.");
            return;
        }
        requestWakePermissions(call);
    }

    private void resolveVoicePermissionStatus(PluginCall call) {
        if (call == null) return;
        JSObject state = new JSObject();
        state.put("mic", getPermissionState("mic") == PermissionState.GRANTED);
        var manager = getContext().getSystemService(NotificationManager.class);
        state.put("notifications", manager != null && manager.areNotificationsEnabled());
        state.put("notificationRuntime", Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU);
        call.resolve(state);
    }

    @PluginMethod
    public void voicePermissionStatus(PluginCall call) { resolveVoicePermissionStatus(call); }

    @PluginMethod
    public void requestVoicePermission(PluginCall call) {
        String alias = call.getString("permission");
        if (!("mic".equals(alias) || "notifications".equals(alias))) {
            call.reject("Unknown voice permission.");
            return;
        }
        getActivity().runOnUiThread(() -> {
            if (getActivity() instanceof MainActivity activity && activity.voiceSetupInProgress()) {
                call.reject("Finish the initial permission setup first."); return;
            }
            if (("notifications".equals(alias) && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
                || getPermissionState(alias) == PermissionState.GRANTED) {
                resolveVoicePermissionStatus(call);
                return;
            }
            requestPermissionForAlias(alias, call, "afterIndependentVoicePermission");
        });
    }

    @PermissionCallback
    private void afterIndependentVoicePermission(PluginCall call) { resolveVoicePermissionStatus(call); }

    @PluginMethod
    public void openVoicePermissionSettings(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            try {
                var intent = new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package", getContext().getPackageName(), null));
                getActivity().startActivity(intent);
                call.resolve();
            } catch (RuntimeException error) { call.reject("Could not open Android app settings."); }
        });
    }

    private void requestWakePermissions(PluginCall call) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && getPermissionState("notifications") != PermissionState.GRANTED) {
            requestPermissionForAliases(new String[]{"mic", "notifications"}, call, "afterWakePermissions");
        } else if (getPermissionState("mic") != PermissionState.GRANTED) {
            requestPermissionForAlias("mic", call, "afterWakePermissions");
        } else afterWakePermissions(call);
    }

    @PermissionCallback
    private void afterWakePermissions(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            var notifications = getContext().getSystemService(NotificationManager.class);
            if (getPermissionState("mic") != PermissionState.GRANTED || !notifications.areNotificationsEnabled()) {
                call.reject("Enable microphone and notifications to use background listening.");
                return;
            }
            if (GitGudWakeService.calibrationActive()) { call.reject("Finish calibration first."); return; }
            try {
                if (NovaSpeechRuntime.busy() && ownedSpeech() == null) { call.reject("Another assistant voice session is active."); return; }
                if (ownedSpeech() != null) ownedSpeech().stopRecognition();
                GitGudWakeService.setEnabled(getContext(), true);
                GitGudWakeService.resumeIfEnabled(getContext());
                call.resolve();
            } catch (RuntimeException error) { call.reject("Open GitGud to start background listening."); }
        });
    }

    @PluginMethod
    public void stopWake(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            GitGudWakeService.disable(getContext());
            call.resolve();
        });
    }

    @PluginMethod
    public void resumeWake(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (!NovaSpeechRuntime.busy()) GitGudWakeService.resumeIfEnabled(getContext());
            call.resolve();
        });
    }

    /** Close the compact foreground surface without creating another WebView or task. */
    @PluginMethod
    public void dismissWakeSurface(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (GitGudWakeService.calibrationActive() || WakeHandoff.isPending(System.currentTimeMillis())) {
                call.reject("A wake event is still pending.");
                return;
            }
            if (NovaSpeechRuntime.busy() && ownedSpeech() == null) { call.reject("Another assistant voice session is active."); return; }
            NovaSpeechEngine engine = ownedSpeech();
            if (engine != null) { engine.stopRecognition(); engine.stopSpeaking(); }
            // Rearm while the activity is still foreground, not after minimization.
            GitGudWakeService.resumeIfEnabled(getContext());
            if (!getActivity().moveTaskToBack(true)) {
                call.reject("Could not dismiss the assistant task.");
                return;
            }
            call.resolve();
        });
    }

    private static JSObject calibrationAudio(CalibrationAudioStats.Snapshot audio) {
        JSObject value = new JSObject();
        value.put("audioMs", audio.audioMs);
        value.put("rmsDbfs", audio.rmsDbfs);
        value.put("peakDbfs", audio.peakDbfs);
        value.put("clippedPercent", audio.clippedPercent);
        value.put("frameDbfs", audio.frameDbfs);
        return value;
    }

    @PluginMethod
    public void runWakeCalibration(PluginCall call) {
        String trialId = call.getString("trialId");
        if (trialId == null || !trialId.matches("[a-f0-9-]{36}")) { call.reject("Invalid calibration trial."); return; }
        WakeProfile profile = WakeProfile.create(call.getString("phrase"), call.getString("sensitivity"));
        getActivity().runOnUiThread(() -> {
            if (getPermissionState("mic") != PermissionState.GRANTED) {
                call.reject("Grant GitGud microphone permission before calibrating."); return;
            }
            if (NovaSpeechRuntime.busy() || !getActivity().hasWindowFocus()) {
                call.reject("Keep GitGud open and finish the current voice turn."); return;
            }
            boolean started = GitGudWakeService.startCalibration(getContext(), profile, (detected, error, audio, setupMs, detectionMs) -> {
                if (error != null || detected == null) { call.reject(error == null ? "Calibration failed." : error); return; }
                JSObject result = new JSObject();
                result.put("detected", detected.booleanValue());
                result.put("audio", calibrationAudio(audio));
                result.put("setupMs", setupMs);
                if (detectionMs >= 0) result.put("detectionMs", detectionMs);
                call.resolve(result);
            }, audio -> {
                JSObject event = calibrationAudio(audio);
                event.put("trialId", trialId);
                notifyListeners("calibrationAudio", event);
            });
            if (!started) call.reject("Turn off hands-free listening, wait for microphone release, and use a Sherpa-enabled build.");
        });
    }

    @PluginMethod
    public void cancelWakeCalibration(PluginCall call) {
        getActivity().runOnUiThread(() -> { GitGudWakeService.cancelCalibration(); call.resolve(); });
    }

    @PluginMethod
    public void setWakeProfile(PluginCall call) {
        WakeProfile profile = WakeProfile.create(call.getString("phrase"), call.getString("sensitivity"));
        if (profile == null) { call.reject("Unknown wake profile."); return; }
        getActivity().runOnUiThread(() -> {
            if (NovaSpeechRuntime.busy() || !GitGudWakeService.saveProfile(getContext(), profile)) {
                call.reject("Turn off hands-free listening and finish the current voice turn before changing its settings.");
                return;
            }
            call.resolve();
        });
    }

    @PluginMethod
    public void wakeState(PluginCall call) {
        String accountId = call.getString("accountId", "").trim();
        String sessionNonce = call.getString("sessionNonce", "").trim();
        getActivity().runOnUiThread(() -> {
            var result = new JSObject();
            result.put("status", GitGudWakeService.status);
            result.put("failureReason", GitGudWakeService.failureReason);
            result.put("enabled", GitGudWakeService.isEnabled(getContext()) && GitGudWakeService.isSelected(getContext()));
            WakeProfile profile = GitGudWakeService.readProfile(getContext());
            result.put("phrase", profile.phrase);
            result.put("sensitivity", profile.sensitivity);
            result.put("sherpaAvailable", NovaKeywordDetector.available());
            WakeHandoff.Payload wake = GitGudWakeService.peekWake(getActivity().getIntent(), getContext(), accountId, sessionNonce);
            result.put("openedFromWake", wake != null);
            if (wake != null) result.put("wakeCorrelationId", wake.correlationId);
            if (wake != null && !wake.command.isEmpty()) result.put("wakeCommand", wake.command);
            if (wake != null && wake.confidence != null && Float.isFinite(wake.confidence)) result.put("wakeConfidence", wake.confidence);
            else if (wake == null && getActivity().getIntent().hasExtra(GitGudWakeService.WAKE_TOKEN)) {
                GitGudWakeService.clearWakeIntent(getActivity().getIntent());
                getActivity().setIntent(getActivity().getIntent());
            }
            call.resolve(result);
        });
    }

    @PluginMethod
    public void acknowledgeWake(PluginCall call) {
        String correlationId = call.getString("correlationId", "").trim();
        String accountId = call.getString("accountId", "").trim();
        String sessionNonce = call.getString("sessionNonce", "").trim();
        getActivity().runOnUiThread(() -> {
            JSObject result = new JSObject();
            boolean acknowledged = GitGudWakeService.acknowledgeWake(getContext(), correlationId, accountId, sessionNonce);
            if (acknowledged) {
                GitGudWakeService.clearWakeIntent(getActivity().getIntent());
                getActivity().setIntent(getActivity().getIntent());
            }
            result.put("acknowledged", acknowledged);
            call.resolve(result);
        });
    }

    @PluginMethod
    public void clearWakeSession(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            GitGudAssistantNotification.invalidateSession();
            GitGudWakeService.clearWakeSession(getContext());
            call.resolve();
        });
    }

    @PluginMethod
    public void speak(PluginCall call) {
        String text = call.getString("text", "");
        boolean unlocked = Boolean.TRUE.equals(call.getBoolean("requireUnlocked", false));
        getActivity().runOnUiThread(() -> withSpeech(call, engine -> engine.speak(text, unlocked, error -> complete(call, error))));
    }

    private static void complete(PluginCall call, String error) {
        if (error == null) call.resolve(); else call.reject(error);
    }

    @PluginMethod
    public void stopSpeaking(PluginCall call) {
        getActivity().runOnUiThread(() -> { if (ownedSpeech() != null) ownedSpeech().stopSpeaking(); call.resolve(); });
    }

    @PluginMethod
    public void voicePrompt(PluginCall call) {
        getActivity().runOnUiThread(() -> withSpeech(call, engine -> engine.controlPrompt(call.getString("kind", "listen"), error -> complete(call, error))));
    }

    @PluginMethod
    public void listen(PluginCall call) {
        getActivity().runOnUiThread(() -> withSpeech(call, engine -> engine.listenWithPrompt(call.getString("prompt"), new NovaSpeechEngine.RecognitionClient() {
            @Override public void requestMicrophone(Runnable resume) {
                permissionCall = call;
                permissionContinuation = resume;
                requestPermissionForAlias("mic", call, "afterPermission");
            }
            @Override public void activity() { notifyListeners("speechActivity", new JSObject()); }
            @Override public void partial(String text) {
                JSObject event = new JSObject(); event.put("transcript", text);
                notifyListeners("speechPartial", event);
            }
            @Override public void result(String text, Float confidence) {
                clearPermission(call);
                JSObject data = new JSObject(); data.put("transcript", text);
                if (confidence != null) data.put("confidence", confidence);
                call.resolve(data);
            }
            @Override public void failed(String error) { clearPermission(call); call.reject(error); }
        })));
    }

    private void clearPermission(PluginCall call) {
        if (permissionCall == call) { permissionCall = null; permissionContinuation = null; }
    }

    @PermissionCallback
    private void afterPermission(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (permissionCall != call || permissionContinuation == null) return;
            Runnable resume = permissionContinuation;
            clearPermission(call);
            resume.run();
        });
    }

    @PluginMethod
    public void finishListening(PluginCall call) {
        getActivity().runOnUiThread(() -> complete(call, ownedSpeech() == null ? "Not listening" : ownedSpeech().finishListening()));
    }

    @PluginMethod
    public void stop(PluginCall call) {
        getActivity().runOnUiThread(() -> { if (ownedSpeech() != null) ownedSpeech().stopRecognition(); call.resolve(); });
    }

    @Override
    protected void handleOnPause() {
        GitGudWakeService.cancelCalibration();
        super.handleOnPause();
    }

    @Override
    protected void handleOnDestroy() {
        Runnable release = () -> {
            GitGudWakeService.cancelCalibration();
            destroyed = true;
            NovaSpeechRuntime.release(speechOwner);
            permissionCall = null; permissionContinuation = null;
        };
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) release.run();
        else new android.os.Handler(android.os.Looper.getMainLooper()).post(release);
    }
}
