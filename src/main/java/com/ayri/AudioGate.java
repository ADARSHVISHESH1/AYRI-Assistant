package com.ayri;

public class AudioGate {

    private static final long ECHO_COOLDOWN_MS = 500L;

    private static volatile boolean speaking = false;
    private static volatile long muteUntilMs = 0L;

    public static void onSpeakingStart() {
        speaking = true;
    }

    public static void onSpeakingEnd() {
        speaking = false;
        muteUntilMs = System.currentTimeMillis() + ECHO_COOLDOWN_MS;
    }

    public static boolean shouldSendMicAudio() {
        if (speaking) {
            return false;
        }
        return System.currentTimeMillis() >= muteUntilMs;
    }
}