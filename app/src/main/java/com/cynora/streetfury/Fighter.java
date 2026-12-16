package com.cynora.streetfury;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

public class Fighter {
    public enum State {
        IDLE,
        WALK,
        JUMP,
        PUNCH,
        KICK,
        SPECIAL,
        BLOCK,
        HURT,
        KO
    }

    private static class GhostPose {
        float x, y, life, maxLife;
        int facing;
        State state;
        float progress;
    }

    public final FighterProfile profile;
    public final boolean isPlayer;

    public float x;
    public float y;
    public float vx;
    public float vy;
    public int facing; // 1 = right, -1 = left

    public int maxHp;
    public int hp;
    public float displayHp;
    public float energy; // 0..100
    public float attackMultiplier;
    public float energyChargeMultiplier;

    public State state = State.IDLE;
    public float stateTimer = 0f;
    public float stateDuration = 0f;
    public boolean hitDelivered = false;
    public int comboStep = 0;
    public float comboResetTimer = 0f;
    public int currentComboCount = 0;
    public float comboDisplayTimer = 0f;
    public float animTime = 0f;
    public float flashTimer = 0f;
    public boolean justLanded = false;

    public static final float BODY_WIDTH = 74f;
    public static final float BODY_HEIGHT = 178f;
    private static final float GRAVITY = 2150f;
    private static final float JUMP_VELOCITY = -880f;

    private final GhostPose[] ghosts = new GhostPose[6];
    private int ghostIndex = 0;
    private float ghostSpawnTimer = 0f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF tempRect = new RectF();

    public Fighter(
            FighterProfile profile,
            boolean isPlayer,
            float startX,
            float groundY,
            int facing,
            float attackMultiplier,
            int bonusHp,
            float energyChargeMultiplier
    ) {
        this.profile = profile;
        this.isPlayer = isPlayer;
        this.x = startX;
        this.y = groundY;
        this.facing = facing;
        this.attackMultiplier = attackMultiplier;
        this.energyChargeMultiplier = energyChargeMultiplier;
        this.maxHp = profile.baseHp + bonusHp;
        this.hp = this.maxHp;
        this.displayHp = this.maxHp;
        this.energy = 25f;
        for (int i = 0; i < ghosts.length; i++) {
            ghosts[i] = new GhostPose();
        }
    }

    public void resetForRound(float startX, float groundY, int startFacing) {
        x = startX;
        y = groundY;
        vx = 0f;
        vy = 0f;
        facing = startFacing;
        hp = maxHp;
        displayHp = maxHp;
        state = State.IDLE;
        stateTimer = 0f;
        stateDuration = 0f;
        hitDelivered = false;
        comboStep = 0;
        comboResetTimer = 0f;
        currentComboCount = 0;
        comboDisplayTimer = 0f;
        flashTimer = 0f;
        justLanded = false;
        for (GhostPose g : ghosts) g.life = 0f;
        energy = Math.min(100f, Math.max(25f, energy * 0.6f));
    }

    public boolean isActionLocked() {
        return state == State.PUNCH
                || state == State.KICK
                || state == State.SPECIAL
                || state == State.HURT
                || state == State.KO;
    }

    public boolean isOnGround(float groundY) {
        return y >= groundY - 1f;
    }

    public void move(float dir, float groundY) {
        if (isActionLocked() || state == State.BLOCK) return;
        vx = dir * profile.moveSpeed;
        if (isOnGround(groundY)) {
            state = Math.abs(dir) > 0.05f ? State.WALK : State.IDLE;
        }
    }

    public void setBlocking(boolean blocking, float groundY) {
        if (isActionLocked() || !isOnGround(groundY)) return;
        if (blocking) {
            state = State.BLOCK;
            vx = 0f;
        } else if (state == State.BLOCK) {
            state = State.IDLE;
        }
    }

    public boolean jump(float groundY) {
        if (isActionLocked() || state == State.BLOCK || !isOnGround(groundY)) return false;
        vy = JUMP_VELOCITY;
        state = State.JUMP;
        return true;
    }

