package com.cynora.streetfury;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

public class ArenaRenderer {
    public static final int ARENA_COUNT = 4;

    public static final String[] ARENA_NAMES = new String[] {
            "NEON ALLEY",
            "HARBOR DOCKS",
            "METRO UNDERGROUND",
            "ROOFTOP HELIPAD"
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int cachedArena = -1;
    private int cachedW = -1;
    private int cachedH = -1;
    private LinearGradient skyGradient;
    private LinearGradient floorGradient;

    public void draw(Canvas canvas, int w, int h, float groundY, int arenaIndex, float time, float cameraOffsetX) {
        int arena = ((arenaIndex % ARENA_COUNT) + ARENA_COUNT) % ARENA_COUNT;
        ensureGradients(arena, w, h, groundY);

        // Sky / backdrop
        paint.setShader(skyGradient);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, 0, w, groundY, paint);
        paint.setShader(null);

        switch (arena) {
            case 0:
                drawNeonAlley(canvas, w, h, groundY, time, cameraOffsetX);
                break;
            case 1:
                drawHarborDocks(canvas, w, h, groundY, time, cameraOffsetX);
                break;
            case 2:
                drawMetroUnderground(canvas, w, h, groundY, time, cameraOffsetX);
                break;
            default:
                drawRooftopHelipad(canvas, w, h, groundY, time, cameraOffsetX);
                break;
        }

        // Animated cheering background crowd silhouettes along the street edge
        drawCrowdSilhouettes(canvas, w, groundY, time, cameraOffsetX);

        // Ground surface
        paint.setShader(floorGradient);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, groundY, w, h, paint);
        paint.setShader(null);

        // Wet floor neon reflections for Neon Alley / Metro
        if (arena == 0) {
            paint.setColor(Color.argb(42, 0, 229, 255));
            canvas.drawOval(w * 0.12f, groundY + 12f, w * 0.34f, groundY + (h - groundY) * 0.65f, paint);
            paint.setColor(Color.argb(42, 255, 45, 135));
            canvas.drawOval(w * 0.68f, groundY + 14f, w * 0.90f, groundY + (h - groundY) * 0.65f, paint);
        }

        // Perspective street/floor grid lines
        paint.setColor(Color.argb(65, 255, 255, 255));
        paint.setStrokeWidth(2.5f);
        canvas.drawLine(0, groundY, w, groundY, paint);

        float spacing = w / 8f;
        float shift = (cameraOffsetX * 0.45f) % spacing;
        for (int i = -1; i <= 9; i++) {
            float topX = i * spacing - shift;
            float botX = topX + (topX - w * 0.5f) * 0.45f;
            canvas.drawLine(topX, groundY, botX, h, paint);
        }

