package com.cynora.sokakdovusu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

public class BrawlerEntity {
    public enum State {
        IDLE,
        WALK,
        PUNCH,
        KICK,
        ULTI,
        HURT,
        DIE
    }

    public final FighterProfile profile;
    public final SpriteAtlas atlas;
    public final boolean isPlayer;
    public final boolean isBoss;

    public float x;
    public float y; // 2.5D street depth position
    public float vx;
    public float vy;
    public int facing; // 1 = right, -1 = left

    public int maxHp;
    public int hp;
    public float rage; // 0..100 (for player)
    public float attackMultiplier;
    public float rageMultiplier;

    public State state = State.IDLE;
    public float stateTimer = 0f;
    public float stateDuration = 0f;
    public boolean hitDelivered = false;
    public float animTime = 0f;
    public float flashTimer = 0f;
    public float aiCooldown = 0.5f;
    public boolean deadAndDone = false;
    public boolean showHpBar = true;
    public float dashTimer = 0f;
    public float dashCooldown = 0f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BrawlerEntity(
            Context context,
            FighterProfile profile,
            boolean isPlayer,
            boolean isBoss,
            float startX,
            float startY,
            int facing,
            float attackMultiplier,
            int bonusHp,
            float rageMultiplier
    ) {
        this.profile = profile;
        this.atlas = SpriteAtlas.load(context, profile.spriteKey);
        this.isPlayer = isPlayer;
        this.isBoss = isBoss;
        this.x = startX;
        this.y = startY;
        this.facing = facing;
        this.attackMultiplier = attackMultiplier;
        this.rageMultiplier = rageMultiplier;
        this.maxHp = (isBoss ? Math.round(profile.baseHp * 1.45f) : profile.baseHp) + bonusHp;
        this.hp = this.maxHp;
        this.rage = isPlayer ? 20f : 0f;
    }

    public boolean isLocked() {
        return state == State.PUNCH || state == State.KICK || state == State.ULTI
                || state == State.HURT || state == State.DIE;
    }

    public boolean isAlive() {
        return state != State.DIE && hp > 0;
    }

    public void setMove(float dirX, float dirY) {
        if (isLocked()) return;
        float speed = profile.moveSpeed;
        vx = dirX * speed;
        vy = dirY * speed * 0.62f;
        if (Math.abs(dirX) > 0.08f) {
            facing = dirX > 0 ? 1 : -1;
        }
        state = (Math.hypot(dirX, dirY) > 0.10f) ? State.WALK : State.IDLE;
    }

    public boolean startPunch() {
        if (isLocked()) return false;
        state = State.PUNCH;
        stateTimer = 0f;
        stateDuration = 0.34f / profile.attackSpeed;
        hitDelivered = false;
        vx = facing * 75f;
        vy = 0f;
        return true;
    }

    public boolean startKick() {
        if (isLocked()) return false;
        state = State.KICK;
        stateTimer = 0f;
        stateDuration = 0.42f / profile.attackSpeed;
        hitDelivered = false;
        vx = facing * 110f;
        vy = 0f;
        return true;
    }

    public boolean startUlti() {
        if (isLocked() || (isPlayer && rage < 100f)) return false;
        if (isPlayer) rage = 0f;
        state = State.ULTI;
        stateTimer = 0f;
        stateDuration = 0.68f;
        hitDelivered = false;
        vx = facing * 130f;
        vy = 0f;
        return true;
    }

    public boolean startDash() {
        if (!isAlive() || dashCooldown > 0f || state == State.DIE) return false;
        dashTimer = 0.22f;
        dashCooldown = 1.05f;
        state = State.WALK;
        vx = facing * 820f;
        vy = 0f;
        return true;
    }

    public boolean isInvincible() {
        return dashTimer > 0f;
    }

    public void addRage(float amount) {
        if (!isAlive()) return;
        rage = Math.min(100f, rage + amount * rageMultiplier);
    }

    public void takeDamage(int dmg, float knockbackX) {
        if (!isAlive() || isInvincible()) return;
        hp = Math.max(0, hp - dmg);
        flashTimer = 0.14f;
        if (hp <= 0) {
            state = State.DIE;
            stateTimer = 0f;
            stateDuration = 0.95f;
            vx = knockbackX * 1.15f;
            vy = 0f;
        } else {
            state = State.HURT;
            stateTimer = 0f;
            stateDuration = 0.24f;
            vx = knockbackX;
            vy = 0f;
            addRage(8f);
        }
    }