    public boolean startPunch() {
        if (isActionLocked() || state == State.BLOCK) return false;
        state = State.PUNCH;
        stateTimer = 0f;
        stateDuration = 0.28f / profile.attackSpeed;
        hitDelivered = false;
        comboStep = (comboResetTimer > 0f) ? Math.min(3, comboStep + 1) : 1;
        comboResetTimer = 0.72f;
        vx = facing * (comboStep == 3 ? 190f : 120f);
        return true;
    }

    public boolean startKick() {
        if (isActionLocked() || state == State.BLOCK) return false;
        state = State.KICK;
        stateTimer = 0f;
        stateDuration = 0.36f / profile.attackSpeed;
        hitDelivered = false;
        comboStep = (comboResetTimer > 0f) ? Math.min(3, comboStep + 1) : 1;
        comboResetTimer = 0.78f;
        vx = facing * 165f;
        return true;
    }

    public boolean startSpecial() {
        if (isActionLocked() || energy < 100f) return false;
        energy = 0f;
        state = State.SPECIAL;
        stateTimer = 0f;
        stateDuration = 0.54f;
        hitDelivered = false;
        vx = (profile.specialType == FighterProfile.SpecialType.PHANTOM_DASH) ? facing * 820f : facing * 90f;
        return true;
    }

    public void addEnergy(float baseAmount) {
        if (state == State.KO) return;
        energy = Math.min(100f, energy + baseAmount * energyChargeMultiplier);
    }

    public int takeDamage(int rawDamage, float knockbackX, boolean canBeBlocked) {
        if (state == State.KO) return 0;
        boolean blocked = canBeBlocked && state == State.BLOCK;
        int finalDamage = blocked ? Math.max(1, Math.round(rawDamage * 0.22f)) : rawDamage;
        hp = Math.max(0, hp - finalDamage);
        flashTimer = 0.15f;

        if (hp <= 0) {
            state = State.KO;
            stateTimer = 0f;
            stateDuration = 2.5f;
            vx = knockbackX * 1.45f;
            vy = -420f;
        } else if (blocked) {
            vx = knockbackX * 0.35f;
            addEnergy(6f);
        } else {
            state = State.HURT;
            stateTimer = 0f;
            stateDuration = 0.24f;
            vx = knockbackX;
            addEnergy(10f);
        }
        return blocked ? -finalDamage : finalDamage;
    }

    public void update(float dt, float groundY, float minX, float maxX, float opponentX) {
        animTime += dt;
        justLanded = false;
        if (flashTimer > 0f) flashTimer = Math.max(0f, flashTimer - dt);
        if (comboResetTimer > 0f) comboResetTimer = Math.max(0f, comboResetTimer - dt);
        if (comboDisplayTimer > 0f) {
            comboDisplayTimer = Math.max(0f, comboDisplayTimer - dt);
            if (comboDisplayTimer <= 0f) currentComboCount = 0;
        }

        // Update motion afterimages
        for (GhostPose g : ghosts) {
            if (g.life > 0f) g.life = Math.max(0f, g.life - dt);
        }
        boolean shouldTrail = (state == State.SPECIAL)
                || (state == State.PUNCH && comboStep == 3)
                || (state == State.KICK && comboStep == 3)
                || Math.abs(vx) > 540f;
        if (shouldTrail) {
            ghostSpawnTimer -= dt;
            if (ghostSpawnTimer <= 0f) {
                ghostSpawnTimer = 0.042f;
                GhostPose g = ghosts[ghostIndex];
                ghostIndex = (ghostIndex + 1) % ghosts.length;
                g.x = x;
                g.y = y;
                g.facing = facing;
                g.state = state;
                g.progress = (stateDuration > 0f) ? Math.min(1f, stateTimer / stateDuration) : 0f;
                g.maxLife = 0.22f;
                g.life = g.maxLife;
            }
        }

        // Smooth trailing HP bar
        if (displayHp > hp) {
            displayHp = Math.max(hp, displayHp - dt * maxHp * 0.65f);
        } else {
            displayHp = hp;
        }

        // Passive energy regen
        addEnergy(dt * 3.5f);

        boolean wasAirborne = y < groundY - 2f;

        // Physics
        x += vx * dt;
        y += vy * dt;

        if (y < groundY) {
            vy += GRAVITY * dt;
        } else {
            y = groundY;
            if (wasAirborne && vy > 200f) {
                justLanded = true;
            }
            vy = 0f;
            if (state == State.JUMP) {
                state = State.IDLE;
            }
        }

        // Friction
        if (state == State.PUNCH || state == State.KICK || state == State.HURT || state == State.KO) {
            vx *= (float) Math.pow(0.08, dt);
        } else if (state == State.SPECIAL && profile.specialType != FighterProfile.SpecialType.PHANTOM_DASH) {
            vx *= (float) Math.pow(0.10, dt);
        } else if (state == State.IDLE || state == State.BLOCK) {
            vx = 0f;
        }

        // Arena bounds
        if (x < minX) x = minX;
        if (x > maxX) x = maxX;

        if (!isActionLocked()) {
            facing = (opponentX >= x) ? 1 : -1;
        }

        if (state == State.PUNCH || state == State.KICK || state == State.SPECIAL || state == State.HURT) {
            stateTimer += dt;
            if (stateTimer >= stateDuration) {
                state = isOnGround(groundY) ? State.IDLE : State.JUMP;
                stateTimer = 0f;
            }
        } else if (state == State.KO) {
            stateTimer += dt;
        }
    }

