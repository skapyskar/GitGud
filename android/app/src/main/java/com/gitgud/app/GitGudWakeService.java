package com.gitgud.app;

import android.app.Notification;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.ComponentName;
import android.service.voice.VoiceInteractionService;
import androidx.core.content.ContextCompat;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.concurrent.Executors;
import java.util.zip.ZipInputStream;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.RecognitionListener;
import org.vosk.android.SpeechService;

public final class GitGudWakeService extends Service implements RecognitionListener {
    static final String STOP = "com.gitgud.app.STOP_WAKE";
    static final String WAKE_TOKEN = "gitgud.wakeToken";
    static final String WAKE_CORRELATION_ID = "gitgud.wakeCorrelationId";
    static final String WAKE_COMMAND = "gitgud.wakeCommand";
    static final String WAKE_CONFIDENCE = "gitgud.wakeConfidence";
    static final String WAKE_HAS_CONFIDENCE = "gitgud.wakeHasConfidence";
    static final String WAKE_OWNER_SCOPE = "gitgud.wakeOwnerScope";
    static final String WAKE_EXPIRES_AT = "gitgud.wakeExpiresAt";
    private static final String LISTEN_CHANNEL = "gitgud-wake-listening";
    private static final String ACKNOWLEDGED_WAKE_ID = "wakeAcknowledgedEventId";
    private static final String ACKNOWLEDGED_WAKE_SCOPE = "wakeAcknowledgedEventScope";
    private static final String ACKNOWLEDGED_WAKE_EXPIRES = "wakeAcknowledgedEventExpires";
    private static final int LISTEN_NOTICE = 5101;
    private static final String MODEL_NAME = "vosk-model-small-en-us-0.15";
    private static final int MODEL_BYTES = 41205931;
    private static final String MODEL_SHA256 = "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498";
    private static final Object MODEL_LOCK = new Object();
    private static final WakeMicHandoff MIC_HANDOFF = new WakeMicHandoff();
    static volatile String status = "off";
    static volatile String failureReason = "";
    private static volatile int automaticOffRestartAttempts;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final java.util.concurrent.ExecutorService worker = Executors.newSingleThreadExecutor();
    private Model model;
    private Recognizer recognizer;
    private SpeechService listener;
    // Only the main thread changes this ownership token. It survives service teardown
    // until the Sherpa worker has actually released its recorder.
    private static NovaKeywordDetector activeSherpa;
    private static volatile CalibrationTrial calibration;
    private static boolean sherpaFailedThisProcess;
    private NovaKeywordDetector sherpa;
    private boolean destroyed;
    private WakeProfile wakeProfile = WakeProfile.defaults();
    private int recoveryAttempts;
    private Runnable recoveryRunnable;
    private Runnable stableListeningRunnable;

    static String setWakeSession(Context context, String accountId, String sessionNonce) {
        String scope = WakeSessionScope.create(accountId, sessionNonce);
        if (scope == null) return null;
        var preferences = context.getSharedPreferences("skar", MODE_PRIVATE);
        String previous = preferences.getString("wakeSessionScope", "");
        if (!scope.equals(previous)) {
            cancelCalibration();
            clearWake();
            preferences.edit().putString("wakeSessionScope", scope).apply();
        }
        return scope;
    }

    static WakeHandoff.Payload peekWake(Intent intent, Context context, String accountId, String sessionNonce) {
        String currentScope = setWakeSession(context, accountId, sessionNonce);
        if (currentScope == null) {
            clearWake();
            return null;
        }
        if (intent == null) return null;
        long now = System.currentTimeMillis();
        String token = intent.getStringExtra(WAKE_TOKEN);
        WakeHandoff.Payload pending = WakeHandoff.peek(token, currentScope, now);
        if (pending != null || token == null) return pending;
        Float confidence = intent.getBooleanExtra(WAKE_HAS_CONFIDENCE, false)
            ? intent.getFloatExtra(WAKE_CONFIDENCE, Float.NaN) : null;
        var preferences = context.getSharedPreferences("skar", MODE_PRIVATE);
        return WakeHandoff.restore(token, intent.getStringExtra(WAKE_CORRELATION_ID),
            intent.getStringExtra(WAKE_COMMAND), confidence, intent.getStringExtra(WAKE_OWNER_SCOPE),
            intent.getLongExtra(WAKE_EXPIRES_AT, 0L), currentScope, now,
            preferences.getString(ACKNOWLEDGED_WAKE_ID, ""), preferences.getString(ACKNOWLEDGED_WAKE_SCOPE, ""),
            preferences.getLong(ACKNOWLEDGED_WAKE_EXPIRES, 0L));
    }

