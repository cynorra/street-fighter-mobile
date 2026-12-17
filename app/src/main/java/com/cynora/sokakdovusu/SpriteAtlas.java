package com.cynora.sokakdovusu;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class SpriteAtlas {
    private static final Map<String, SpriteAtlas> CACHE = new HashMap<>();

    private final Bitmap sheet;
    private final Map<String, List<Rect>> animations = new HashMap<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF dstRect = new RectF();
    private final Path clipPath = new Path();

    private static final ColorMatrixColorFilter WHITE_FLASH_FILTER = new ColorMatrixColorFilter(new float[] {
            1f, 0f, 0f, 0f, 180f,
            0f, 1f, 0f, 0f, 180f,
            0f, 0f, 1f, 0f, 180f,
            0f, 0f, 0f, 1f, 0f
    });

    private SpriteAtlas(Bitmap sheet, Map<String, List<Rect>> animations) {
        this.sheet = sheet;
        this.animations.putAll(animations);
    }

    public static synchronized SpriteAtlas load(Context context, String spriteKey) {
        SpriteAtlas cached = CACHE.get(spriteKey);
        if (cached != null && cached.sheet != null && !cached.sheet.isRecycled()) {
            return cached;
        }
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp;
            try (InputStream is = context.getAssets().open("game/sprites/" + spriteKey + ".webp")) {
                bmp = BitmapFactory.decodeStream(is, null, opts);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    context.getAssets().open("game/sprites/" + spriteKey + ".json"), "UTF-8"))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
            JSONObject root = new JSONObject(sb.toString());
            JSONObject framesObj = root.getJSONObject("frames");

            Map<String, Map<Integer, Rect>> grouped = new HashMap<>();
            Iterator<String> it = framesObj.keys();
            while (it.hasNext()) {
                String key = it.next();
                int idx = key.lastIndexOf('_');
                if (idx <= 0) continue;
                String anim = key.substring(0, idx);
                int frameNum;
                try {
                    frameNum = Integer.parseInt(key.substring(idx + 1));
                } catch (NumberFormatException e) {
                    continue;
                }
                JSONArray arr = framesObj.getJSONArray(key);
                int x = arr.getInt(0);
                int y = arr.getInt(1);
                int w = arr.getInt(2);
                int h = arr.getInt(3);
                Map<Integer, Rect> map = grouped.get(anim);
                if (map == null) {
                    map = new HashMap<>();
                    grouped.put(anim, map);
                }
                map.put(frameNum, new Rect(x, y, x + w, y + h));
            }

            Map<String, List<Rect>> ordered = new HashMap<>();
            for (Map.Entry<String, Map<Integer, Rect>> entry : grouped.entrySet()) {
                Map<Integer, Rect> m = entry.getValue();
                int maxIdx = 0;
                for (int k : m.keySet()) {
                    if (k > maxIdx) maxIdx = k;
                }
                List<Rect> list = new ArrayList<>();
                for (int i = 0; i <= maxIdx; i++) {
                    Rect r = m.get(i);
                    if (r != null) list.add(r);
                }
                if (!list.isEmpty()) {
                    ordered.put(entry.getKey(), list);
                }
            }

            SpriteAtlas atlas = new SpriteAtlas(bmp, ordered);
            CACHE.put(spriteKey, atlas);
            return atlas;
        } catch (Throwable t) {
            return null;
        }
    }

    public int getFrameCount(String anim) {
        List<Rect> list = animations.get(anim);
        return (list != null) ? list.size() : 0;
    }

    public void drawFrame(
            Canvas canvas,
            String anim,
            int frameIndex,
            float cx,
            float footY,
            float drawSize,
            int facing,
            int alpha,
            boolean hitFlash
    ) {
        if (sheet == null || sheet.isRecycled()) return;
        List<Rect> frames = animations.get(anim);
        if (frames == null || frames.isEmpty()) {
            frames = animations.get("idle");
        }
        if (frames == null || frames.isEmpty()) return;

        int safeIdx = Math.max(0, Math.min(frames.size() - 1, frameIndex));
        Rect src = frames.get(safeIdx);

        paint.setAlpha(Math.max(0, Math.min(255, alpha)));
        paint.setColorFilter(hitFlash ? WHITE_FLASH_FILTER : null);

        canvas.save();
        canvas.translate(cx, footY);
        canvas.scale(facing, 1f);
        dstRect.set(-drawSize * 0.5f, -drawSize * 0.90f, drawSize * 0.5f, drawSize * 0.10f);
        canvas.drawBitmap(sheet, src, dstRect, paint);
        canvas.restore();

        paint.setColorFilter(null);
        paint.setAlpha(255);
    }

    public void drawPortraitCircle(Canvas canvas, float cx, float cy, float radius) {
        if (sheet == null || sheet.isRecycled()) return;
        List<Rect> frames = animations.get("idle");
        if (frames == null || frames.isEmpty()) return;
        Rect full = frames.get(0);
        // Crop upper-middle head area of the sprite
        int fw = full.width();
        int fh = full.height();
        Rect headSrc = new Rect(
                full.left + (int) (fw * 0.24f),
                full.top + (int) (fh * 0.14f),
                full.left + (int) (fw * 0.76f),
                full.top + (int) (fh * 0.66f)
        );
        canvas.save();
        clipPath.reset();
        clipPath.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(clipPath);
        dstRect.set(cx - radius, cy - radius, cx + radius, cy + radius);
        canvas.drawBitmap(sheet, headSrc, dstRect, paint);
        canvas.restore();
    }
}
