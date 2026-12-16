package com.cynora.streetfury;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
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

        // Ground surface
        paint.setShader(floorGradient);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, groundY, w, h, paint);
        paint.setShader(null);

        // Perspective street/floor grid lines
        paint.setColor(Color.argb(50, 255, 255, 255));
        paint.setStrokeWidth(2f);
        canvas.drawLine(0, groundY, w, groundY, paint);

        float spacing = w / 8f;
        float shift = (cameraOffsetX * 0.45f) % spacing;
        for (int i = -1; i <= 9; i++) {
            float topX = i * spacing - shift;
            float botX = topX + (topX - w * 0.5f) * 0.45f;
            canvas.drawLine(topX, groundY, botX, h, paint);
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
                        Color.rgb(10, 12, 30), Color.rgb(34, 16, 56), Shader.TileMode.CLAMP);
                floorGradient = new LinearGradient(0, groundY, 0, h,
                        Color.rgb(26, 22, 42), Color.rgb(12, 10, 22), Shader.TileMode.CLAMP);
                break;
            case 1: // Harbor Docks
                skyGradient = new LinearGradient(0, 0, 0, groundY,
                        Color.rgb(8, 22, 44), Color.rgb(24, 62, 92), Shader.TileMode.CLAMP);
                floorGradient = new LinearGradient(0, groundY, 0, h,
                        Color.rgb(42, 48, 56), Color.rgb(22, 26, 32), Shader.TileMode.CLAMP);
                break;
            case 2: // Metro Underground
                skyGradient = new LinearGradient(0, 0, 0, groundY,
                        Color.rgb(20, 26, 30), Color.rgb(38, 46, 50), Shader.TileMode.CLAMP);
                floorGradient = new LinearGradient(0, groundY, 0, h,
                        Color.rgb(52, 56, 60), Color.rgb(26, 28, 32), Shader.TileMode.CLAMP);
                break;
            default: // Rooftop Helipad
                skyGradient = new LinearGradient(0, 0, 0, groundY,
                        Color.rgb(42, 16, 48), Color.rgb(196, 72, 42), Shader.TileMode.CLAMP);
                floorGradient = new LinearGradient(0, groundY, 0, h,
                        Color.rgb(58, 52, 62), Color.rgb(28, 24, 34), Shader.TileMode.CLAMP);
                break;
        }
    }

    private void drawNeonAlley(Canvas canvas, int w, int h, float groundY, float time, float camX) {
        float px = -camX * 0.15f;
        // Distant buildings
        paint.setColor(Color.rgb(18, 16, 34));
        for (int i = 0; i < 8; i++) {
            float bx = px + i * (w * 0.15f);
            float bh = groundY * (0.42f + ((i * 37) % 35) / 100f);
            canvas.drawRect(bx, groundY - bh, bx + w * 0.13f, groundY, paint);
            // Lit windows
            paint.setColor(Color.argb(120, 255, 224, 130));
            for (float wy = groundY - bh + 22; wy < groundY - 30; wy += 28) {
                for (float wx = bx + 14; wx < bx + w * 0.11f; wx += 22) {
                    if (((int) (wx + wy + i)) % 3 != 0) {
                        canvas.drawRect(wx, wy, wx + 10, wy + 14, paint);
                    }
                }
            }
            paint.setColor(Color.rgb(18, 16, 34));
        }

        // Glowing neon signs with subtle flicker
        float flicker = 0.85f + 0.15f * (float) Math.sin(time * 9.0f);
        paint.setColor(Color.argb((int) (220 * flicker), 0, 229, 255));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5f);
        canvas.drawRect(w * 0.12f + px * 1.4f, groundY * 0.34f, w * 0.28f + px * 1.4f, groundY * 0.48f, paint);

        paint.setColor(Color.argb((int) (220 * flicker), 255, 45, 135));
        canvas.drawRect(w * 0.72f + px * 1.4f, groundY * 0.28f, w * 0.88f + px * 1.4f, groundY * 0.44f, paint);
        paint.setStyle(Paint.Style.FILL);

        // Animated cyber rain
        paint.setColor(Color.argb(75, 160, 230, 255));
        paint.setStrokeWidth(2f);
        for (int i = 0; i < 36; i++) {
            float rx = ((i * 73 + time * 180f) % (w + 100)) - 50;
            float ry = ((i * 97 + time * 580f) % groundY);
            canvas.drawLine(rx, ry, rx - 8, ry + 20, paint);
        }
    }

    private void drawHarborDocks(Canvas canvas, int w, int h, float groundY, float time, float camX) {
        // Moon
        paint.setColor(Color.rgb(245, 248, 220));
        canvas.drawCircle(w * 0.78f, groundY * 0.24f, h * 0.07f, paint);

        // Ocean strip
        float seaTop = groundY * 0.68f;
        paint.setColor(Color.rgb(14, 44, 72));
        canvas.drawRect(0, seaTop, w, groundY, paint);

        // Shimmering water lines
        paint.setColor(Color.argb(95, 220, 240, 255));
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
        // Ceiling fluorescent bars
        for (int i = 0; i < 5; i++) {
            float lx = w * (0.1f + i * 0.2f);
            paint.setColor(Color.argb(200, 225, 250, 255));
            canvas.drawRect(lx - 45, h * 0.08f, lx + 45, h * 0.10f, paint);
        }

        // Passing subway train behind platform
        float trainX = ((time * 520f) % (w * 2.4f)) - w * 1.1f;
        paint.setColor(Color.rgb(66, 76, 84));
        canvas.drawRect(trainX, groundY - h * 0.30f, trainX + w * 0.95f, groundY - h * 0.05f, paint);
        paint.setColor(Color.rgb(255, 241, 168));
        for (int i = 0; i < 8; i++) {
            canvas.drawRect(trainX + 30 + i * (w * 0.11f), groundY - h * 0.24f,
                    trainX + 30 + i * (w * 0.11f) + w * 0.07f, groundY - h * 0.14f, paint);
        }

        // Concrete pillars
        float px = -camX * 0.22f;
        paint.setColor(Color.rgb(46, 54, 60));
        for (int i = 0; i < 4; i++) {
            float cx = px + w * (0.12f + i * 0.26f);
            canvas.drawRect(cx, 0, cx + w * 0.045f, groundY, paint);
        }

        // Yellow safety line on platform
        paint.setColor(Color.rgb(255, 202, 40));
        canvas.drawRect(0, groundY - 8, w, groundY, paint);
    }

    private void drawRooftopHelipad(Canvas canvas, int w, int h, float groundY, float time, float camX) {
        // Setting sun
        paint.setColor(Color.argb(210, 255, 167, 38));
        canvas.drawCircle(w * 0.5f, groundY * 0.58f, h * 0.16f, paint);

        // City skyline silhouettes
        float px = -camX * 0.12f;
        paint.setColor(Color.rgb(26, 16, 36));
        for (int i = 0; i < 12; i++) {
            float bx = px + i * (w * 0.095f) - 40;
            float bh = groundY * (0.25f + ((i * 53) % 45) / 100f);
            canvas.drawRect(bx, groundY - bh, bx + w * 0.085f, groundY, paint);
        }

        // Rooftop guardrail
        paint.setColor(Color.rgb(70, 64, 82));
        paint.setStrokeWidth(4f);
        canvas.drawLine(0, groundY - 32, w, groundY - 32, paint);
        for (int i = 0; i < 14; i++) {
            float rx = i * (w / 13f);
            canvas.drawLine(rx, groundY - 32, rx, groundY, paint);
        }

        // Floating embers
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(160, 255, 180, 60));
        for (int i = 0; i < 20; i++) {
            float ex = ((i * 89 + time * 45f) % w);
            float ey = groundY - ((i * 57 + time * 70f) % (groundY * 0.8f));
            canvas.drawCircle(ex, ey, 3.5f, paint);
        }
    }
}
