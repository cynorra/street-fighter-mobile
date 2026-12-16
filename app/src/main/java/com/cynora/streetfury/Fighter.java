package com.cynora.streetfury;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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

    public static final float BODY_WIDTH = 72f;
    public static final float BODY_HEIGHT = 172f;
    private static final float GRAVITY = 2150f;
    private static final float JUMP_VELOCITY = -860f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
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

    public void jump(float groundY) {
        if (isActionLocked() || state == State.BLOCK || !isOnGround(groundY)) return;
        vy = JUMP_VELOCITY;
        state = State.JUMP;
    }

    public boolean startPunch() {
        if (isActionLocked() || state == State.BLOCK) return false;
        state = State.PUNCH;
        stateTimer = 0f;
        stateDuration = 0.28f / profile.attackSpeed;
        hitDelivered = false;
        comboStep = (comboResetTimer > 0f) ? Math.min(3, comboStep + 1) : 1;
        comboResetTimer = 0.72f;
        vx = facing * 120f;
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
        vx = facing * 155f;
        return true;
    }

    public boolean startSpecial() {
        if (isActionLocked() || energy < 100f) return false;
        energy = 0f;
        state = State.SPECIAL;
        stateTimer = 0f;
        stateDuration = 0.52f;
        hitDelivered = false;
        vx = (profile.specialType == FighterProfile.SpecialType.PHANTOM_DASH) ? facing * 760f : facing * 80f;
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
        flashTimer = 0.14f;

        if (hp <= 0) {
            state = State.KO;
            stateTimer = 0f;
            stateDuration = 2.0f;
            vx = knockbackX * 1.35f;
            vy = -340f;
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
        if (flashTimer > 0f) flashTimer = Math.max(0f, flashTimer - dt);
        if (comboResetTimer > 0f) comboResetTimer = Math.max(0f, comboResetTimer - dt);
        if (comboDisplayTimer > 0f) {
            comboDisplayTimer = Math.max(0f, comboDisplayTimer - dt);
            if (comboDisplayTimer <= 0f) currentComboCount = 0;
        }

        // Smooth trailing HP bar
        if (displayHp > hp) {
            displayHp = Math.max(hp, displayHp - dt * maxHp * 0.65f);
        } else {
            displayHp = hp;
        }

        // Passive slow energy regen
        addEnergy(dt * 3.5f);

        // Physics
        x += vx * dt;
        y += vy * dt;

        if (y < groundY) {
            vy += GRAVITY * dt;
        } else {
            y = groundY;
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

        // Clamp arena bounds
        if (x < minX) x = minX;
        if (x > maxX) x = maxX;

        // Auto face opponent when idle/walking/blocking
        if (!isActionLocked()) {
            facing = (opponentX >= x) ? 1 : -1;
        }

        // State timers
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
            return stateTimer >= stateDuration * 0.25f && stateTimer <= stateDuration * 0.72f;
        }
        if (state == State.KICK) {
            return stateTimer >= stateDuration * 0.30f && stateTimer <= stateDuration * 0.78f;
        }
        if (state == State.SPECIAL) {
            return stateTimer >= stateDuration * 0.22f && stateTimer <= stateDuration * 0.80f;
        }
        return false;
    }

    public RectF getAttackHitbox() {
        float reach = (state == State.KICK) ? 105f : (state == State.SPECIAL ? 135f : 86f);
        float top = (state == State.KICK) ? y - BODY_HEIGHT * 0.58f : y - BODY_HEIGHT * 0.84f;
        float bottom = (state == State.KICK) ? y - BODY_HEIGHT * 0.16f : y - BODY_HEIGHT * 0.42f;
        if (facing > 0) {
            return new RectF(x + 12f, top, x + reach, bottom);
        } else {
            return new RectF(x - reach, top, x - 12f, bottom);
        }
    }

    public void draw(Canvas canvas, float scale) {
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(facing * scale, scale);

        // Ground shadow
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(115, 0, 0, 0));
        canvas.drawOval(-46f, -10f, 46f, 12f, paint);

        // Full special aura glow
        if (energy >= 100f && state != State.KO) {
            float pulse = 0.65f + 0.35f * (float) Math.sin(animTime * 10f);
            paint.setColor(Color.argb((int) (95 * pulse),
                    Color.red(profile.accentColor),
                    Color.green(profile.accentColor),
                    Color.blue(profile.accentColor)));
            canvas.drawOval(-56f, -BODY_HEIGHT - 16f, 56f, 8f, paint);
        }

        if (state == State.KO) {
            canvas.rotate(-82f, 0f, -18f);
            canvas.translate(-25f, 12f);
        }

        float bob = (state == State.IDLE) ? (float) Math.sin(animTime * 6f) * 4f
                : (state == State.WALK ? (float) Math.abs(Math.sin(animTime * 12f)) * -6f : 0f);
        float stride = (state == State.WALK) ? (float) Math.sin(animTime * 12f) * 20f : 0f;

        boolean hitFlash = flashTimer > 0f;
        int primary = hitFlash ? Color.WHITE : profile.primaryColor;
        int secondary = hitFlash ? Color.LTGRAY : profile.secondaryColor;
        int skin = hitFlash ? Color.WHITE : profile.skinColor;

        // Back leg
        paint.setStrokeWidth(18f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(secondary);
        canvas.drawLine(-10f, -72f + bob, -18f - stride, -8f, paint);

        // Front leg (kick pose extends forward)
        paint.setColor(primary);
        if (state == State.KICK) {
            canvas.drawLine(8f, -72f + bob, 78f, -86f + bob, paint);
            // Energy trail on kick
            paint.setColor(Color.argb(160, Color.red(profile.accentColor), Color.green(profile.accentColor), Color.blue(profile.accentColor)));
            paint.setStrokeWidth(10f);
            canvas.drawLine(35f, -78f + bob, 92f, -88f + bob, paint);
            paint.setStrokeWidth(18f);
        } else {
            canvas.drawLine(10f, -72f + bob, 18f + stride, -8f, paint);
        }

        // Torso / martial arts gi or armor
        paint.setColor(primary);
        canvas.drawRoundRect(-24f, -132f + bob, 24f, -68f + bob, 12f, 12f, paint);

        // Belt / sash
        paint.setColor(profile.accentColor);
        canvas.drawRect(-25f, -82f + bob, 25f, -72f + bob, paint);

        // Head
        paint.setColor(skin);
        canvas.drawCircle(2f, -154f + bob, 20f, paint);

        // Hair / helmet crest
        paint.setColor(profile.hairColor);
        canvas.drawArc(-18f, -176f + bob, 22f, -148f + bob, 180f, 180f, true, paint);

        // Headband with flowing tail
        paint.setColor(profile.accentColor);
        canvas.drawRect(-18f, -162f + bob, 21f, -155f + bob, paint);
        float wave = (float) Math.sin(animTime * 11f) * 6f;
        paint.setStrokeWidth(6f);
        canvas.drawLine(-18f, -158f + bob, -40f, -152f + bob + wave, paint);

        // Eyes (fierce expression)
        paint.setColor(Color.BLACK);
        canvas.drawRect(8f, -154f + bob, 17f, -150f + bob, paint);

        // Arms & combat poses
        paint.setStrokeWidth(15f);
        if (state == State.BLOCK) {
            paint.setColor(skin);
            canvas.drawLine(10f, -120f + bob, 30f, -136f + bob, paint);
            paint.setColor(Color.argb(130, 0, 229, 255));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(6f);
            canvas.drawArc(12f, -155f + bob, 52f, -75f + bob, -75f, 150f, false, paint);
            paint.setStyle(Paint.Style.FILL);
        } else if (state == State.PUNCH) {
            paint.setColor(skin);
            float ext = (comboStep == 3) ? 84f : 72f;
            float punchY = (comboStep == 3) ? -142f + bob : -118f + bob;
            canvas.drawLine(12f, -120f + bob, ext, punchY, paint);
            paint.setColor(profile.accentColor);
            canvas.drawCircle(ext + 4f, punchY, (comboStep == 3) ? 15f : 11f, paint);
        } else if (state == State.SPECIAL) {
            paint.setColor(skin);
            canvas.drawLine(12f, -120f + bob, 66f, -118f + bob, paint);
            paint.setColor(profile.accentColor);
            canvas.drawCircle(74f, -118f + bob, 22f, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(74f, -118f + bob, 11f, paint);
        } else {
            // Fighting guard stance
            paint.setColor(skin);
            canvas.drawLine(-12f, -118f + bob, 18f, -104f + bob, paint);
            canvas.drawLine(14f, -118f + bob, 34f, -126f + bob, paint);
            paint.setColor(profile.accentColor);
            canvas.drawCircle(36f, -126f + bob, 8f, paint);
        }

        canvas.restore();
    }
}
