package com.gitgud.app;

/** Device-local wake phrase selection; only reviewed packaged profiles are accepted. */
final class WakeProfile {
    static final String DEFAULT_PHRASE = "kivo";
    static final String DEFAULT_SENSITIVITY = "balanced";
    final String phrase;
    final String sensitivity;

    private WakeProfile(String phrase, String sensitivity) {
        this.phrase = phrase;
        this.sensitivity = sensitivity;
    }

    static WakeProfile create(String phrase, String sensitivity) {
        if (!("kivo".equals(phrase) || "zuno".equals(phrase) || "nova".equals(phrase))) return null;
        if (!("balanced".equals(sensitivity) || "high".equals(sensitivity) || "conservative".equals(sensitivity))) return null;
        return new WakeProfile(phrase, sensitivity);
    }

    static WakeProfile defaults() { return create(DEFAULT_PHRASE, DEFAULT_SENSITIVITY); }

    String spokenPhrase() {
        switch (phrase) {
            case "zuno": return "Hey Zuno";
            case "nova": return "Hey Nova";
            default: return "Hey Kivo";
        }
    }

    String keywordAsset() { return "nova-kws/keywords-" + phrase + "-" + sensitivity + ".txt"; }
}
