package com.cynora.sokakdovusu;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SoundEngine {
    private static final int SAMPLE_RATE = 22050;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean enabled = true;
    private volatile boolean musicEnabled = true;
    private volatile boolean musicRunning = false;
    private Thread musicThread;

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void setMusicEnabled(boolean enabled) {
        this.musicEnabled = enabled;
        if (enabled) {
            startMusic();
        } else {
            stopMusic();
        }
    }

    public synchronized void startMusic() {
        if (!musicEnabled || musicRunning) return;
        musicRunning = true;
        musicThread = new Thread(this::runBgmLoop, "SokakBgmThread");
        musicThread.start();
    }

    public synchronized void stopMusic() {
        musicRunning = false;
        if (musicThread != null) {
            musicThread.interrupt();
            musicThread = null;
        }
    }

    private void runBgmLoop() {
        // Energetic retro street-arcade bass + synth loop (minor pentatonic)
        final float[] bassNotes = new float[] {
                110f, 110f, 130.8f, 146.8f, 110f, 110f, 164.8f, 146.8f,
                98f, 98f, 110f, 130.8f, 87.3f, 98f, 110f, 130.8f
        };
        final float[] leadNotes = new float[] {
                440f, 0f, 523.2f, 587.3f, 659.2f, 587.3f, 523.2f, 440f,
                392f, 0f, 440f, 523.2f, 440f, 392f, 329.6f, 0f
        };
        final int stepSamples = SAMPLE_RATE / 5; // 200ms per 16th-note step
        short[] chunk = new short[stepSamples];
        AudioTrack track = null;
        try {
            int minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(minBuf, stepSamples * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();

            int step = 0;
            double bassPhase = 0.0;
            double leadPhase = 0.0;
            while (musicRunning && musicEnabled) {
                float bf = bassNotes[step % bassNotes.length];
                float lf = leadNotes[step % leadNotes.length];
                for (int i = 0; i < stepSamples; i++) {
                    float t = i / (float) stepSamples;
                    float env = (1f - t * 0.65f);
                    bassPhase += (2.0 * Math.PI * bf) / SAMPLE_RATE;
                    double bass = Math.sin(bassPhase) * 0.65 + (Math.sin(bassPhase) >= 0 ? 0.35 : -0.35);
                    double lead = 0.0;
                    if (lf > 0f) {
                        leadPhase += (2.0 * Math.PI * lf) / SAMPLE_RATE;
                        lead = Math.sin(leadPhase) * 0.45 * (1f - t * 0.8f);
                    }
                    double mix = (bass * 0.075 * env) + (lead * 0.065);
                    int s = (int) (mix * Short.MAX_VALUE);
                    if (s > Short.MAX_VALUE) s = Short.MAX_VALUE;
                    if (s < Short.MIN_VALUE) s = Short.MIN_VALUE;
                    chunk[i] = (short) s;
                }
                track.write(chunk, 0, stepSamples);
                step++;
            }
        } catch (Throwable ignored) {
        } finally {
            if (track != null) {
                try { track.stop(); } catch (Throwable ignored) {}
                try { track.release(); } catch (Throwable ignored) {}
            }
        }
    }

    public void playPunch() { playSynth(185f, 68f, 80, 0.36f, true); }
    public void playKick() { playSynth(140f, 50f, 110, 0.42f, true); }
    public void playHeavyHit() { playSynth(110f, 36f, 165, 0.56f, true); }
    public void playSpecial() { playSynth(240f, 880f, 260, 0.48f, false); }
    public void playDash() { playSynth(420f, 180f, 75, 0.24f, true); }
    public void playKO() { playSynth(210f, 40f, 380, 0.58f, true); }
    public void playCoin() { playSynth(880f, 1320f, 95, 0.28f, false); }
    public void playHeart() { playSynth(523f, 1046f, 130, 0.32f, false); }
    public void playUiClick() { playSynth(520f, 740f, 42, 0.22f, false); }

    public void playVictory() {
        if (!enabled) return;
        executor.execute(() -> {
            emitTone(523f, 523f, 105, 0.30f, false);
            emitTone(659f, 659f, 105, 0.30f, false);
            emitTone(784f, 1046f, 230, 0.36f, false);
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
                    SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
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
        } finally {
            if (track != null) {
                try { track.stop(); } catch (Throwable ignored) {}
                try { track.release(); } catch (Throwable ignored) {}
            }
        }
    }

    public void release() {
        stopMusic();
        executor.shutdownNow();
    }
}
