package com.cynora.streetfury;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class CombatEffects {
    public static class Projectile {
        public final boolean fromPlayer;
        public final FighterProfile.SpecialType type;
        public final int color;
        public final int damage;
        public float x;
        public float y;
        public float vx;
        public float radius;
        public float life;
        public boolean alive = true;

        public Projectile(boolean fromPlayer, FighterProfile.SpecialType type, int color,
                          int damage, float x, float y, float vx, float radius, float life) {
            this.fromPlayer = fromPlayer;
            this.type = type;
            this.color = color;
            this.damage = damage;
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.radius = radius;
            this.life = life;
        }

        public RectF getHitbox() {
            return new RectF(x - radius, y - radius, x + radius, y + radius);
        }
    }

    public static class Particle {
        public float x, y, vx, vy, size, life, maxLife, gravity;
        public int color;

        public Particle(float x, float y, float vx, float vy, float size, float life, float gravity, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.life = life;
            this.maxLife = life;
            this.gravity = gravity;
            this.color = color;
        }
    }

    public static class Shockwave {
        public float x, y, radius, maxRadius, life, maxLife, strokeWidth;
        public int color;

        public Shockwave(float x, float y, float maxRadius, float strokeWidth, float life, int color) {
            this.x = x;
            this.y = y;
            this.radius = 12f;
            this.maxRadius = maxRadius;
            this.strokeWidth = strokeWidth;
            this.life = life;
            this.maxLife = life;
            this.color = color;
        }
    }

    public static class SlashArc {
        public float x, y, radius, startAngle, sweepAngle, life, maxLife;
        public int color;

        public SlashArc(float x, float y, float radius, float startAngle, float sweepAngle, float life, int color) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.startAngle = startAngle;
            this.sweepAngle = sweepAngle;
            this.life = life;
            this.maxLife = life;
            this.color = color;
        }
    }

    public static class FloatingText {
        public String text;
        public float x, y, vy, life, maxLife, textSize;
        public int color;

        public FloatingText(String text, float x, float y, int color, float textSize, float life) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.vy = -90f;
            this.color = color;
            this.textSize = textSize;
            this.life = life;
            this.maxLife = life;
        }
    }

    public final List<Projectile> projectiles = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final List<Shockwave> shockwaves = new ArrayList<>();
    private final List<SlashArc> slashes = new ArrayList<>();
    private final List<FloatingText> texts = new ArrayList<>();
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    public float screenFlashTimer = 0f;
    public float screenFlashMax = 0.25f;
    public int screenFlashColor = Color.WHITE;

    public void clear() {
        projectiles.clear();
        particles.clear();
        shockwaves.clear();
        slashes.clear();
        texts.clear();
        screenFlashTimer = 0f;
    }

    public void triggerScreenFlash(int color, float duration) {
        screenFlashColor = color;
        screenFlashMax = Math.max(0.05f, duration);
        screenFlashTimer = duration;
    }

    public void spawnProjectile(Projectile p) {
        projectiles.add(p);
    }

    public void spawnShockwave(float x, float y, float maxRadius, float strokeWidth, float life, int color) {
        shockwaves.add(new Shockwave(x, y, maxRadius, strokeWidth, life, color));
    }

    public void spawnSlashArc(float x, float y, int facing, int color, boolean heavy) {
        float start = (facing > 0) ? -55f : 125f;
        float sweep = (facing > 0) ? 110f : -110f;
        slashes.add(new SlashArc(x, y, heavy ? 82f : 56f, start, sweep, heavy ? 0.22f : 0.16f, color));
    }

    public void spawnGroundDust(float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            float vx = (random.nextFloat() * 2f - 1f) * 140f;
            float vy = -35f - random.nextFloat() * 75f;
            float size = 8f + random.nextFloat() * 12f;
            float life = 0.30f + random.nextFloat() * 0.22f;
            particles.add(new Particle(x + (random.nextFloat() * 24f - 12f), y - 4f, vx, vy, size, life, 120f, Color.rgb(180, 185, 195)));
        }
    }

    public void spawnHitSparks(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            float speed = 130f + random.nextFloat() * 380f;
            float vx = (float) Math.cos(angle) * speed;
            float vy = (float) Math.sin(angle) * speed - 70f;
            float size = 4f + random.nextFloat() * 7.5f;
            float life = 0.22f + random.nextFloat() * 0.30f;
            particles.add(new Particle(x, y, vx, vy, size, life, 640f, (i % 3 == 0) ? Color.WHITE : color));
        }
    }

    public void spawnFloatingText(String text, float x, float y, int color, float textSize) {
        texts.add(new FloatingText(text, x, y, color, textSize, 0.90f));
    }

    public void update(float dt, float arenaWidth) {
        if (screenFlashTimer > 0f) {
            screenFlashTimer = Math.max(0f, screenFlashTimer - dt);
        }

        Iterator<Projectile> pit = projectiles.iterator();
        while (pit.hasNext()) {
            Projectile p = pit.next();
            p.x += p.vx * dt;
            p.life -= dt;
            if (p.type == FighterProfile.SpecialType.FLAME_TORNADO || p.type == FighterProfile.SpecialType.ENERGY_WAVE) {
                spawnHitSparks(p.x - Math.signum(p.vx) * p.radius * 0.6f, p.y, p.color, 1);
            }
            if (!p.alive || p.life <= 0f || p.x < -120f || p.x > arenaWidth + 120f) {
                pit.remove();
            }
        }

        Iterator<Shockwave> swIt = shockwaves.iterator();
        while (swIt.hasNext()) {
            Shockwave sw = swIt.next();
            sw.life -= dt;
            float progress = 1f - Math.max(0f, sw.life / sw.maxLife);
            sw.radius = 12f + (sw.maxRadius - 12f) * (1f - (1f - progress) * (1f - progress));
            if (sw.life <= 0f) swIt.remove();
        }

        Iterator<SlashArc> slIt = slashes.iterator();
        while (slIt.hasNext()) {
            SlashArc sl = slIt.next();
            sl.life -= dt;
            if (sl.life <= 0f) slIt.remove();
        }

        Iterator<Particle> partIt = particles.iterator();
        while (partIt.hasNext()) {
            Particle pt = partIt.next();
            pt.x += pt.vx * dt;
            pt.y += pt.vy * dt;
            pt.vy += pt.gravity * dt;
            pt.life -= dt;
            if (pt.life <= 0f) partIt.remove();
        }

        Iterator<FloatingText> txtIt = texts.iterator();
        while (txtIt.hasNext()) {
            FloatingText ft = txtIt.next();
            ft.y += ft.vy * dt;
            ft.life -= dt;
            if (ft.life <= 0f) txtIt.remove();
        }
    }

    public void draw(Canvas canvas) {
        // Shockwave rings
        paint.setStyle(Paint.Style.STROKE);
        for (Shockwave sw : shockwaves) {
            float ratio = Math.max(0f, sw.life / sw.maxLife);
            paint.setStrokeWidth(sw.strokeWidth * ratio);
            paint.setColor(Color.argb((int) (220 * ratio), Color.red(sw.color), Color.green(sw.color), Color.blue(sw.color)));
            canvas.drawCircle(sw.x, sw.y, sw.radius, paint);
        }

        // Directional hit slash arcs
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (SlashArc sl : slashes) {
            float ratio = Math.max(0f, sl.life / sl.maxLife);
            paint.setStrokeWidth(14f * ratio);
            paint.setColor(Color.argb((int) (210 * ratio), Color.red(sl.color), Color.green(sl.color), Color.blue(sl.color)));
            arcRect.set(sl.x - sl.radius, sl.y - sl.radius, sl.x + sl.radius, sl.y + sl.radius);
            canvas.drawArc(arcRect, sl.startAngle, sl.sweepAngle, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);

        // Projectiles with trailing energy comet tail
        for (Projectile p : projectiles) {
            float dir = Math.signum(p.vx);
            paint.setColor(Color.argb(85, Color.red(p.color), Color.green(p.color), Color.blue(p.color)));
            canvas.drawOval(p.x - dir * p.radius * 2.6f - p.radius, p.y - p.radius * 0.8f,
                    p.x + p.radius, p.y + p.radius * 0.8f, paint);
            canvas.drawCircle(p.x, p.y, p.radius * 1.45f, paint);
            paint.setColor(p.color);
            canvas.drawCircle(p.x, p.y, p.radius, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(p.x, p.y, p.radius * 0.50f, paint);
        }

        // Particles
        for (Particle pt : particles) {
            int alpha = Math.max(0, Math.min(255, (int) ((pt.life / pt.maxLife) * 255f)));
            paint.setColor(Color.argb(alpha, Color.red(pt.color), Color.green(pt.color), Color.blue(pt.color)));
            canvas.drawCircle(pt.x, pt.y, pt.size * (pt.life / pt.maxLife), paint);
        }

        // Floating combat text
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        for (FloatingText ft : texts) {
            int alpha = Math.max(0, Math.min(255, (int) ((ft.life / ft.maxLife) * 255f)));
            paint.setTextSize(ft.textSize);
            paint.setColor(Color.argb(alpha, 0, 0, 0));
            canvas.drawText(ft.text, ft.x + 3f, ft.y + 3f, paint);
            paint.setColor(Color.argb(alpha, Color.red(ft.color), Color.green(ft.color), Color.blue(ft.color)));
            canvas.drawText(ft.text, ft.x, ft.y, paint);
        }
        paint.setFakeBoldText(false);
    }

    public void drawScreenOverlay(Canvas canvas, int w, int h, boolean koSlowMo, float time) {
        // Screen flash
        if (screenFlashTimer > 0f) {
            float ratio = screenFlashTimer / screenFlashMax;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb((int) (145 * ratio),
                    Color.red(screenFlashColor), Color.green(screenFlashColor), Color.blue(screenFlashColor)));
            canvas.drawRect(0, 0, w, h, paint);
        }

        // Dramatic radial anime/arcade speed lines during K.O. Slow-Motion
        if (koSlowMo) {
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float outerR = (float) Math.hypot(cx, cy) * 1.15f;
            float innerR = Math.min(w, h) * 0.36f;

            paint.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < 36; i++) {
                double angle = (i * (Math.PI * 2.0 / 36.0)) + Math.sin(time * 25.0 + i) * 0.04;
                float rIn = innerR + (i % 3) * 24f;
                paint.setStrokeWidth((i % 2 == 0) ? 5f : 2.5f);
                paint.setColor(Color.argb(145, 255, (i % 2 == 0) ? 214 : 80, 40));
                canvas.drawLine(
                        cx + (float) Math.cos(angle) * rIn,
                        cy + (float) Math.sin(angle) * rIn,
                        cx + (float) Math.cos(angle) * outerR,
                        cy + (float) Math.sin(angle) * outerR,
                        paint
                );
            }
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
