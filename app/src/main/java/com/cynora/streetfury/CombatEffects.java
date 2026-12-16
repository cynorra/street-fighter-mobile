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
        public float x, y, vx, vy, size, life, maxLife;
        public int color;

        public Particle(float x, float y, float vx, float vy, float size, float life, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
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
            this.vy = -85f;
            this.color = color;
            this.textSize = textSize;
            this.life = life;
            this.maxLife = life;
        }
    }

    public final List<Projectile> projectiles = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final List<FloatingText> texts = new ArrayList<>();
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public void clear() {
        projectiles.clear();
        particles.clear();
        texts.clear();
    }

    public void spawnProjectile(Projectile p) {
        projectiles.add(p);
    }

    public void spawnHitSparks(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            float speed = 120f + random.nextFloat() * 340f;
            float vx = (float) Math.cos(angle) * speed;
            float vy = (float) Math.sin(angle) * speed - 60f;
            float size = 4f + random.nextFloat() * 7f;
            float life = 0.22f + random.nextFloat() * 0.28f;
            particles.add(new Particle(x, y, vx, vy, size, life, (i % 3 == 0) ? Color.WHITE : color));
        }
    }

    public void spawnFloatingText(String text, float x, float y, int color, float textSize) {
        texts.add(new FloatingText(text, x, y, color, textSize, 0.85f));
    }

    public void update(float dt, float arenaWidth) {
        Iterator<Projectile> pit = projectiles.iterator();
        while (pit.hasNext()) {
            Projectile p = pit.next();
            p.x += p.vx * dt;
            p.life -= dt;
            if (p.type == FighterProfile.SpecialType.FLAME_TORNADO) {
                spawnHitSparks(p.x, p.y, p.color, 1);
            }
            if (!p.alive || p.life <= 0f || p.x < -120f || p.x > arenaWidth + 120f) {
                pit.remove();
            }
        }

        Iterator<Particle> partIt = particles.iterator();
        while (partIt.hasNext()) {
            Particle pt = partIt.next();
            pt.x += pt.vx * dt;
            pt.y += pt.vy * dt;
            pt.vy += 620f * dt;
            pt.life -= dt;
            if (pt.life <= 0f) {
                partIt.remove();
            }
        }

        Iterator<FloatingText> txtIt = texts.iterator();
        while (txtIt.hasNext()) {
            FloatingText ft = txtIt.next();
            ft.y += ft.vy * dt;
            ft.life -= dt;
            if (ft.life <= 0f) {
                txtIt.remove();
            }
        }
    }

    public void draw(Canvas canvas) {
        // Projectiles
        for (Projectile p : projectiles) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(110, Color.red(p.color), Color.green(p.color), Color.blue(p.color)));
            canvas.drawCircle(p.x, p.y, p.radius * 1.45f, paint);
            paint.setColor(p.color);
            canvas.drawCircle(p.x, p.y, p.radius, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(p.x, p.y, p.radius * 0.48f, paint);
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
}