        // Subtle atmospheric top/bottom vignette
        paint.setColor(Color.argb(55, 0, 0, 0));
        canvas.drawRect(0, 0, w, h * 0.04f, paint);
    }

    private void drawCrowdSilhouettes(Canvas canvas, int w, float groundY, float time, float camX) {
        float px = -camX * 0.30f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(190, 12, 14, 24));
        for (int i = 0; i < 11; i++) {
            float cx = px + w * (0.06f + i * 0.09f);
            float cheer = (float) Math.abs(Math.sin(time * (3.5f + (i % 3)) + i * 1.7f)) * 9f;
            float bodyH = 44f + (i % 3) * 8f;
            // Shoulders/torso
            canvas.drawRoundRect(cx - 15f, groundY - bodyH - cheer, cx + 15f, groundY, 10f, 10f, paint);
            // Head
            canvas.drawCircle(cx, groundY - bodyH - 12f - cheer, 11f, paint);
            // Raised cheering arm on alternating spectators
            if ((i + (int) (time * 2f)) % 3 == 0) {
                paint.setStrokeWidth(6f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(cx + 12f, groundY - bodyH + 6f - cheer, cx + 22f, groundY - bodyH - 20f - cheer, paint);
            }
        }
    }

    private void ensureGradients(int arena, int w, int h, float groundY) {
        if (cachedArena == arena && cachedW == w && cachedH == h) return;
        cachedArena = arena;
        cachedW = w;
        cachedH = h;

        switch (arena) {
            case 0: // Neon Alley
                skyGradient = new LinearGradient(0, 0, 0, groundY,
                        Color.rgb(8, 10, 28), Color.rgb(38, 14, 64), Shader.TileMode.CLAMP);
                floorGradient = new LinearGradient(0, groundY, 0, h,
                        Color.rgb(28, 22, 46), Color.rgb(10, 8, 20), Shader.TileMode.CLAMP);
                break;
            case 1: // Harbor Docks
                skyGradient = new LinearGradient(0, 0, 0, groundY,
                        Color.rgb(6, 18, 40), Color.rgb(22, 64, 96), Shader.TileMode.CLAMP);
                floorGradient = new LinearGradient(0, groundY, 0, h,
                        Color.rgb(42, 48, 58), Color.rgb(18, 22, 28), Shader.TileMode.CLAMP);
                break;
            case 2: // Metro Underground
                skyGradient = new LinearGradient(0, 0, 0, groundY,
                        Color.rgb(18, 24, 28), Color.rgb(38, 48, 54), Shader.TileMode.CLAMP);
                floorGradient = new LinearGradient(0, groundY, 0, h,
                        Color.rgb(54, 58, 64), Color.rgb(24, 26, 30), Shader.TileMode.CLAMP);
                break;
            default: // Rooftop Helipad
                skyGradient = new LinearGradient(0, 0, 0, groundY,
                        Color.rgb(34, 12, 46), Color.rgb(208, 74, 38), Shader.TileMode.CLAMP);
                floorGradient = new LinearGradient(0, groundY, 0, h,
                        Color.rgb(58, 50, 64), Color.rgb(24, 20, 32), Shader.TileMode.CLAMP);
                break;
        }
    }

    private void drawNeonAlley(Canvas canvas, int w, int h, float groundY, float time, float camX) {
        float px = -camX * 0.15f;
        paint.setColor(Color.rgb(16, 14, 32));
        for (int i = 0; i < 8; i++) {
            float bx = px + i * (w * 0.15f);
            float bh = groundY * (0.44f + ((i * 37) % 35) / 100f);
            canvas.drawRect(bx, groundY - bh, bx + w * 0.13f, groundY, paint);
            paint.setColor(Color.argb(125, 255, 224, 130));
            for (float wy = groundY - bh + 22; wy < groundY - 45; wy += 28) {
                for (float wx = bx + 14; wx < bx + w * 0.11f; wx += 22) {
                    if (((int) (wx + wy + i)) % 3 != 0) {
                        canvas.drawRect(wx, wy, wx + 10, wy + 14, paint);
                    }
                }
            }
            paint.setColor(Color.rgb(16, 14, 32));
        }

        // Volumetric streetlamp glow cones
        for (int i = 0; i < 2; i++) {
            float lx = (i == 0 ? w * 0.22f : w * 0.78f) + px * 1.3f;
            paint.setColor(Color.argb(35, 255, 224, 130));
            path.reset();
            path.moveTo(lx, groundY * 0.24f);
            path.lineTo(lx - w * 0.12f, groundY);
            path.lineTo(lx + w * 0.12f, groundY);
            path.close();
            canvas.drawPath(path, paint);
        }

        // Glowing neon billboards with flicker
        float flicker = 0.82f + 0.18f * (float) Math.sin(time * 11.0f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5f);
        paint.setColor(Color.argb((int) (230 * flicker), 0, 229, 255));
        canvas.drawRect(w * 0.12f + px * 1.4f, groundY * 0.32f, w * 0.29f + px * 1.4f, groundY * 0.47f, paint);

        paint.setColor(Color.argb((int) (230 * flicker), 255, 45, 135));
        canvas.drawRect(w * 0.71f + px * 1.4f, groundY * 0.27f, w * 0.88f + px * 1.4f, groundY * 0.43f, paint);
        paint.setStyle(Paint.Style.FILL);

        // Animated cyber rain
        paint.setColor(Color.argb(85, 160, 230, 255));
        paint.setStrokeWidth(2f);
        for (int i = 0; i < 42; i++) {
            float rx = ((i * 73 + time * 190f) % (w + 100)) - 50;
            float ry = ((i * 97 + time * 620f) % groundY);
            canvas.drawLine(rx, ry, rx - 9, ry + 22, paint);
        }
    }

    private void drawHarborDocks(Canvas canvas, int w, int h, float groundY, float time, float camX) {
        // Moon + glow halo
        paint.setColor(Color.argb(45, 245, 248, 220));
        canvas.drawCircle(w * 0.78f, groundY * 0.24f, h * 0.12f, paint);
        paint.setColor(Color.rgb(245, 248, 220));
        canvas.drawCircle(w * 0.78f, groundY * 0.24f, h * 0.068f, paint);

        // Sweeping harbor searchlight beam
        float sweep = (float) Math.sin(time * 0.9f) * w * 0.25f;
        paint.setColor(Color.argb(32, 180, 240, 255));
        path.reset();
        path.moveTo(w * 0.88f, groundY * 0.55f);
        path.lineTo(w * 0.40f + sweep, 0f);
        path.lineTo(w * 0.54f + sweep, 0f);
        path.close();
        canvas.drawPath(path, paint);

        // Ocean strip
        float seaTop = groundY * 0.68f;
        paint.setColor(Color.rgb(12, 42, 70));
        canvas.drawRect(0, seaTop, w, groundY, paint);

        paint.setColor(Color.argb(105, 220, 240, 255));
        paint.setStrokeWidth(3f);
        for (int i = 0; i < 12; i++) {
            float y = seaTop + 10 + i * ((groundY - seaTop) / 12f);
            float wave = (float) Math.sin(time * 2.5f + i) * 18f;
            canvas.drawLine(w * 0.62f + wave, y, w * 0.90f + wave, y, paint);
        }

        // Shipping containers
        float px = -camX * 0.25f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(178, 52, 42));
        canvas.drawRect(w * 0.06f + px, groundY - h * 0.20f, w * 0.26f + px, groundY, paint);
        paint.setColor(Color.rgb(34, 96, 152));
        canvas.drawRect(w * 0.27f + px, groundY - h * 0.16f, w * 0.45f + px, groundY, paint);
        paint.setColor(Color.rgb(214, 152, 32));
        canvas.drawRect(w * 0.10f + px, groundY - h * 0.34f, w * 0.28f + px, groundY - h * 0.20f, paint);
    }

    private void drawMetroUnderground(Canvas canvas, int w, int h, float groundY, float time, float camX) {
        // Ceiling fluorescent bars + light pools
        for (int i = 0; i < 5; i++) {
            float lx = w * (0.1f + i * 0.2f);
            float flicker = (i == 2 && ((int) (time * 9f)) % 7 == 0) ? 0.35f : 1.0f;
            paint.setColor(Color.argb((int) (215 * flicker), 225, 250, 255));
            canvas.drawRect(lx - 45, h * 0.08f, lx + 45, h * 0.10f, paint);
            paint.setColor(Color.argb((int) (26 * flicker), 200, 245, 255));
            canvas.drawOval(lx - 110, h * 0.10f, lx + 110, groundY, paint);
        }

        // Passing subway train
        float trainX = ((time * 540f) % (w * 2.4f)) - w * 1.1f;
        paint.setColor(Color.rgb(66, 76, 86));
        canvas.drawRect(trainX, groundY - h * 0.30f, trainX + w * 0.95f, groundY - h * 0.05f, paint);
        paint.setColor(Color.rgb(255, 241, 168));
        for (int i = 0; i < 8; i++) {
            canvas.drawRect(trainX + 30 + i * (w * 0.11f), groundY - h * 0.24f,
                    trainX + 30 + i * (w * 0.11f) + w * 0.07f, groundY - h * 0.14f, paint);
        }

        float px = -camX * 0.22f;
        paint.setColor(Color.rgb(44, 52, 58));
        for (int i = 0; i < 4; i++) {
            float cx = px + w * (0.12f + i * 0.26f);
            canvas.drawRect(cx, 0, cx + w * 0.045f, groundY, paint);
        }

        paint.setColor(Color.rgb(255, 202, 40));
        canvas.drawRect(0, groundY - 8, w, groundY, paint);
    }

    private void drawRooftopHelipad(Canvas canvas, int w, int h, float groundY, float time, float camX) {
        // Setting sun + fiery halo
        paint.setColor(Color.argb(65, 255, 110, 40));
        canvas.drawCircle(w * 0.5f, groundY * 0.56f, h * 0.24f, paint);
        paint.setColor(Color.argb(225, 255, 175, 42));
        canvas.drawCircle(w * 0.5f, groundY * 0.56f, h * 0.15f, paint);

        // City skyline silhouettes
        float px = -camX * 0.12f;
        paint.setColor(Color.rgb(24, 14, 34));
        for (int i = 0; i < 12; i++) {
            float bx = px + i * (w * 0.095f) - 40;
            float bh = groundY * (0.25f + ((i * 53) % 45) / 100f);
            canvas.drawRect(bx, groundY - bh, bx + w * 0.085f, groundY, paint);
        }

        // Rooftop guardrail + blinking red aviation beacons
        paint.setColor(Color.rgb(70, 64, 82));
        paint.setStrokeWidth(4f);
        canvas.drawLine(0, groundY - 32, w, groundY - 32, paint);
        for (int i = 0; i < 14; i++) {
            float rx = i * (w / 13f);
            canvas.drawLine(rx, groundY - 32, rx, groundY, paint);
        }
        float blink = (float) Math.abs(Math.sin(time * 4f));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb((int) (220 * blink), 255, 40, 40));
        canvas.drawCircle(w * 0.08f, groundY - 36, 7f, paint);
        canvas.drawCircle(w * 0.92f, groundY - 36, 7f, paint);

        // Floating embers
        paint.setColor(Color.argb(175, 255, 185, 65));
        for (int i = 0; i < 24; i++) {
            float ex = ((i * 89 + time * 48f) % w);
            float ey = groundY - ((i * 57 + time * 76f) % (groundY * 0.8f));
            canvas.drawCircle(ex, ey, 3.8f, paint);
        }
    }
}
