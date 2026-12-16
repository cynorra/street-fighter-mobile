package com.cynora.streetfury;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SoundEngine {
    private static final int SAMPLE_RATE = 22050;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean enabled = true;

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void playPunch() {
        playSynth(180f, 70f, 85, 0.35f, true);
    }

    public void playKick() {
        playSynth(140f, 52f, 115, 0.42f, true);
    }

    public void playHeavyHit() {
        playSynth(110f, 38f, 165, 0.55f, true);
    }

    public void playBlock() {
        playSynth(620f, 310f, 75, 0.32f, false);
    }

    public void playSpecial() {
        playSynth(240f, 860f, 260, 0.48f, false);
    }

    public void playKO() {
        playSynth(220f, 40f, 420, 0.60f, true);
    }

    public void playRoundBell() {
        playSynth(880f, 880f, 220, 0.30f, false);
    }

    public void playUiClick() {
        playSynth(520f, 740f, 45, 0.22f, false);
    }

    public void playVictory() {
        if (!enabled) return;
        executor.execute(() -> {
            emitTone(523f, 523f, 110, 0.30f, false);
            emitTone(659f, 659f, 110, 0.30f, false);
            emitTone(784f, 1046f, 240, 0.36f, false);
        });
    }

    private void playSynth(float startFreq, float endFreq, int durationMs, float volume, boolean withNoise) {
        if (!enabled) return;
        executor.execute(() -> emitTone(startFreq, endFreq, durationMs, volume, withNoise));
    }

    private void emitTone(float startFreq, float endFreq, int durationMs, float volume, boolean withNoise) {
        int numSamples = (SAMPLE_RATE * durationMs) / 1000;
        if (numSamples <= 0) return;

        short[] buffer = new short[numSamples];
        double phase = 0.0;
        long seed = 1337L ^ System.nanoTime();

        for (int i = 0; i < numSamples; i++) {
            float t = (float) i / (float) numSamples;
            float env = (1.0f - t) * (1.0f - t);
            float freq = startFreq + (endFreq - startFreq) * t;
            phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
            double wave = Math.sin(phase);
            if (withNoise) {
                seed = (seed * 1103515245L + 12345L) & 0x7fffffffL;
                double noise = ((seed / (double) 0x7fffffffL) * 2.0 - 1.0);
                wave = wave * 0.55 + noise * 0.45;
            }
            int sample = (int) (wave * env * volume * Short.MAX_VALUE);
            if (sample > Short.MAX_VALUE) sample = Short.MAX_VALUE;
            if (sample < Short.MIN_VALUE) sample = Short.MIN_VALUE;
            buffer[i] = (short) sample;
        }

        AudioTrack track = null;
        try {
            int minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
            );
            int bufBytes = Math.max(minBuf, numSamples * 2);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();

            track.write(buffer, 0, numSamples);
            track.play();
            Thread.sleep(durationMs + 15L);
        } catch (Throwable ignored) {
            // Audio device unavailable on headless/emulator; fail silently
        } finally {
            if (track != null) {
                try {
                    track.stop();
                } catch (Throwable ignored) {
                }
                try {
                    track.release();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public void release() {
        executor.shutdownNow();
    }
}