    public RectF getHurtbox() {
        tempRect.set(x - BODY_WIDTH * 0.5f, y - BODY_HEIGHT, x + BODY_WIDTH * 0.5f, y);
        return tempRect;
    }

    public boolean isAttackActive() {
        if (hitDelivered) return false;
        if (state == State.PUNCH) {
            return stateTimer >= stateDuration * 0.24f && stateTimer <= stateDuration * 0.74f;
        }
        if (state == State.KICK) {
            return stateTimer >= stateDuration * 0.28f && stateTimer <= stateDuration * 0.78f;
        }
        if (state == State.SPECIAL) {
            return stateTimer >= stateDuration * 0.20f && stateTimer <= stateDuration * 0.82f;
        }
        return false;
    }

    public RectF getAttackHitbox() {
        float reach = (state == State.KICK) ? 110f : (state == State.SPECIAL ? 140f : 90f);
        float top = (state == State.KICK) ? y - BODY_HEIGHT * 0.60f : y - BODY_HEIGHT * 0.86f;
        float bottom = (state == State.KICK) ? y - BODY_HEIGHT * 0.14f : y - BODY_HEIGHT * 0.40f;
        if (facing > 0) {
            return new RectF(x + 12f, top, x + reach, bottom);
        } else {
            return new RectF(x - reach, top, x - 12f, bottom);
        }
    }

    public void draw(Canvas canvas, float scale) {
        // Draw motion afterimages first
        for (GhostPose g : ghosts) {
            if (g.life <= 0f) continue;
            float alphaRatio = g.life / g.maxLife;
            canvas.save();
            canvas.translate(g.x, g.y);
            canvas.scale(g.facing * scale, scale);
            drawSilhouetteGhost(canvas, g.state, g.progress, (int) (alphaRatio * 125f));
            canvas.restore();
        }

        float progress = (stateDuration > 0f) ? Math.min(1f, stateTimer / stateDuration) : 0f;
        drawCharacterAt(canvas, x, y, facing, scale, state, progress);
    }

    public void drawPreview(Canvas canvas, float cx, float baseY, float scale, float previewTime) {
        this.animTime = previewTime;
        drawCharacterAt(canvas, cx, baseY, 1, scale, State.IDLE, 0f);
    }