    public boolean isAttackActive() {
        if (hitDelivered) return false;
        if (state == State.PUNCH) return stateTimer >= stateDuration * 0.28f && stateTimer <= stateDuration * 0.72f;
        if (state == State.KICK) return stateTimer >= stateDuration * 0.30f && stateTimer <= stateDuration * 0.78f;
        if (state == State.ULTI) return stateTimer >= stateDuration * 0.22f && stateTimer <= stateDuration * 0.80f;
        return false;
    }

    public void update(float dt, float minX, float maxX, float minY, float maxY) {
        animTime += dt;
        if (flashTimer > 0f) flashTimer = Math.max(0f, flashTimer - dt);
        if (aiCooldown > 0f) aiCooldown = Math.max(0f, aiCooldown - dt);
        if (dashCooldown > 0f) dashCooldown = Math.max(0f, dashCooldown - dt);
        if (dashTimer > 0f) {
            dashTimer = Math.max(0f, dashTimer - dt);
        }

        x += vx * dt;
        y += vy * dt;

        if (state == State.PUNCH || state == State.KICK || state == State.ULTI || state == State.HURT || state == State.DIE) {
            vx *= (float) Math.pow(0.06, dt);
            vy = 0f;
        } else if (state == State.IDLE) {
            vx = 0f;
            vy = 0f;
        }

        if (x < minX) x = minX;
        if (x > maxX) x = maxX;
        if (y < minY) y = minY;
        if (y > maxY) y = maxY;

        if (state == State.PUNCH || state == State.KICK || state == State.ULTI || state == State.HURT) {
            stateTimer += dt;
            if (stateTimer >= stateDuration) {
                state = State.IDLE;
                stateTimer = 0f;
            }
        } else if (state == State.DIE) {
            stateTimer += dt;
            if (stateTimer >= stateDuration) {
                deadAndDone = true;
            }
        }
    }

    private String getAnimName() {
        switch (state) {
            case WALK: return "walk";
            case PUNCH: return "punch";
            case KICK: return "kick";
            case ULTI: return "ulti";
            case HURT: return "hurt";
            case DIE: return "die";
            default: return "idle";
        }
    }

    private int getFrameIndex(String anim) {
        if (atlas == null) return 0;
        int count = atlas.getFrameCount(anim);
        if (count <= 1) return 0;
        if (state == State.IDLE) return ((int) (animTime * 9f)) % count;
        if (state == State.WALK) return ((int) (animTime * 12f)) % count;
        float progress = (stateDuration > 0f) ? Math.min(0.999f, stateTimer / stateDuration) : 0f;
        return Math.min(count - 1, (int) (progress * count));
    }

    public void draw(Canvas canvas, float scale) {
        float bossScale = isBoss ? 1.18f : 1.0f;
        float drawSize = 235f * scale * bossScale;

        // Ground shadow
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(115, 0, 0, 0));
        canvas.drawOval(x - 46f * scale * bossScale, y - 10f * scale, x + 46f * scale * bossScale, y + 12f * scale, paint);

        if (atlas != null) {
            String anim = getAnimName();
            int frame = getFrameIndex(anim);
            int alpha = (state == State.DIE)
                    ? Math.max(0, (int) ((1f - Math.max(0f, (stateTimer - 0.5f) / 0.45f)) * 255f))
                    : (dashTimer > 0f ? 155 : 255);
            atlas.drawFrame(canvas, anim, frame, x, y, drawSize, facing, alpha, flashTimer > 0f);
        }

        // Enemy overhead HP bar
        if (!isPlayer && showHpBar && isAlive()) {
            float barW = (isBoss ? 120f : 78f) * scale;
            float barH = (isBoss ? 12f : 8f) * scale;
            float bx = x - barW * 0.5f;
            float by = y - drawSize * 0.88f;
            float pct = Math.max(0f, Math.min(1f, hp / (float) maxHp));

            paint.setColor(Color.argb(200, 15, 18, 26));
            canvas.drawRoundRect(bx - 2, by - 2, bx + barW + 2, by + barH + 2, 5f, 5f, paint);
            paint.setColor(isBoss ? Color.rgb(255, 61, 0) : Color.rgb(229, 57, 53));
            canvas.drawRoundRect(bx, by, bx + barW * pct, by + barH, 4f, 4f, paint);

            if (isBoss) {
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setFakeBoldText(true);
                paint.setTextSize(20f * scale);
                paint.setColor(Color.rgb(255, 214, 0));
                canvas.drawText("BOSS: " + profile.getName(), x, by - 8f, paint);
            }
        }
    }
}