    static void clearWakeIntent(Intent intent) {
        if (intent == null) return;
        intent.removeExtra(WAKE_TOKEN);
        intent.removeExtra(WAKE_CORRELATION_ID);
        intent.removeExtra(WAKE_COMMAND);
        intent.removeExtra(WAKE_CONFIDENCE);
        intent.removeExtra(WAKE_HAS_CONFIDENCE);
        intent.removeExtra(WAKE_OWNER_SCOPE);
        intent.removeExtra(WAKE_EXPIRES_AT);
    }

    static boolean acknowledgeWake(Context context, String correlationId, String accountId, String sessionNonce) {
        String currentScope = setWakeSession(context, accountId, sessionNonce);
        long now = System.currentTimeMillis();
        if (!WakeHandoff.acknowledge(correlationId, currentScope, now)) return false;
        context.getSharedPreferences("skar", MODE_PRIVATE).edit()
            .putString(ACKNOWLEDGED_WAKE_ID, correlationId)
            .putString(ACKNOWLEDGED_WAKE_SCOPE, currentScope)
            .putLong(ACKNOWLEDGED_WAKE_EXPIRES, now + WakeHandoff.TTL_MILLIS).apply();
        return true;
    }

    static boolean isSelected(Context context) {
        return VoiceInteractionService.isActiveService(context, new ComponentName(context, SkarInteractionService.class));
    }

    static WakeProfile readProfile(Context context) {
        var prefs = context.getSharedPreferences("skar", MODE_PRIVATE);
        WakeProfile selected = WakeProfile.create(prefs.getString("wakePhrase", WakeProfile.DEFAULT_PHRASE),
            prefs.getString("wakeSensitivity", WakeProfile.DEFAULT_SENSITIVITY));
        return selected == null ? WakeProfile.defaults() : selected;
    }

    // Called on the main thread. A running detector keeps its immutable profile.
    static boolean saveProfile(Context context, WakeProfile profile) {
        if (profile == null || isEnabled(context) || activeSherpa != null ||
            MIC_HANDOFF.isWaitingForRelease() || WakeRecoveryPolicy.requiresMicrophoneHandoff(status)) return false;
        clearWake();
        boolean saved = context.getSharedPreferences("skar", MODE_PRIVATE).edit()
            .putString("wakePhrase", profile.phrase).putString("wakeSensitivity", profile.sensitivity).commit();
        if (saved) sherpaFailedThisProcess = false;
        return saved;
    }

    static boolean isEnabled(Context context) {
        return context.getSharedPreferences("skar", MODE_PRIVATE).getBoolean("wakeEnabled", false);
    }