    private void drawSilhouetteGhost(Canvas canvas, State gState, float progress, int alpha) {
        int r = Color.red(profile.accentColor);
        int gr = Color.green(profile.accentColor);
        int b = Color.blue(profile.accentColor);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(alpha, r, gr, b));
        canvas.drawRoundRect(-24f, -138f, 24f, -66f, 12f, 12f, paint);
        canvas.drawCircle(2f, -158f, 20f, paint);
        paint.setStrokeWidth(16f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        if (gState == State.KICK) {
            canvas.drawLine(8f, -72f, 84f, -92f, paint);
        } else {
            canvas.drawLine(12f, -120f, 76f, -122f, paint);
        }
    }

    private void drawCharacterAt(Canvas canvas, float px, float py, int dir, float scale, State drawState, float progress) {
        float buildWidth = (profile.id == 1 || profile.id == 3) ? 1.14f : (profile.id == 2 ? 0.90f : 1.0f);
        float buildHeight = (profile.id == 3) ? 1.06f : (profile.id == 1 ? 1.03f : 1.0f);

        canvas.save();
        canvas.translate(px, py);
        canvas.scale(dir * scale * buildWidth, scale * buildHeight);

        // Ground shadow (shrinks when airborne)
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(125, 0, 0, 0));
        canvas.drawOval(-48f, -10f, 48f, 12f, paint);

