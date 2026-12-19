package com.gitgud.app;

import android.content.Context;

/** Build variant without bundled Sherpa dependencies. */
final class NovaKeywordDetector {
    interface Callback {
        void listening(NovaKeywordDetector source);
        void detected(NovaKeywordDetector source);
        void stopped(NovaKeywordDetector source, boolean released, boolean failed);
    }
    static boolean available() { return false; }
    NovaKeywordDetector(Context context, WakeProfile profile, Callback callback) { }
    void start() { throw new IllegalStateException("Sherpa is not included in this build"); }
    void requestStop() { }
}
