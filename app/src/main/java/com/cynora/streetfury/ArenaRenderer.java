package com.cynora.streetfury;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.io.InputStream;

public class ArenaRenderer {
    public static final String[] ARENA_KEYS = new String[] {
            "b1_gecekondu",
            "b2_pazar",
            "b3_liman",
            "b4_sanayi",
            "b5a_carsi",
            "b6b_plaza_cati"
    };

    public static final String[] ARENA_NAMES = new String[] {
            "GECEKONDU",
            "SEMT PAZARI",
            "LİMAN",
            "SANAYİ",
            "ÇARŞI",
            "PLAZA ÇATI"
    };

    public static final int ARENA_COUNT = ARENA_KEYS.length;

    private final Context context;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private int loadedArena = -1;
    private Bitmap arenaBitmap;

    public ArenaRenderer(Context context) {
        this.context = context;
    }

    private void ensureLoaded(int arena) {
        if (loadedArena == arena && arenaBitmap != null && !arenaBitmap.isRecycled()) {
            return;
        }
        if (arenaBitmap != null && !arenaBitmap.isRecycled()) {
            arenaBitmap.recycle();
            arenaBitmap = null;
        }
        loadedArena = arena;
        try (InputStream is = context.getAssets().open("game/arenas/" + ARENA_KEYS[arena] + ".webp")) {
            arenaBitmap = BitmapFactory.decodeStream(is);
        } catch (Throwable ignored) {
            arenaBitmap = null;
        }
    }

    public void draw(Canvas canvas, int w, int h, float groundY, int arenaIndex, float time, float cameraOffsetX) {
        int arena = ((arenaIndex % ARENA_COUNT) + ARENA_COUNT) % ARENA_COUNT;
        ensureLoaded(arena);

        if (arenaBitmap != null && !arenaBitmap.isRecycled()) {
            int bw = arenaBitmap.getWidth();
            int bh = arenaBitmap.getHeight();
            // Subtle parallax pan across the 1280x720 painted arena
            float panMargin = bw * 0.05f;
            float normCam = Math.max(-1f, Math.min(1f, cameraOffsetX / Math.max(1f, w * 0.35f)));
            int left = (int) Math.max(0, Math.min(panMargin * 2f, panMargin + normCam * panMargin));
            srcRect.set(left, 0, Math.min(bw, left + (int) (bw - panMargin * 2f)), bh);
            dstRect.set(0, 0, w, h);
            canvas.drawBitmap(arenaBitmap, srcRect, dstRect, paint);
        } else {
            canvas.drawColor(Color.rgb(18, 20, 32));
        }

        // Subtle atmospheric ground shading so fighters pop crisply
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(40, 0, 0, 0));
        canvas.drawRect(0, 0, w, h * 0.06f, paint);
    }
}
