package com.cynora.streetfury;

import android.content.Context;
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

    private static class GhostPose {
        float x, y, life, maxLife;
        int facing;
        String anim;
        int frame;
    }

    public final FighterProfile profile;
    public final boolean isPlayer;
    private final SpriteAtlas atlas;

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

    public static final float BODY_WIDTH = 92f;
    public static final float BODY_HEIGHT = 215f;
    private static final float SPRITE_BASE_SIZE = 285f;
    private static final float GRAVITY = 2150f;
    private static final float JUMP_VELOCITY = -880f;

    private final GhostPose[] ghosts = new GhostPose[6];
    private int ghostIndex = 0;
    private float ghostSpawnTimer = 0f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tempRect = new RectF();

    public Fighter(
            Context context,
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
        this.atlas = SpriteAtlas.load(context, profile.spriteKey);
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
        stateDuration = 0.34f / profile.attackSpeed;
        hitDelivered = false;
        comboStep = (comboResetTimer > 0f) ? Math.min(3, comboStep + 1) : 1;
        comboResetTimer = 0.78f;
        vx = facing * (comboStep == 3 ? 210f : 130f);
        return true;
    }

    public boolean startKick() {
        if (isActionLocked() || state == State.BLOCK) return false;
        state = State.KICK;
        stateTimer = 0f;
        stateDuration = 0.42f / profile.attackSpeed;
        hitDelivered = false;
        comboStep = (comboResetTimer > 0f) ? Math.min(3, comboStep + 1) : 1;
        comboResetTimer = 0.82f;
        vx = facing * 175f;
        return true;
    }

    public boolean startSpecial() {
        if (isActionLocked() || energy < 100f) return false;
        energy = 0f;
        state = State.SPECIAL;
        stateTimer = 0f;
        stateDuration = 0.65f;
        hitDelivered = false;
        vx = (profile.specialType == FighterProfile.SpecialType.PHANTOM_DASH) ? facing * 820f : facing * 95f;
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
            stateDuration = 1.15f;
            vx = knockbackX * 1.25f;
            vy = -340f;
        } else if (blocked) {
            vx = knockbackX * 0.35f;
            addEnergy(6f);
        } else {
            state = State.HURT;
            stateTimer = 0f;
            stateDuration = 0.26f;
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
        if (shouldTrail && atlas != null) {
            ghostSpawnTimer -= dt;
            if (ghostSpawnTimer <= 0f) {
                ghostSpawnTimer = 0.045f;
                GhostPose g = ghosts[ghostIndex];
                ghostIndex = (ghostIndex + 1) % ghosts.length;
                g.x = x;
                g.y = y;
                g.facing = facing;
                g.anim = getAnimName(state);
                g.frame = getCurrentFrame(g.anim);
                g.maxLife = 0.22f;
                g.life = g.maxLife;
            }
        }

        if (displayHp > hp) {
            displayHp = Math.max(hp, displayHp - dt * maxHp * 0.65f);
        } else {
            displayHp = hp;
        }

        addEnergy(dt * 3.5f);

        boolean wasAirborne = y < groundY - 2f;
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

        if (state == State.PUNCH || state == State.KICK || state == State.HURT || state == State.KO) {
            vx *= (float) Math.pow(0.08, dt);
        } else if (state == State.SPECIAL && profile.specialType != FighterProfile.SpecialType.PHANTOM_DASH) {
            vx *= (float) Math.pow(0.10, dt);
        } else if (state == State.IDLE || state == State.BLOCK) {
            vx = 0f;
        }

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
            return stateTimer >= stateDuration * 0.25f && stateTimer <= stateDuration * 0.72f;
        }
        if (state == State.KICK) {
            return stateTimer >= stateDuration * 0.30f && stateTimer <= stateDuration * 0.78f;
        }
        if (state == State.SPECIAL) {
            return stateTimer >= stateDuration * 0.22f && stateTimer <= stateDuration * 0.82f;
        }
        return false;
    }

    public RectF getAttackHitbox() {
        float reach = (state == State.KICK) ? 132f : (state == State.SPECIAL ? 160f : 112f);
        float top = (state == State.KICK) ? y - BODY_HEIGHT * 0.65f : y - BODY_HEIGHT * 0.86f;
        float bottom = (state == State.KICK) ? y - BODY_HEIGHT * 0.12f : y - BODY_HEIGHT * 0.35f;
        if (facing > 0) {
            return new RectF(x + 12f, top, x + reach, bottom);
        } else {
            return new RectF(x - reach, top, x - 12f, bottom);
        }
    }

    private String getAnimName(State st) {
        switch (st) {
            case WALK:
                return "walk";
            case PUNCH:
                return "punch";
            case KICK:
                return "kick";
            case SPECIAL:
                return "ulti";
            case HURT:
                return "hurt";
            case KO:
                return "die";
            case JUMP:
                return "kick";
            case BLOCK:
            case IDLE:
            default:
                return "idle";
        }
    }

    private int getCurrentFrame(String anim) {
        if (atlas == null) return 0;
        int count = atlas.getFrameCount(anim);
        if (count <= 1) return 0;

        if (state == State.IDLE || state == State.BLOCK) {
            return ((int) (animTime * 9f)) % count;
        }
        if (state == State.WALK) {
            return ((int) (animTime * 12f)) % count;
        }
        if (state == State.JUMP) {
            return Math.min(count - 1, 2);
        }
        float progress = (stateDuration > 0f) ? Math.min(0.999f, stateTimer / stateDuration) : 0f;
        return Math.min(count - 1, (int) (progress * count));
    }

    public void draw(Canvas canvas, float scale) {
        float drawSize = SPRITE_BASE_SIZE * scale;

        // Ground shadow
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(125, 0, 0, 0));
        canvas.drawOval(x - 62f * scale, y - 12f * scale, x + 62f * scale, y + 14f * scale, paint);

        // Full special aura glow
        if (energy >= 100f && state != State.KO) {
            float pulse = 0.65f + 0.35f * (float) Math.sin(animTime * 10f);
            int r = Color.red(profile.accentColor);
            int g = Color.green(profile.accentColor);
            int b = Color.blue(profile.accentColor);
            paint.setColor(Color.argb((int) (75 * pulse), r, g, b));
            canvas.drawOval(x - 84f * scale, y - 220f * scale, x + 84f * scale, y + 12f * scale, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4f);
            paint.setColor(Color.argb((int) (185 * pulse), r, g, b));
            float ringY = y - ((animTime * 150f) % (190f * scale));
            canvas.drawOval(x - 58f * scale, ringY - 12f, x + 58f * scale, ringY + 12f, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        if (atlas != null) {
            // Motion afterimages
            for (GhostPose g : ghosts) {
                if (g.life <= 0f) continue;
                int alpha = (int) ((g.life / g.maxLife) * 120f);
                atlas.drawFrame(canvas, g.anim, g.frame, g.x, g.y, drawSize, g.facing, alpha, false);
            }

            // Main animated sprite
            String anim = getAnimName(state);
            int frame = getCurrentFrame(anim);
            atlas.drawFrame(canvas, anim, frame, x, y, drawSize, facing, 255, flashTimer > 0f);
        }

        // Energy shield arc when blocking
        if (state == State.BLOCK) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(7f * scale);
            paint.setColor(Color.argb(185, 0, 229, 255));
            float sx = x + facing * 42f * scale;
            canvas.drawArc(
                    sx - 28f * scale, y - 190f * scale,
                    sx + 28f * scale, y - 50f * scale,
                    facing > 0 ? -75f : 105f, 150f, false, paint
            );
            paint.setStyle(Paint.Style.FILL);
        }
    }

    public void drawPreview(Canvas canvas, float cx, float baseY, float scale, float previewTime) {
        if (atlas == null) return;
        int count = Math.max(1, atlas.getFrameCount("idle"));
        int frame = ((int) (previewTime * 9f)) % count;
        float drawSize = SPRITE_BASE_SIZE * scale;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(115, 0, 0, 0));
        canvas.drawOval(cx - 54f * scale, baseY - 10f * scale, cx + 54f * scale, baseY + 12f * scale, paint);
        atlas.drawFrame(canvas, "idle", frame, cx, baseY, drawSize, 1, 255, false);
    }
}
