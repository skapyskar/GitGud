package com.gitgud.app;

import android.Manifest;
import android.media.AudioManager;
import android.content.Intent;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.annotation.ActivityCallback;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.util.ArrayList;
import java.util.Locale;

@CapacitorPlugin(name = "GitGudSpeech", permissions = {
    @Permission(alias = "mic", strings = {Manifest.permission.RECORD_AUDIO}),
    @Permission(alias = "notifications", strings = {Manifest.permission.POST_NOTIFICATIONS})
})
public class GitGudSpeech extends Plugin {
    private SpeechRecognizer recognizer;
    private PluginCall pending;
    private TextToSpeech voice;
    private boolean voiceReady;
    private String queuedSpeech;
    private PluginCall speechReply;
    private int utteranceSequence;
    private AudioManager audioManager;
    private final AudioManager.OnAudioFocusChangeListener speechFocusListener = change -> {
        if (change < AudioManager.AUDIOFOCUS_GAIN && voice != null) {
            voice.stop();
            finishSpeech(false);
        }
    };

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
                finish(null, "Starting background listening");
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
            if (pending == null && speechReply == null) GitGudWakeService.resumeIfEnabled(getContext());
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
            finish(null, "Listening stopped");
            finishSpeech(false);
            if (voiceReady) voice.stop();
            // Rearm while the activity is still foreground, not after minimization.
            GitGudWakeService.resumeIfEnabled(getContext());
            if (!getActivity().moveTaskToBack(true)) {
                call.reject("Could not dismiss the assistant task.");
                return;
            }
            call.resolve();
        });
    }

    @PluginMethod
    public void runWakeCalibration(PluginCall call) {
        WakeProfile profile = WakeProfile.create(call.getString("phrase"), call.getString("sensitivity"));
        getActivity().runOnUiThread(() -> {
            if (getPermissionState("mic") != PermissionState.GRANTED) {
                call.reject("Grant GitGud microphone permission before calibrating."); return;
            }
            if (pending != null || speechReply != null || !getActivity().hasWindowFocus()) {
                call.reject("Keep GitGud open and finish the current voice turn."); return;
            }
            boolean started = GitGudWakeService.startCalibration(getContext(), profile, (detected, error) -> {
                if (error != null || detected == null) { call.reject(error == null ? "Calibration failed." : error); return; }
                JSObject result = new JSObject();
                result.put("detected", detected.booleanValue());
                call.resolve(result);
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
            if (pending != null || speechReply != null || !GitGudWakeService.saveProfile(getContext(), profile)) {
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
            GitGudWakeService.clearWakeSession(getContext());
            call.resolve();
        });
    }

    @PluginMethod
    public void speak(PluginCall call) {
        String text = call.getString("text", "").trim();
        if (text.isEmpty() || text.length() > TextToSpeech.getMaxSpeechInputLength()) {
            call.reject("Invalid speech output");
            return;
        }
        getActivity().runOnUiThread(() -> {
            if (GitGudWakeService.calibrationActive()) { call.reject("Finish calibration first."); return; }
            finishSpeech(false);
            if (!requestSpeechFocus()) {
                call.reject("Audio focus is unavailable. Stop or pause other audio and try again.");
                return;
            }
            speechReply = call;
            utteranceSequence++;
            queuedSpeech = text;
            if (voice == null) {
                voice = new TextToSpeech(getContext(), status -> getActivity().runOnUiThread(() -> {
                    if (voice == null) return;
                    voiceReady = status == TextToSpeech.SUCCESS && useOfflineVoice();
                    if (voiceReady) {
                        voice.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                            @Override public void onStart(String id) {}
                            @Override public void onDone(String id) { finishUtterance(id, true); }
                            @Override public void onError(String id) { finishUtterance(id, false); }
                            @Override public void onStop(String id, boolean interrupted) { finishUtterance(id, false); }
                        });
                        speakQueued();
                    } else {
                        voice.shutdown();
                        voice = null;
                        finishSpeech(false);
                    }
                }));
            } else {
                speakQueued();
            }
        });
    }

    private void finishUtterance(String id, boolean done) {
        getActivity().runOnUiThread(() -> {
            if (String.valueOf(utteranceSequence).equals(id)) finishSpeech(done);
        });
    }

    private void finishSpeech(boolean done) {
        queuedSpeech = null;
        PluginCall reply = speechReply;
        speechReply = null;
        abandonSpeechFocus();
        if (reply == null) return;
        if (done) reply.resolve(); else reply.reject("Speech output stopped or unavailable");
    }

    private boolean requestSpeechFocus() {
        if (audioManager == null) audioManager = (AudioManager) getContext().getSystemService(android.content.Context.AUDIO_SERVICE);
        return audioManager != null && audioManager.requestAudioFocus(speechFocusListener, AudioManager.STREAM_MUSIC,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonSpeechFocus() {
        if (audioManager != null) audioManager.abandonAudioFocus(speechFocusListener);
    }

    private static Locale commandLanguage() {
        Locale locale = Locale.getDefault();
        return "en".equals(locale.getLanguage()) ? locale : Locale.US;
    }

    private boolean useOfflineVoice() {
        var voices = voice.getVoices();
        if (voices == null) return false;
        var selected = voices.stream()
            .filter(candidate -> !candidate.isNetworkConnectionRequired() &&
                "en".equals(candidate.getLocale().getLanguage()) &&
                !candidate.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
            .min(java.util.Comparator.comparing(candidate -> !commandLanguage().equals(candidate.getLocale())));
        return selected.isPresent() && voice.setVoice(selected.get()) == TextToSpeech.SUCCESS;
    }

    private void speakQueued() {
        if (!voiceReady || queuedSpeech == null) return;
        String text = queuedSpeech;
        queuedSpeech = null;
        if (voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, String.valueOf(utteranceSequence)) == TextToSpeech.ERROR) {
            finishSpeech(false);
        }
    }

    @PluginMethod
    public void stopSpeaking(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            finishSpeech(false);
            if (voiceReady) voice.stop();
            call.resolve();
        });
    }

    @PluginMethod
    public void listen(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (pending != null) {
                call.reject("Already listening");
                return;
            }
            pending = call;
            android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
            Runnable handoffTimeout = () -> {
                if (pending == call) finish(null, "The wake microphone did not release. Try the microphone again in a moment.");
            };
            handler.postDelayed(handoffTimeout, 3_000L);
            boolean handoffStarted = GitGudWakeService.pauseForCommand(getContext(), () -> {
                handler.removeCallbacks(handoffTimeout);
                requestCommandMic(call);
            });
            if (!handoffStarted) {
                handler.removeCallbacks(handoffTimeout);
                finish(null, "The wake microphone is still releasing. Wait a moment, then try again.");
            }
        });
    }

    @PluginMethod
    public void finishListening(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (pending == null || recognizer == null) {
                call.reject("Not listening");
                return;
            }
            try {
                recognizer.stopListening();
                call.resolve();
            } catch (RuntimeException error) {
                call.reject("Could not finish speech recognition");
            }
        });
    }

    private void requestCommandMic(PluginCall call) {
        if (pending != call) return;
        if (getPermissionState("mic") != PermissionState.GRANTED) {
            requestPermissionForAlias("mic", call, "afterPermission");
        } else afterPermission(call);
    }

    @PermissionCallback
    private void afterPermission(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (pending != call) return;
            if (getPermissionState("mic") != PermissionState.GRANTED) {
                finish(null, "Microphone permission denied");
                return;
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                !SpeechRecognizer.isOnDeviceRecognitionAvailable(getContext())) {
                finish(null, "On-device speech recognition unavailable. You can still type commands.");
                return;
            }
            try {
                recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(getContext());
                recognizer.setRecognitionListener(new RecognitionListener() {
                    public void onReadyForSpeech(Bundle params) {}
                    public void onBeginningOfSpeech() { if (pending == call) notifyListeners("speechActivity", new JSObject()); }
                    public void onRmsChanged(float rms) {}
                    public void onBufferReceived(byte[] buffer) {}
                    public void onEndOfSpeech() {}
                    public void onPartialResults(Bundle results) {
                        if (pending != call) return;
                        notifyListeners("speechActivity", new JSObject());
                        ArrayList<String> partial = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                        if (partial != null && !partial.isEmpty()) {
                            JSObject event = new JSObject();
                            event.put("transcript", partial.get(0));
                            notifyListeners("speechPartial", event);
                        }
                    }
                    public void onEvent(int type, Bundle params) {}
                    public void onError(int code) {
                        if (pending != call) return;
                        switch (code) {
                            case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED:
                            case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE:
                                finish(null, "Install or enable offline English speech in Android settings, then try again.");
                                break;
                            case SpeechRecognizer.ERROR_NO_MATCH:
                                finish(null, "no-match");
                                break;
                            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                                finish(null, "no-speech");
                                break;
                            default:
                                finish(null, "On-device speech recognition failed (" + code + "). You can still type commands.");
                        }
                    }
                    public void onResults(Bundle results) {
                        if (pending != call) return;
                        ArrayList<String> words = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                        float[] scores = results.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES);
                        finish(words == null || words.isEmpty() ? null : words.get(0), "No speech recognized",
                            scores != null && scores.length > 0 ? scores[0] : null);
                    }
                });
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, commandLanguage().toLanguageTag());
                intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L);
                intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L);
                recognizer.startListening(intent);
            } catch (RuntimeException error) {
                finish(null, "On-device speech recognition unavailable. You can still type commands.");
            }
        });
    }

    private void finish(String transcript, String error) {
        finish(transcript, error, null);
    }

    private void finish(String transcript, String error, Float confidence) {
        PluginCall call = pending;
        pending = null;
        if (recognizer != null) {
            recognizer.destroy();
            recognizer = null;
        }
        if (call == null) return;
        if (transcript == null) call.reject(error);
        else {
            JSObject data = new JSObject();
            data.put("transcript", transcript);
            if (confidence != null && Float.isFinite(confidence)) data.put("confidence", confidence);
            call.resolve(data);
        }
    }

    @PluginMethod
    public void stop(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            finish(null, "Listening stopped");
            call.resolve();
        });
    }

    @Override
    protected void handleOnPause() {
        GitGudWakeService.cancelCalibration();
        super.handleOnPause();
    }

    @Override
    protected void handleOnDestroy() {
        getActivity().runOnUiThread(() -> {
            GitGudWakeService.cancelCalibration();
            finish(null, "Listening stopped");
            finishSpeech(false);
            if (voice != null) {
                voice.shutdown();
                voice = null;
            }
            voiceReady = false;
        });
    }
}
