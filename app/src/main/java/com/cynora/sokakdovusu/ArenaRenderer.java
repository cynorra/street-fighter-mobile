package com.cynora.sokakdovusu;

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
            "b5b_metro",
            "b6a_plaza_lobi",
            "b6b_plaza_cati"
    };

    public static final String[] ARENA_NAMES = new String[] {
            "1. GECEKONDU",
            "2. SEMT PAZARI",
            "3. LİMAN",
            "4. SANAYİ",
            "5. ÇARŞI",
            "6. METRO",
            "7. PLAZA LOBİ",
            "8. PLAZA ÇATI"
    };

    public static final int ARENA_COUNT = ARENA_KEYS.length;

    private final Context context;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private int loadedArena = -1;
    private Bitmap arenaBitmap;
    private Bitmap mapBitmap;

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

    public void drawArena(Canvas canvas, int w, int h, int arenaIndex, float cameraOffsetNorm) {
        int arena = ((arenaIndex % ARENA_COUNT) + ARENA_COUNT) % ARENA_COUNT;
        ensureLoaded(arena);

        if (arenaBitmap != null && !arenaBitmap.isRecycled()) {
            int bw = arenaBitmap.getWidth();
            int bh = arenaBitmap.getHeight();
            float panMargin = bw * 0.04f;
            float norm = Math.max(-1f, Math.min(1f, cameraOffsetNorm));
            int left = (int) Math.max(0, Math.min(panMargin * 2f, panMargin + norm * panMargin));
            srcRect.set(left, 0, Math.min(bw, left + (int) (bw - panMargin * 2f)), bh);
            dstRect.set(0, 0, w, h);
            canvas.drawBitmap(arenaBitmap, srcRect, dstRect, paint);
        } else {
            canvas.drawColor(Color.rgb(28, 22, 36));
        }
    }

    public void drawWorldMap(Canvas canvas, int w, int h) {
        if (mapBitmap == null || mapBitmap.isRecycled()) {
            try (InputStream is = context.getAssets().open("game/arenas/map.webp")) {
                mapBitmap = BitmapFactory.decodeStream(is);
            } catch (Throwable ignored) {
                mapBitmap = null;
            }
        }
        if (mapBitmap != null && !mapBitmap.isRecycled()) {
            srcRect.set(0, 0, mapBitmap.getWidth(), mapBitmap.getHeight());
            dstRect.set(0, 0, w, h);
            canvas.drawBitmap(mapBitmap, srcRect, dstRect, paint);
        } else {
            canvas.drawColor(Color.rgb(22, 30, 44));
        }
    }
}