        // Full special aura glow + rising energy rings
        if (energy >= 100f && drawState != State.KO) {
            float pulse = 0.65f + 0.35f * (float) Math.sin(animTime * 11f);
            int r = Color.red(profile.accentColor);
            int g = Color.green(profile.accentColor);
            int b = Color.blue(profile.accentColor);
            paint.setColor(Color.argb((int) (85 * pulse), r, g, b));
            canvas.drawOval(-60f, -BODY_HEIGHT - 20f, 60f, 10f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3.5f);
            paint.setColor(Color.argb((int) (180 * pulse), r, g, b));
            float ringY = -((animTime * 140f) % 165f);
            canvas.drawOval(-44f, ringY - 10f, 44f, ringY + 10f, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        if (drawState == State.KO) {
            float fallAngle = Math.min(86f, progress * 190f);
            canvas.rotate(-fallAngle, 0f, -18f);
            canvas.translate(-22f * (fallAngle / 86f), 10f * (fallAngle / 86f));
        } else if (drawState == State.HURT) {
            canvas.rotate(-14f, 0f, -70f);
        }

        float bob = (drawState == State.IDLE) ? (float) Math.sin(animTime * 6.5f) * 4.5f
                : (drawState == State.WALK ? (float) Math.abs(Math.sin(animTime * 13f)) * -7f : 0f);
        float stride = (drawState == State.WALK) ? (float) Math.sin(animTime * 13f) * 24f : 0f;
        float swing = (float) Math.sin(progress * Math.PI);

        boolean hitFlash = flashTimer > 0f;
        int primary = hitFlash ? Color.WHITE : profile.primaryColor;
        int secondary = hitFlash ? Color.LTGRAY : profile.secondaryColor;
        int skin = hitFlash ? Color.WHITE : profile.skinColor;
        int accent = hitFlash ? Color.WHITE : profile.accentColor;

        paint.setStrokeCap(Paint.Cap.ROUND);

        // --- BACK LEG (Thigh + Shin + Boot) ---
        float backKneeX = -14f - stride * 0.45f;
        float backKneeY = -42f + bob * 0.5f;
        float backFootX = -22f - stride;
        float backFootY = (drawState == State.JUMP) ? -22f : -6f;
        drawArticulatedLimb(canvas, -10f, -72f + bob, backKneeX, backKneeY, backFootX, backFootY, 17f, 14f, secondary, Color.rgb(22, 24, 30));

        // --- FRONT LEG ---
        if (drawState == State.KICK) {
            float kExt = 24f + swing * 66f;
            float kY = -74f - swing * 22f + bob;
            drawArticulatedLimb(canvas, 10f, -72f + bob, 10f + kExt * 0.5f, kY + 6f, 10f + kExt, kY, 17f, 15f, primary, accent);
            if (swing > 0.45f) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(7f);
                paint.setColor(Color.argb((int) (185 * swing), Color.red(accent), Color.green(accent), Color.blue(accent)));
                canvas.drawArc(-10f, -130f, 108f, -35f, -38f, 74f, false, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        } else {
            float frontKneeX = 15f + stride * 0.45f;
            float frontKneeY = -42f + bob * 0.5f;
            float frontFootX = 22f + stride;
            float frontFootY = (drawState == State.JUMP) ? -16f : -6f;
            drawArticulatedLimb(canvas, 10f, -72f + bob, frontKneeX, frontKneeY, frontFootX, frontFootY, 17f, 14f, primary, Color.rgb(30, 34, 42));
        }

        // --- BACK ARM ---
        drawArticulatedLimb(canvas, -12f, -124f + bob, -22f, -102f + bob, 8f, -96f + bob, 13f, 12f, skin, accent);

        // --- TORSO & FIGHTER GEAR ---
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(primary);
        canvas.drawRoundRect(-25f, -136f + bob, 25f, -68f + bob, 13f, 13f, paint);

        // Chest shading / V-collar / Armor details per fighter
        if (profile.id == 0) { // KAZE: martial arts V-neck gi
            paint.setColor(skin);
            path.reset();
            path.moveTo(-10f, -136f + bob);
            path.lineTo(10f, -136f + bob);
            path.lineTo(2f, -110f + bob);
            path.close();
            canvas.drawPath(path, paint);
        } else if (profile.id == 1) { // DEMIR: tactical armor plates + shoulder pad
            paint.setColor(secondary);
            canvas.drawRoundRect(-22f, -132f + bob, 22f, -92f + bob, 8f, 8f, paint);
            paint.setColor(accent);
            canvas.drawCircle(-22f, -126f + bob, 11f, paint);
            canvas.drawCircle(22f, -126f + bob, 11f, paint);
        } else if (profile.id == 2) { // AYLIN: cyber scarf flowing behind
            paint.setColor(accent);
            paint.setStrokeWidth(9f);
            float scarfWave = (float) Math.sin(animTime * 10f) * 9f;
            canvas.drawLine(-14f, -132f + bob, -50f, -118f + bob + scarfWave, paint);
            canvas.drawLine(-50f, -118f + bob + scarfWave, -68f, -106f + bob - scarfWave * 0.6f, paint);
        } else if (profile.id == 3) { // VOLKAN: molten energy core on chest
            paint.setColor(secondary);
            canvas.drawRoundRect(-23f, -134f + bob, 23f, -78f + bob, 10f, 10f, paint);
            paint.setColor(accent);
            canvas.drawCircle(2f, -110f + bob, 9f, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(2f, -110f + bob, 4f, paint);
        }

        // Martial arts belt with hanging knot
        paint.setColor(accent);
        canvas.drawRect(-26f, -82f + bob, 26f, -72f + bob, paint);
        paint.setStrokeWidth(6f);
        canvas.drawLine(8f, -74f + bob, 14f, -54f + bob, paint);

        // --- HEAD, HAIR & HEADBAND ---
        paint.setColor(skin);
        canvas.drawCircle(2f, -158f + bob, 20f, paint);

        // Distinct hair per fighter
        paint.setColor(profile.hairColor);
        canvas.drawArc(-19f, -180f + bob, 23f, -152f + bob, 180f, 180f, true, paint);
        if (profile.id == 0 || profile.id == 3) { // Spiky hair / flame spikes
            path.reset();
            path.moveTo(-16f, -168f + bob);
            path.lineTo(-24f, -184f + bob);
            path.lineTo(-4f, -176f + bob);
            path.lineTo(4f, -192f + bob);
            path.lineTo(14f, -175f + bob);
            path.lineTo(26f, -184f + bob);
            path.lineTo(18f, -165f + bob);
            path.close();
            canvas.drawPath(path, paint);
        } else if (profile.id == 2) { // High ponytail
            float pony = (float) Math.sin(animTime * 9f) * 6f;
            paint.setStrokeWidth(11f);
            canvas.drawLine(-16f, -166f + bob, -42f, -152f + bob + pony, paint);
        }

        // Headband with twin flowing tails
        paint.setColor(accent);
        canvas.drawRect(-19f, -166f + bob, 22f, -159f + bob, paint);
        float hbWave = (float) Math.sin(animTime * 12f) * 7f;
        paint.setStrokeWidth(5f);
        canvas.drawLine(-19f, -162f + bob, -44f, -156f + bob + hbWave, paint);
        canvas.drawLine(-19f, -160f + bob, -38f, -146f + bob - hbWave * 0.7f, paint);

        // Fierce glowing/sharp eye
        paint.setColor(profile.id == 3 ? Color.rgb(255, 214, 0) : Color.rgb(18, 22, 30));
        canvas.drawRect(8f, -158f + bob, 18f, -153f + bob, paint);

        // --- FRONT ARM & WEAPON/GLOVE POSE ---
        if (drawState == State.BLOCK) {
            drawArticulatedLimb(canvas, 12f, -124f + bob, 26f, -108f + bob, 32f, -142f + bob, 14f, 13f, skin, accent);
            // Energy guard shield arc
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(7f);
            paint.setColor(Color.argb(175, 0, 229, 255));
            canvas.drawArc(14f, -162f + bob, 58f, -72f + bob, -78f, 156f, false, paint);
            paint.setStyle(Paint.Style.FILL);
        } else if (drawState == State.PUNCH) {
            float ext = 24f + swing * ((comboStep == 3) ? 68f : 56f);
            float pyTarget = (comboStep == 3) ? (-124f - swing * 28f + bob) : (-120f + bob);
            drawArticulatedLimb(canvas, 12f, -124f + bob, 12f + ext * 0.5f, pyTarget + 4f, 12f + ext, pyTarget, 14f, 13f, skin, accent);
            if (swing > 0.4f) {
                paint.setColor(Color.argb((int) (190 * swing), Color.red(accent), Color.green(accent), Color.blue(accent)));
                canvas.drawCircle(16f + ext, pyTarget, (comboStep == 3) ? 18f : 12f, paint);
                paint.setColor(Color.WHITE);
                canvas.drawCircle(16f + ext, pyTarget, (comboStep == 3) ? 8f : 5f, paint);
            }
        } else if (drawState == State.SPECIAL) {
            drawArticulatedLimb(canvas, 12f, -124f + bob, 42f, -122f + bob, 68f, -120f + bob, 14f, 13f, skin, accent);
            float orbR = 16f + swing * 14f;
            paint.setColor(Color.argb(130, Color.red(accent), Color.green(accent), Color.blue(accent)));
            canvas.drawCircle(78f, -120f + bob, orbR * 1.45f, paint);
            paint.setColor(accent);
            canvas.drawCircle(78f, -120f + bob, orbR, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(78f, -120f + bob, orbR * 0.45f, paint);
        } else {
            // Dynamic fighting guard
            float guardBob = (float) Math.sin(animTime * 6.5f + 0.8f) * 3f;
            drawArticulatedLimb(canvas, 12f, -124f + bob, 24f, -104f + bob + guardBob, 38f, -128f + bob + guardBob, 14f, 13f, skin, accent);
            // Aylin's twin neon energy blade tip
            if (profile.id == 2) {
                paint.setColor(accent);
                paint.setStrokeWidth(5f);
                canvas.drawLine(38f, -128f + bob + guardBob, 56f, -144f + bob + guardBob, paint);
            }
        }

        canvas.restore();
    }

    private void drawArticulatedLimb(
            Canvas canvas,
            float x0, float y0,
            float x1, float y1,
            float x2, float y2,
            float upperW, float lowerW,
            int limbColor, int endColor
    ) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(limbColor);
        paint.setStrokeWidth(upperW);
        canvas.drawLine(x0, y0, x1, y1, paint);
        paint.setStrokeWidth(lowerW);
        canvas.drawLine(x1, y1, x2, y2, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(endColor);
        canvas.drawCircle(x2, y2, lowerW * 0.68f, paint);
    }
}