    static synchronized void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences("skar", MODE_PRIVATE).edit().putBoolean("wakeEnabled", enabled).apply();
        if (enabled) automaticOffRestartAttempts = 0;
    }

    static synchronized void resumeIfEnabled(Context context) {
        if (activeSherpa != null) return;
        // Do not start a new detector while the previous wake service is tearing down.
        if ("handoff".equals(status) && !MIC_HANDOFF.isReleaseConfirmed()) return;
        if (!WakeRecoveryPolicy.shouldStart(status, isEnabled(context), isSelected(context),
            WakeHandoff.isPending(System.currentTimeMillis()), MIC_HANDOFF.isWaitingForRelease())) return;
        if ("off".equals(status)) {
            if (!WakeRecoveryPolicy.shouldRearmAfterServiceStop(automaticOffRestartAttempts)) {
                status = "unavailable";
                failureReason = "automatic_restart_limit_reached";
                return;
            }
            automaticOffRestartAttempts++;
        }
        // Claim the restart before queuing the foreground-service start. Both
        // the WebView and VoiceInteractionService can request recovery at once.
        status = "starting";
        failureReason = "";
        MIC_HANDOFF.markWakeStarting();
        try {
            ContextCompat.startForegroundService(context, new Intent(context, GitGudWakeService.class));
        } catch (RuntimeException error) {
            status = "unavailable";
            failureReason = "foreground_service_start_rejected";
        }
    }

    static boolean pauseForCommand(Context context, Runnable onMicrophoneReleased) {
        if (calibration != null) return false;
        if (activeSherpa != null) {
            if (MIC_HANDOFF.isWaitingForRelease()) return false;
            status = "handoff";
            MIC_HANDOFF.awaitRelease(onMicrophoneReleased);
            activeSherpa.requestStop();
            // A false stopService result does not prove recorder release. The worker
            // completion and service teardown are the only acknowledgement path.
            context.stopService(new Intent(context, GitGudWakeService.class));
            return true;
        }
        if ("handoff".equals(status)) {
            if (MIC_HANDOFF.isWaitingForRelease()) return false;
            // A wake-triggered stop is already in flight or has completed.
            // Do not call stopService a second time to infer microphone ownership.
            Runnable released = MIC_HANDOFF.awaitReleaseOrReturn(onMicrophoneReleased);
            if (released != null) released.run();
            return true;
        }
        if (!WakeRecoveryPolicy.requiresMicrophoneHandoff(status)) {
            onMicrophoneReleased.run();
            return true;
        }
        status = "handoff";
        MIC_HANDOFF.awaitRelease(onMicrophoneReleased);
        if (!context.stopService(new Intent(context, GitGudWakeService.class))) {
            status = "unavailable";
            failureReason = "microphone_release_failed";
            Runnable callback = MIC_HANDOFF.takeReleasedCallback();
            if (callback != null) callback.run();
        }
        return true;
    }

    static void disable(Context context) {
        cancelCalibration();
        setEnabled(context, false);
        automaticOffRestartAttempts = 0;
        status = "off";
        failureReason = "";
        clearWake();
        context.stopService(new Intent(context, GitGudWakeService.class));
    }

    // Foreground-only trial. Uses the same detector and ownership lock as hands-free wake,
    // but never hands audio or a detection to command execution. No audio is persisted.
    interface CalibrationResult { void complete(Boolean detected, String error); }

    static boolean calibrationActive() { return calibration != null; }

    static boolean startCalibration(Context context, WakeProfile profile, CalibrationResult result) {
        if (profile == null || !NovaKeywordDetector.available() || isEnabled(context) ||
            activeSherpa != null || calibration != null || !MIC_HANDOFF.isMicrophoneFree() ||
            WakeRecoveryPolicy.requiresMicrophoneHandoff(status) || WakeHandoff.isPending(System.currentTimeMillis())) return false;
        CalibrationTrial trial = new CalibrationTrial(result);
        calibration = trial;
        trial.detector = new NovaKeywordDetector(context.getApplicationContext(), profile, trial);
        activeSherpa = trial.detector;
        MIC_HANDOFF.markWakeStarting();
        status = "calibrating";
        failureReason = "";
        trial.handler.postDelayed(trial.deadline, 15_000L);
        try { trial.detector.start(); }
        catch (RuntimeException | LinkageError error) {
            // No second recorder is allowed if the worker could have acquired the mic.
            trial.stop("Could not start calibration.", null);
        }
        return true;
    }

    static void cancelCalibration() {
        if (calibration != null) calibration.cancel();
    }

    private static final class CalibrationTrial implements NovaKeywordDetector.Callback {
        final Handler handler = new Handler(Looper.getMainLooper());
        final CalibrationResult result;
        NovaKeywordDetector detector;
        boolean ready;
        boolean stopping;
        boolean answered;
        Boolean detected;
        String error;
        final Runnable deadline = () -> stop(ready ? null : "Detector did not become ready.", ready ? Boolean.FALSE : null);
        final Runnable releaseDeadline = () -> answer(null, "Microphone release not confirmed. Close and reopen GitGud before retrying.");

        CalibrationTrial(CalibrationResult result) { this.result = result; }

        void answer(Boolean value, String problem) {
            if (answered) return;
            answered = true;
            result.complete(value, problem);
        }

        void cancel() {
            if (stopping) {
                if (!answered) { error = "Calibration cancelled."; detected = null; }
            } else stop("Calibration cancelled.", null);
        }

        void stop(String problem, Boolean value) {
            if (stopping) return;
            stopping = true;
            error = problem;
            detected = value;
            handler.removeCallbacks(deadline);
            detector.requestStop();
            handler.postDelayed(releaseDeadline, 3_000L);
        }

        @Override public void listening(NovaKeywordDetector source) {
            handler.post(() -> {
                if (calibration != this || source != detector || stopping) return;
                ready = true;
                status = "calibration_listening";
                handler.removeCallbacks(deadline);
                handler.postDelayed(deadline, 8_000L);
            });
        }

        @Override public void detected(NovaKeywordDetector source) {
            handler.post(() -> {
                if (calibration == this && source == detector && ready && !stopping) stop(null, Boolean.TRUE);
            });
        }

        @Override public void stopped(NovaKeywordDetector source, boolean released, boolean failed) {
            handler.post(() -> {
                if (calibration != this || source != detector) return;
                handler.removeCallbacks(deadline);
                handler.removeCallbacks(releaseDeadline);
                if (!released) {
                    status = "unavailable";
                    failureReason = "microphone_release_failed";
                    answer(null, "Microphone release failed. Restart GitGud before retrying.");
                    return; // Fail closed: retain ownership token until process restarts.
                }
                calibration = null;
                activeSherpa = null;
                confirmMicrophoneRelease();
                status = "off";
                failureReason = "";
                if (failed || !stopping || !ready && error == null) answer(null, "Sherpa calibration failed; no trial recorded.");
                else answer(detected, error);
            });
        }
    }

    static void clearWake() {
        WakeHandoff.clear();
    }

    static void clearWakeSession(Context context) {
        context.getSharedPreferences("skar", MODE_PRIVATE).edit().remove("wakeSessionScope").apply();
        disable(context);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            disable(this);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!isEnabled(this)) {
            status = "off";
            failureReason = "";
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!isSelected(this)) {
            // Do not leave the shared state at "starting" after Android or the
            // user changes the assistant role while a queued service start runs.
            status = "unavailable";
            failureReason = "assistant_role_not_selected";
            stopSelf();
            return START_NOT_STICKY;
        }
        if (activeSherpa != null) {
            if (activeSherpa == sherpa) return START_STICKY;
            stopSelf();
            return START_NOT_STICKY;
        }
        if ("preparing".equals(status) || "listening".equals(status) || "reconnecting".equals(status)) return START_STICKY;
        MIC_HANDOFF.markWakeStarting();
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(LISTEN_CHANNEL, "Background listening", NotificationManager.IMPORTANCE_LOW));
        clearWake();
        try {
            Notification notice = ongoing("Preparing the offline wake phrase…");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) startForeground(LISTEN_NOTICE, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            else startForeground(LISTEN_NOTICE, notice);
        } catch (RuntimeException error) {
            status = "unavailable";
            failureReason = "foreground_service_start_rejected";
            stopSelf();
            return START_NOT_STICKY;
        }
        if (notifications.getNotificationChannel(LISTEN_CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE) {
            fail("notifications_off", "notifications_disabled");
            return START_NOT_STICKY;
        }
        wakeProfile = readProfile(this);
        status = "preparing";
        if (NovaKeywordDetector.available() && !sherpaFailedThisProcess) {
            startSherpa();
        } else {
            loadVoskModel();
        }
        return START_STICKY;
    }

    private void startSherpa() {
        sherpa = new NovaKeywordDetector(getApplicationContext(), wakeProfile, new NovaKeywordDetector.Callback() {
            @Override public void listening(NovaKeywordDetector source) {
                main.post(() -> {
                    if (destroyed || activeSherpa != source || !"preparing".equals(status)) return;
                    markListening("Say " + wakeProfile.spokenPhrase() + ", then wait for the prompt. (Sherpa)");
                });
            }
            @Override public void detected(NovaKeywordDetector source) {
                main.post(() -> {
                    if (!destroyed && activeSherpa == source && "listening".equals(status)) handleWake("", null);
                });
            }
            @Override public void stopped(NovaKeywordDetector source, boolean released, boolean failed) {
                main.post(() -> onSherpaStopped(source, released, failed));
            }
        });
        activeSherpa = sherpa;
        sherpa.start();
    }

    private void onSherpaStopped(NovaKeywordDetector source, boolean released, boolean failed) {
        if (activeSherpa != source) return;
        if (!released) {
            // Fail closed: no command recorder or fallback may take ownership.
            status = "unavailable";
            failureReason = "microphone_release_failed";
            android.util.Log.w("NovaWake", "sherpa_recorder_release_failed");
            if (!destroyed) stopSelf();
            return;
        }
        activeSherpa = null;
        sherpa = null;
        if (destroyed) {
            confirmMicrophoneRelease();
            return;
        }
        if (failed && isEnabled(this) && isSelected(this) &&
            ("preparing".equals(status) || "listening".equals(status))) {
            sherpaFailedThisProcess = true;
            android.util.Log.w("NovaWake", "sherpa_failed_using_vosk");
            status = "preparing";
            loadVoskModel();
        } else {
            stopSelf();
        }
    }

    private void loadVoskModel() {
        worker.execute(() -> {
            try {
                File modelDirectory;
                synchronized (MODEL_LOCK) {
                    if (Thread.currentThread().isInterrupted()) return;
                    modelDirectory = prepareModel();
                }
                try {
                    Model loaded = new Model(modelDirectory.getPath());
                    main.post(() -> startDetector(loaded));
                } catch (IOException error) {
                    Files.deleteIfExists(new File(modelDirectory, ".ready").toPath());
                    throw error;
                }
            } catch (Exception error) {
                main.post(() -> { if (!destroyed) fail("model_error", "offline_model_load_failed"); });
            }
        });
    }

    private Notification ongoing(String text) {
        Intent stop = new Intent(this, GitGudWakeService.class).setAction(STOP);
        var action = PendingIntent.getService(this, LISTEN_NOTICE, stop, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, LISTEN_CHANNEL).setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("GitGud background listening").setContentText(text).setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .addAction(new Notification.Action.Builder(null, "Stop", action).build()).build();
    }

    private void startDetector(Model loaded) {
        if (destroyed) { loaded.close(); return; }
        model = loaded;
        try {
            // Use the model's normal vocabulary so a command spoken immediately after
            // the wake word is retained. The result is still accepted only when it
            // starts with the wake phrase.
            recognizer = new Recognizer(model, 16000f);
            listener = new SpeechService(recognizer, 16000f);
            if (!listener.startListening(this)) { scheduleRecovery(); return; }
            markListening("Say " + wakeProfile.spokenPhrase() + " to call the assistant." + (sherpaFailedThisProcess ? " (Vosk fallback)" : " (Vosk)"));
        } catch (Exception error) {
            scheduleRecovery();
        }
    }

    private void markListening(String message) {
        status = "listening";
        failureReason = "";
        getSystemService(NotificationManager.class).notify(LISTEN_NOTICE, ongoing(message));
        if (stableListeningRunnable != null) main.removeCallbacks(stableListeningRunnable);
        stableListeningRunnable = () -> {
            stableListeningRunnable = null;
            if (!destroyed && "listening".equals(status)) {
                recoveryAttempts = 0;
                automaticOffRestartAttempts = 0;
            }
        };
        main.postDelayed(stableListeningRunnable, 60_000L);
    }

    private void scheduleRecovery() {
        if (destroyed || !("listening".equals(status) || "preparing".equals(status) || "reconnecting".equals(status))) return;
        if (recoveryRunnable != null) return;
        if (stableListeningRunnable != null) { main.removeCallbacks(stableListeningRunnable); stableListeningRunnable = null; }
        if (!isEnabled(this) || !isSelected(this)) { fail("off"); return; }
        releaseDetector();
        if (!WakeRecoveryPolicy.shouldRetry(recoveryAttempts)) {
            fail("unavailable", "microphone_recovery_exhausted");
            return;
        }
        long delay = WakeRecoveryPolicy.delayMillis(++recoveryAttempts);
        status = "reconnecting";
        getSystemService(NotificationManager.class).notify(LISTEN_NOTICE, ongoing("Reconnecting offline wake listening…"));
        recoveryRunnable = () -> {
            recoveryRunnable = null;
            if (!destroyed && "reconnecting".equals(status) && model != null) startDetector(model);
        };
        main.postDelayed(recoveryRunnable, delay);
    }

    private void releaseDetector() {
        if (listener != null) { listener.stop(); listener.shutdown(); listener = null; }
        if (recognizer != null) { recognizer.close(); recognizer = null; }
    }

    private File prepareModel() throws Exception {
        File parent = new File(getNoBackupFilesDir(), "assistant-wake-v1");
        File installed = new File(parent, MODEL_NAME);
        if (new File(installed, ".ready").isFile()) return installed;
        Files.createDirectories(parent.toPath());
        File archive = new File(parent, "model.download");
        HttpsURLConnection network = (HttpsURLConnection) new URL(
            "https://alphacephei.com/vosk/models/" + MODEL_NAME + ".zip").openConnection();
        network.setConnectTimeout(10000);
        network.setReadTimeout(15000);
        network.setInstanceFollowRedirects(false);
        var digest = MessageDigest.getInstance("SHA-256");
        try {
            if (network.getResponseCode() != 200) throw new IOException("Model unavailable");
            long copied = 0;
            try (var in = network.getInputStream(); var out = Files.newOutputStream(archive.toPath())) {
                byte[] buffer = new byte[16384];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    if (Thread.currentThread().isInterrupted() || (copied += count) > MODEL_BYTES) throw new IOException("Download stopped");
                    digest.update(buffer, 0, count);
                    out.write(buffer, 0, count);
                }
            }
            var hash = new StringBuilder();
            for (byte item : digest.digest()) hash.append(String.format(java.util.Locale.ROOT, "%02x", item & 0xff));
            if (copied != MODEL_BYTES || !MODEL_SHA256.contentEquals(hash)) throw new IOException("Model verification failed");
            try (var zip = new ZipInputStream(Files.newInputStream(archive.toPath()))) {
                java.util.zip.ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    if (Thread.currentThread().isInterrupted()) throw new IOException("Unpack stopped");
                    var path = parent.toPath().resolve(entry.getName()).normalize();
                    if (!path.startsWith(installed.toPath())) throw new IOException("Unexpected model path");
                    if (entry.isDirectory()) Files.createDirectories(path);
                    else {
                        Files.createDirectories(path.getParent());
                        Files.copy(zip, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            Files.createFile(new File(installed, ".ready").toPath());
            return installed;
        } finally {
            network.disconnect();
            Files.deleteIfExists(archive.toPath());
        }
    }

    @Override public void onResult(String result) {
        if (destroyed || !"listening".equals(status)) return;
        String command;
        Float confidence = null;
        try {
            String text = new JSONObject(result).optString("text");
            org.json.JSONArray words = new JSONObject(result).optJSONArray("result");
            if (words != null && words.length() > 0) {
                float total = 0f;
                int count = 0;
                for (int i = 0; i < words.length(); i++) {
                    org.json.JSONObject word = words.optJSONObject(i);
                    if (word != null && word.has("conf")) { total += (float) word.optDouble("conf", 0d); count++; }
                }
                if (count > 0) confidence = total / count;
            }
            command = WakeCommand.afterWakePhrase(text, wakeProfile);
            if (command == null) return;
        } catch (org.json.JSONException error) { return; }
        handleWake(command, confidence);
    }

    private void handleWake(String command, Float confidence) {
        if (destroyed || !"listening".equals(status) || !isEnabled(this) || !isSelected(this)) return;
        if (getSystemService(KeyguardManager.class).isDeviceLocked()) return;
        String currentScope = getSharedPreferences("skar", MODE_PRIVATE).getString("wakeSessionScope", "");
        if (currentScope.isEmpty()) { clearWake(); return; }
        WakeHandoff.Payload wake = WakeHandoff.publish(command, confidence, currentScope, System.currentTimeMillis());
        if (wake == null) { status = "listening"; return; }
        status = "handoff";
        if (stableListeningRunnable != null) { main.removeCallbacks(stableListeningRunnable); stableListeningRunnable = null; }
        if (!SkarInteractionService.openSession(wake)) {
            clearWake();
            status = "listening";
            return;
        }
        if (listener != null) listener.stop();
        if (sherpa != null) sherpa.requestStop();
        stopSelf();
    }

    @Override public void onPartialResult(String result) {}
    @Override public void onFinalResult(String result) {}
    @Override public void onError(Exception error) { main.post(this::scheduleRecovery); }
    @Override public void onTimeout() { main.post(this::scheduleRecovery); }
    private void fail(String nextStatus) {
        fail(nextStatus, "");
    }
    private void fail(String nextStatus, String diagnosticCode) {
        status = nextStatus;
        failureReason = diagnosticCode;
        if (recoveryRunnable != null) { main.removeCallbacks(recoveryRunnable); recoveryRunnable = null; }
        if (stableListeningRunnable != null) { main.removeCallbacks(stableListeningRunnable); stableListeningRunnable = null; }
        stopSelf();
    }
    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        destroyed = true;
        if (recoveryRunnable != null) { main.removeCallbacks(recoveryRunnable); recoveryRunnable = null; }
        if (stableListeningRunnable != null) { main.removeCallbacks(stableListeningRunnable); stableListeningRunnable = null; }
        worker.shutdownNow();
        releaseDetector();
        if (model != null) model.close();
        if (activeSherpa != null && activeSherpa != sherpa) {
            super.onDestroy();
            return;
        }
        if (WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop(status)) {
            status = "off";
            failureReason = "service_stopped_unexpectedly";
        }
        if (sherpa != null) {
            sherpa.requestStop(); // onSherpaStopped acknowledges release asynchronously.
        } else {
            confirmMicrophoneRelease();
        }
        super.onDestroy();
    }

    private static void confirmMicrophoneRelease() {
        Runnable microphoneReleased = MIC_HANDOFF.confirmRelease();
        if (microphoneReleased != null) microphoneReleased.run();
    }
}
