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
    private final Handler main = new Handler(Looper.getMainLooper());
    private final java.util.concurrent.ExecutorService worker = Executors.newSingleThreadExecutor();
    private Model model;
    private Recognizer recognizer;
    private SpeechService listener;
    private boolean destroyed;
    private int recoveryAttempts;
    private Runnable recoveryRunnable;
    private Runnable stableListeningRunnable;

    static String setWakeSession(Context context, String accountId, String sessionNonce) {
        String scope = WakeSessionScope.create(accountId, sessionNonce);
        if (scope == null) return null;
        var preferences = context.getSharedPreferences("skar", MODE_PRIVATE);
        String previous = preferences.getString("wakeSessionScope", "");
        if (!scope.equals(previous)) {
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

    static boolean isEnabled(Context context) {
        return context.getSharedPreferences("skar", MODE_PRIVATE).getBoolean("wakeEnabled", false);
    }

    static void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences("skar", MODE_PRIVATE).edit().putBoolean("wakeEnabled", enabled).apply();
    }

    static void resumeIfEnabled(Context context) {
        if (!isEnabled(context) || !isSelected(context) || "preparing".equals(status) ||
            "listening".equals(status) || "reconnecting".equals(status) ||
            ("handoff".equals(status) && MIC_HANDOFF.isWaitingForRelease()) ||
            WakeHandoff.isPending(System.currentTimeMillis())) return;
        try {
            ContextCompat.startForegroundService(context, new Intent(context, GitGudWakeService.class));
        } catch (RuntimeException error) {
            status = "unavailable";
        }
    }

    static boolean pauseForCommand(Context context, Runnable onMicrophoneReleased) {
        if ("handoff".equals(status) && MIC_HANDOFF.isWaitingForRelease()) return false;
        if (!"listening".equals(status) && !"preparing".equals(status) &&
            !"reconnecting".equals(status) && !"handoff".equals(status)) {
            onMicrophoneReleased.run();
            return true;
        }
        status = "handoff";
        MIC_HANDOFF.awaitRelease(onMicrophoneReleased);
        if (!context.stopService(new Intent(context, GitGudWakeService.class))) {
            status = "unavailable";
            Runnable callback = MIC_HANDOFF.takeReleasedCallback();
            if (callback != null) callback.run();
        }
        return true;
    }

    static void disable(Context context) {
        setEnabled(context, false);
        status = "off";
        clearWake();
        context.stopService(new Intent(context, GitGudWakeService.class));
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
        if (!isSelected(this) || !isEnabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if ("preparing".equals(status) || "listening".equals(status) || "reconnecting".equals(status)) return START_STICKY;
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(LISTEN_CHANNEL, "Background listening", NotificationManager.IMPORTANCE_LOW));
        clearWake();
        try {
            Notification notice = ongoing("Preparing the offline wake phrase…");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) startForeground(LISTEN_NOTICE, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            else startForeground(LISTEN_NOTICE, notice);
        } catch (RuntimeException error) {
            status = "unavailable";
            stopSelf();
            return START_NOT_STICKY;
        }
        if (notifications.getNotificationChannel(LISTEN_CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE) {
            fail("notifications_off");
            return START_NOT_STICKY;
        }
        status = "preparing";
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
                main.post(() -> { if (!destroyed) fail("model_error"); });
            }
        });
        return START_STICKY;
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
            status = "listening";
            getSystemService(NotificationManager.class).notify(LISTEN_NOTICE, ongoing("Say “Skar” to call the assistant."));
            if (stableListeningRunnable != null) main.removeCallbacks(stableListeningRunnable);
            stableListeningRunnable = () -> {
                stableListeningRunnable = null;
                if (!destroyed && "listening".equals(status)) recoveryAttempts = 0;
            };
            main.postDelayed(stableListeningRunnable, 60_000L);
        } catch (Exception error) {
            scheduleRecovery();
        }
    }

    private void scheduleRecovery() {
        if (destroyed || !("listening".equals(status) || "preparing".equals(status) || "reconnecting".equals(status))) return;
        if (recoveryRunnable != null) return;
        if (stableListeningRunnable != null) { main.removeCallbacks(stableListeningRunnable); stableListeningRunnable = null; }
        if (!isEnabled(this) || !isSelected(this)) { fail("off"); return; }
        releaseDetector();
        if (!WakeRecoveryPolicy.shouldRetry(recoveryAttempts)) { fail("unavailable"); return; }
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
            command = WakeCommand.afterWakePhrase(text);
            if (command == null) return;
        } catch (org.json.JSONException error) { return; }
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
        stopSelf();
    }

    @Override public void onPartialResult(String result) {}
    @Override public void onFinalResult(String result) {}
    @Override public void onError(Exception error) { main.post(this::scheduleRecovery); }
    @Override public void onTimeout() { main.post(this::scheduleRecovery); }
    private void fail(String reason) {
        status = reason;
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
        if (WakeRecoveryPolicy.shouldMarkUnexpectedServiceStop(status)) {
            status = "off";
            failureReason = "service_stopped_unexpectedly";
        }
        Runnable microphoneReleased = MIC_HANDOFF.takeReleasedCallback();
        if (microphoneReleased != null) microphoneReleased.run();
        super.onDestroy();
    }
}
