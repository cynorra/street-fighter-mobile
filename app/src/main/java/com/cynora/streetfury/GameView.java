package com.cynora.streetfury;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.Random;

public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    private enum Screen {
        MAIN_MENU,
        FIGHTER_SELECT,
        SHOP,
        FIGHTING,
        ROUND_OVER,
        MATCH_OVER
    }

    private enum GameMode {
        TOURNAMENT,
        SURVIVAL
    }

    public interface AdListener {
        void onCombatModeChanged(boolean inCombat);
        boolean isRewardedAdReady();
        void onRequestRewardedAd();
    }

    private final PlayerProgress progress;
    private final SoundEngine sound;
    private AdListener adListener;
    private float rewardToastTimer = 0f;
    private String rewardToastText = "";
    private final ArenaRenderer arenaRenderer;
    private final CombatEffects effects = new CombatEffects();
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Thread gameThread;
    private volatile boolean running = false;

    private int viewW = 1280;
    private int viewH = 720;
    private float groundY = 580f;
    private float gameTime = 0f;

    private Screen screen = Screen.MAIN_MENU;
    private GameMode mode = GameMode.TOURNAMENT;
    private int currentStage = 1; // 1..4 for tournament, 1..N for survival
    private int currentRound = 1;
    private int playerRoundWins = 0;
    private int enemyRoundWins = 0;
    private float roundTimer = 60f;
    private float bannerTimer = 0f;
    private String bannerText = "";
    private int bannerColor = Color.YELLOW;

    private float hitstopTimer = 0f;
    private float koSlowMoTimer = 0f;
    private float shakeTimer = 0f;
    private float shakeIntensity = 0f;
    private boolean playerWonMatch = false;
    private int lastEarnedCoins = 0;

    private Fighter player;
    private Fighter enemy;
    private final Fighter[] previewFighters = new Fighter[FighterProfile.ROSTER.length];
    private float aiDecisionTimer = 0f;
    private float aiMoveDir = 0f;
    private boolean aiBlocking = false;

    // Multi-touch combat controls
    private boolean holdLeft = false;
    private boolean holdRight = false;
    private boolean holdBlock = false;
    private final RectF btnLeft = new RectF();
    private final RectF btnRight = new RectF();
    private final RectF btnJump = new RectF();
    private final RectF btnPunch = new RectF();
    private final RectF btnKick = new RectF();
    private final RectF btnBlock = new RectF();
    private final RectF btnSpecial = new RectF();
    private final RectF btnBack = new RectF();

    // Menu / UI hit regions
    private final RectF uiBtn1 = new RectF();
    private final RectF uiBtn2 = new RectF();
    private final RectF uiBtn3 = new RectF();
    private final RectF uiBtn4 = new RectF();
    private final RectF uiBtnSound = new RectF();
    private final RectF uiBtnArenaPrev = new RectF();
    private final RectF uiBtnArenaNext = new RectF();
    private final RectF[] fighterCards = new RectF[FighterProfile.ROSTER.length];

    public GameView(Context context) {
        super(context);
        progress = new PlayerProgress(context);
        sound = new SoundEngine();
        arenaRenderer = new ArenaRenderer(context);
        sound.setEnabled(progress.isSoundEnabled());
        for (int i = 0; i < FighterProfile.ROSTER.length; i++) {
            fighterCards[i] = new RectF();
            previewFighters[i] = new Fighter(context, FighterProfile.ROSTER[i], true, 0f, 0f, 1, 1f, 0, 1f);
        }
        getHolder().addCallback(this);
        setFocusable(true);
    }

    public void setAdListener(AdListener listener) {
        this.adListener = listener;
        notifyBannerState();
    }

    public void grantAdReward(int rewardAmount) {
        int bonus = 150 * Math.max(1, rewardAmount);
        progress.addCoins(bonus);
        sound.playVictory();
        rewardToastText = "REWARD EARNED: +" + bonus + " COINS!";
        rewardToastTimer = 2.6f;
    }

    private void setScreen(Screen newScreen) {
        this.screen = newScreen;
        notifyBannerState();
    }

    private void notifyBannerState() {
        if (adListener != null) {
            boolean inCombat = (screen == Screen.FIGHTING || screen == Screen.ROUND_OVER);
            adListener.onCombatModeChanged(inCombat);
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        viewW = Math.max(640, getWidth());
        viewH = Math.max(360, getHeight());
        layoutRegions();
        running = true;
        gameThread = new Thread(this, "StreetFuryLoop");
        gameThread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        viewW = Math.max(640, width);
        viewH = Math.max(360, height);
        layoutRegions();
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        stopLoop();
    }

    public void pauseGame() {
        stopLoop();
    }

    public void resumeGame() {
        if (!running && getHolder().getSurface() != null && getHolder().getSurface().isValid()) {
            running = true;
            gameThread = new Thread(this, "StreetFuryLoop");
            gameThread.start();
        }
    }

    public void destroyGame() {
        stopLoop();
        sound.release();
    }

    private void stopLoop() {
        running = false;
        if (gameThread != null) {
            try {
                gameThread.join(400);
            } catch (InterruptedException ignored) {
            }
            gameThread = null;
        }
    }

    private void layoutRegions() {
        groundY = viewH * 0.80f;
        float pad = Math.min(viewW, viewH) * 0.025f;
        float dSize = Math.min(viewW, viewH) * 0.145f;

        // Left movement pad
        btnLeft.set(pad, viewH - pad - dSize, pad + dSize, viewH - pad);
        btnRight.set(pad * 1.6f + dSize, viewH - pad - dSize, pad * 1.6f + dSize * 2f, viewH - pad);
        btnJump.set(pad + dSize * 0.55f, viewH - pad * 1.6f - dSize * 2f, pad + dSize * 1.55f, viewH - pad * 1.6f - dSize);

        // Right action buttons
        float aSize = Math.min(viewW, viewH) * 0.14f;
        float rx = viewW - pad - aSize;
        float ry = viewH - pad - aSize;
        btnKick.set(rx, ry, rx + aSize, ry + aSize);
        btnPunch.set(rx - aSize - pad * 0.6f, ry, rx - pad * 0.6f, ry + aSize);
        btnSpecial.set(rx, ry - aSize - pad * 0.6f, rx + aSize, ry - pad * 0.6f);
        btnBlock.set(rx - aSize - pad * 0.6f, ry - aSize - pad * 0.6f, rx - pad * 0.6f, ry - pad * 0.6f);

        // Top-left back/home button
        btnBack.set(pad, pad, pad + viewW * 0.11f, pad + viewH * 0.08f);

        // Main menu buttons (centered grid)
        float bw = viewW * 0.34f;
        float bh = viewH * 0.115f;
        float cx = viewW * 0.5f;
        float startY = viewH * 0.40f;
        float gap = viewH * 0.03f;
        uiBtn1.set(cx - bw - pad, startY, cx - pad, startY + bh);
        uiBtn2.set(cx + pad, startY, cx + bw + pad, startY + bh);
        uiBtn3.set(cx - bw - pad, startY + bh + gap, cx - pad, startY + bh * 2 + gap);
        uiBtn4.set(cx + pad, startY + bh + gap, cx + bw + pad, startY + bh * 2 + gap);
        uiBtnSound.set(viewW - pad - viewW * 0.13f, pad, viewW - pad, pad + viewH * 0.08f);

        // Fighter select cards (3 columns x 2 rows for 6 fighters)
        float cardGapX = viewW * 0.018f;
        float cardGapY = viewH * 0.025f;
        float cardW = (viewW - pad * 2f - cardGapX * 2f) / 3f;
        float cardH = viewH * 0.275f;
        float cardStartY = viewH * 0.16f;
        for (int i = 0; i < fighterCards.length; i++) {
            int col = i % 3;
            int row = i / 3;
            float x0 = pad + col * (cardW + cardGapX);
            float y0 = cardStartY + row * (cardH + cardGapY);
            fighterCards[i].set(x0, y0, x0 + cardW, y0 + cardH);
        }

        // Arena switcher arrows at bottom of Fighter Select (above AdMob banner)
        uiBtnArenaPrev.set(cx - viewW * 0.24f, viewH * 0.75f, cx - viewW * 0.16f, viewH * 0.84f);
        uiBtnArenaNext.set(cx + viewW * 0.16f, viewH * 0.75f, cx + viewW * 0.24f, viewH * 0.84f);
    }

    private void startMode(GameMode selectedMode) {
        mode = selectedMode;
        currentStage = 1;
        startMatch();
    }

    private void startMatch() {
        currentRound = 1;
        playerRoundWins = 0;
        enemyRoundWins = 0;
        effects.clear();

        FighterProfile pProf = FighterProfile.getById(progress.getSelectedFighter());
        int enemyId = (mode == GameMode.TOURNAMENT)
                ? (currentStage - 1) % FighterProfile.ROSTER.length
                : (currentStage + progress.getSelectedFighter()) % FighterProfile.ROSTER.length;
        if (enemyId == pProf.id && currentStage < FighterProfile.ROSTER.length) {
            enemyId = (enemyId + 1) % FighterProfile.ROSTER.length;
        }
        FighterProfile eProf = FighterProfile.getById(enemyId);

        float enemyScale = 0.88f + currentStage * 0.09f;
        int enemyBonusHp = (currentStage - 1) * 18;

        player = new Fighter(
                getContext(),
                pProf,
                true,
                viewW * 0.26f,
                groundY,
                1,
                progress.getAttackMultiplier(),
                progress.getBonusHp(),
                progress.getEnergyChargeMultiplier()
        );
        enemy = new Fighter(
                getContext(),
                eProf,
                false,
                viewW * 0.74f,
                groundY,
                -1,
                enemyScale,
                enemyBonusHp,
                0.95f
        );

        startRound();
    }

    private void startRound() {
        effects.clear();
        holdLeft = false;
        holdRight = false;
        holdBlock = false;
        koSlowMoTimer = 0f;
        player.resetForRound(viewW * 0.26f, groundY, 1);
        enemy.resetForRound(viewW * 0.74f, groundY, -1);
        roundTimer = 60f;
        setScreen(Screen.FIGHTING);
        showBanner((mode == GameMode.SURVIVAL ? "WAVE " + currentStage : "ROUND " + currentRound) + " - FIGHT!", Color.rgb(255, 214, 0), 1.35f);
        sound.playRoundBell();
    }

    private void showBanner(String text, int color, float duration) {
        bannerText = text;
        bannerColor = color;
        bannerTimer = duration;
    }

    @Override
    public void run() {
        long lastNs = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = (now - lastNs) / 1_000_000_000f;
            lastNs = now;
            if (dt > 0.05f) dt = 0.05f;

            update(dt);
            render();

            long frameMs = (System.nanoTime() - now) / 1_000_000L;
            long sleepMs = 16L - frameMs;
            if (sleepMs > 0) {
                try {
                    Thread.sleep(sleepMs);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    private void update(float dt) {
        gameTime += dt;
        if (shakeTimer > 0f) shakeTimer = Math.max(0f, shakeTimer - dt);
        if (bannerTimer > 0f) bannerTimer = Math.max(0f, bannerTimer - dt);
        if (rewardToastTimer > 0f) rewardToastTimer = Math.max(0f, rewardToastTimer - dt);

        if (screen == Screen.FIGHTING) {
            if (hitstopTimer > 0f) {
                hitstopTimer = Math.max(0f, hitstopTimer - dt);
                return;
            }
            updateFighting(dt);
        } else if (screen == Screen.ROUND_OVER) {
            float simDt = dt;
            if (koSlowMoTimer > 0f) {
                koSlowMoTimer = Math.max(0f, koSlowMoTimer - dt);
                simDt = dt * 0.22f;
            }
            effects.update(simDt, viewW);
            player.update(simDt, groundY, 64f, viewW - 64f, enemy.x);
            enemy.update(simDt, groundY, 64f, viewW - 64f, player.x);
            if (player.justLanded) effects.spawnGroundDust(player.x, groundY, 10);
            if (enemy.justLanded) effects.spawnGroundDust(enemy.x, groundY, 10);
            if (bannerTimer <= 0f) {
                int neededWins = (mode == GameMode.SURVIVAL) ? 1 : 2;
                if (playerRoundWins >= neededWins || enemyRoundWins >= neededWins) {
                    finishMatch(playerRoundWins >= neededWins);
                } else {
                    currentRound++;
                    startRound();
                }
            }
        }
    }

    private void updateFighting(float dt) {
        roundTimer = Math.max(0f, roundTimer - dt);

        // Player movement & block input
        if (holdBlock) {
            player.setBlocking(true, groundY);
        } else {
            player.setBlocking(false, groundY);
            float moveDir = (holdRight ? 1f : 0f) - (holdLeft ? 1f : 0f);
            player.move(moveDir, groundY);
        }

        // AI logic
        updateAI(dt);

        // Update fighters
        player.update(dt, groundY, 64f, viewW - 64f, enemy.x);
        enemy.update(dt, groundY, 64f, viewW - 64f, player.x);
        if (player.justLanded) effects.spawnGroundDust(player.x, groundY, 8);
        if (enemy.justLanded) effects.spawnGroundDust(enemy.x, groundY, 8);

        // Prevent fighters from overlapping completely
        float dx = enemy.x - player.x;
        float minDist = 66f;
        if (Math.abs(dx) < minDist && Math.abs(player.y - enemy.y) < 110f) {
            float push = (minDist - Math.abs(dx)) * 0.5f;
            float sign = (dx >= 0f) ? 1f : -1f;
            player.x = Math.max(64f, player.x - sign * push);
            enemy.x = Math.min(viewW - 64f, enemy.x + sign * push);
        }

        // Melee combat checks
        resolveMeleeAttack(player, enemy);
        resolveMeleeAttack(enemy, player);

        // Projectiles & particles
        effects.update(dt, viewW);
        resolveProjectiles();

        // Check KO or time out
        if (player.hp <= 0 || enemy.hp <= 0 || roundTimer <= 0f) {
            boolean playerWonRound;
            if (enemy.hp <= 0) {
                playerWonRound = true;
            } else if (player.hp <= 0) {
                playerWonRound = false;
            } else {
                playerWonRound = (player.hp / (float) player.maxHp) >= (enemy.hp / (float) enemy.maxHp);
            }
            if (playerWonRound) {
                playerRoundWins++;
                showBanner(enemy.hp <= 0 ? "K.O.! ROUND WON!" : "TIME UP - YOU WIN!", Color.rgb(0, 230, 118), 2.3f);
            } else {
                enemyRoundWins++;
                showBanner(player.hp <= 0 ? "K.O.! DEFEATED!" : "TIME UP - DEFEAT!", Color.rgb(255, 82, 82), 2.3f);
            }
            if (enemy.hp <= 0 || player.hp <= 0) {
                Fighter koTarget = (enemy.hp <= 0) ? enemy : player;
                koSlowMoTimer = 1.35f;
                effects.triggerScreenFlash(Color.rgb(255, 220, 120), 0.32f);
                effects.spawnShockwave(koTarget.x, koTarget.y - 95f, 240f, 16f, 0.55f, Color.rgb(255, 214, 0));
                effects.spawnShockwave(koTarget.x, koTarget.y - 95f, 170f, 10f, 0.42f, Color.rgb(255, 64, 64));
                effects.spawnHitSparks(koTarget.x, koTarget.y - 95f, Color.rgb(255, 214, 0), 28);
            }
            sound.playKO();
            triggerShake(0.38f, 18f);
            setScreen(Screen.ROUND_OVER);
        }
    }

    private void updateAI(float dt) {
        aiDecisionTimer -= dt;
        float dist = Math.abs(player.x - enemy.x);
        float dirToPlayer = (player.x >= enemy.x) ? 1f : -1f;
        float aggression = Math.min(0.88f, 0.36f + currentStage * 0.11f);

        if (aiDecisionTimer <= 0f) {
            aiDecisionTimer = Math.max(0.14f, 0.38f - currentStage * 0.04f) + random.nextFloat() * 0.16f;
            aiBlocking = false;

            if (enemy.energy >= 100f && dist < 340f && random.nextFloat() < 0.65f) {
                triggerSpecial(enemy);
                aiMoveDir = 0f;
            } else if (player.isAttackActive() && dist < 140f && random.nextFloat() < aggression * 0.65f) {
                aiBlocking = true;
                aiMoveDir = 0f;
            } else if (dist > 118f) {
                aiMoveDir = (random.nextFloat() < 0.82f) ? dirToPlayer : -dirToPlayer * 0.5f;
                if (random.nextFloat() < 0.12f) {
                    enemy.jump(groundY);
                }
            } else {
                aiMoveDir = 0f;
                float roll = random.nextFloat();
                if (roll < aggression * 0.55f) {
                    if (enemy.startPunch()) sound.playPunch();
                } else if (roll < aggression * 0.92f) {
                    if (enemy.startKick()) sound.playKick();
                } else if (roll < 0.96f) {
                    aiBlocking = true;
                } else {
                    aiMoveDir = -dirToPlayer;
                }
            }
        }

        enemy.setBlocking(aiBlocking, groundY);
        if (!aiBlocking) {
            enemy.move(aiMoveDir, groundY);
        }
    }

    private void triggerSpecial(Fighter f) {
        if (!f.startSpecial()) return;
        sound.playSpecial();
        triggerShake(0.22f, 12f);
        effects.triggerScreenFlash(f.profile.accentColor, 0.22f);
        effects.spawnShockwave(f.x, f.y - 105f, 165f, 12f, 0.35f, f.profile.accentColor);
        effects.spawnGroundDust(f.x, groundY, 10);
        effects.spawnFloatingText(f.profile.specialName + "!", f.x, f.y - Fighter.BODY_HEIGHT - 30f, f.profile.accentColor, 34f);

        int specDamage = Math.round(f.profile.baseAttack * 2.15f * f.attackMultiplier);
        if (f.profile.specialType == FighterProfile.SpecialType.ENERGY_WAVE
                || f.profile.specialType == FighterProfile.SpecialType.FLAME_TORNADO) {
            float speed = (f.profile.specialType == FighterProfile.SpecialType.FLAME_TORNADO) ? 560f : 720f;
            float radius = (f.profile.specialType == FighterProfile.SpecialType.FLAME_TORNADO) ? 44f : 32f;
            effects.spawnProjectile(new CombatEffects.Projectile(
                    f.isPlayer,
                    f.profile.specialType,
                    f.profile.accentColor,
                    specDamage,
                    f.x + f.facing * 55f,
                    f.y - 108f,
                    f.facing * speed,
                    radius,
                    1.6f
            ));
            f.hitDelivered = true;
        } else if (f.profile.specialType == FighterProfile.SpecialType.GROUND_SLAM) {
            effects.spawnProjectile(new CombatEffects.Projectile(
                    f.isPlayer,
                    FighterProfile.SpecialType.GROUND_SLAM,
                    f.profile.accentColor,
                    specDamage,
                    f.x + f.facing * 70f,
                    groundY - 26f,
                    f.facing * 640f,
                    40f,
                    0.95f
            ));
            f.hitDelivered = true;
        }
        // PHANTOM_DASH deals melee damage along its fast dash via resolveMeleeAttack
    }

    private void resolveMeleeAttack(Fighter attacker, Fighter defender) {
        if (!attacker.isAttackActive()) return;
        RectF hit = attacker.getAttackHitbox();
        if (!RectF.intersects(hit, defender.getHurtbox())) return;

        attacker.hitDelivered = true;

        float baseMult = (attacker.state == Fighter.State.KICK) ? 1.25f
                : (attacker.state == Fighter.State.SPECIAL ? 2.2f : 1.0f);
        if (attacker.comboStep == 3) baseMult *= 1.35f;

        boolean isCrit = random.nextFloat() < attacker.profile.critChance;
        int dmg = Math.round(attacker.profile.baseAttack * baseMult * attacker.attackMultiplier * (isCrit ? 1.45f : 1.0f));
        float knockback = attacker.facing * (attacker.state == Fighter.State.KICK || attacker.comboStep == 3 ? 340f : 210f);

        int applied = defender.takeDamage(dmg, knockback, attacker.state != Fighter.State.SPECIAL);
        float impactX = (attacker.x + defender.x) * 0.5f;
        float impactY = defender.y - Fighter.BODY_HEIGHT * 0.62f;

        if (applied < 0) {
            sound.playBlock();
            effects.spawnHitSparks(impactX, impactY, Color.CYAN, 8);
            effects.spawnFloatingText("BLOCK -" + (-applied), defender.x, defender.y - Fighter.BODY_HEIGHT - 12f, Color.CYAN, 26f);
        } else if (applied > 0) {
            attacker.addEnergy(16f);
            attacker.currentComboCount++;
            attacker.comboDisplayTimer = 1.6f;

            if (isCrit || attacker.comboStep == 3 || attacker.state == Fighter.State.SPECIAL) {
                sound.playHeavyHit();
                hitstopTimer = 0.048f;
                triggerShake(0.18f, 12f);
                effects.spawnShockwave(impactX, impactY, 120f, 10f, 0.28f, isCrit ? Color.rgb(255, 214, 0) : attacker.profile.accentColor);
                effects.spawnSlashArc(impactX, impactY, attacker.facing, isCrit ? Color.rgb(255, 214, 0) : attacker.profile.accentColor, true);
            } else {
                sound.playPunch();
                triggerShake(0.08f, 5f);
                effects.spawnSlashArc(impactX, impactY, attacker.facing, attacker.profile.accentColor, false);
            }

            effects.spawnHitSparks(impactX, impactY, attacker.profile.accentColor, isCrit ? 18 : 11);
            String label = (isCrit ? "CRIT! -" : "-") + applied;
            effects.spawnFloatingText(label, defender.x, defender.y - Fighter.BODY_HEIGHT - 14f,
                    isCrit ? Color.rgb(255, 214, 0) : Color.WHITE, isCrit ? 34f : 28f);
        }
    }

    private void resolveProjectiles() {
        for (CombatEffects.Projectile p : effects.projectiles) {
            if (!p.alive) continue;
            Fighter target = p.fromPlayer ? enemy : player;
            if (RectF.intersects(p.getHitbox(), target.getHurtbox())) {
                p.alive = false;
                float kb = (p.vx >= 0 ? 1f : -1f) * 380f;
                int applied = target.takeDamage(p.damage, kb, true);
                sound.playHeavyHit();
                hitstopTimer = 0.05f;
                triggerShake(0.20f, 14f);
                effects.spawnHitSparks(p.x, p.y, p.color, 20);
                if (applied < 0) {
                    effects.spawnFloatingText("BLOCK -" + (-applied), target.x, target.y - Fighter.BODY_HEIGHT - 16f, Color.CYAN, 28f);
                } else {
                    effects.spawnFloatingText("SPECIAL -" + applied, target.x, target.y - Fighter.BODY_HEIGHT - 16f, p.color, 34f);
                }
            }
        }
    }

    private void finishMatch(boolean won) {
        playerWonMatch = won;
        setScreen(Screen.MATCH_OVER);
        if (won) {
            sound.playVictory();
            lastEarnedCoins = 75 + currentStage * 35 + (player.hp == player.maxHp ? 40 : 0);
            progress.addCoins(lastEarnedCoins);
            if (mode == GameMode.SURVIVAL) {
                progress.recordWave(currentStage);
            } else if (currentStage >= FighterProfile.ROSTER.length) {
                progress.incrementTournamentWins();
            }
        } else {
            lastEarnedCoins = 20 + currentStage * 10;
            progress.addCoins(lastEarnedCoins);
        }
    }

    private void triggerShake(float duration, float intensity) {
        shakeTimer = Math.max(shakeTimer, duration);
        shakeIntensity = Math.max(shakeIntensity, intensity);
    }

    private void render() {
        SurfaceHolder holder = getHolder();
        if (!holder.getSurface().isValid()) return;
        Canvas canvas = null;
        try {
            canvas = holder.lockCanvas();
            if (canvas == null) return;

            canvas.save();
            if (shakeTimer > 0f) {
                float sx = (random.nextFloat() * 2f - 1f) * shakeIntensity;
                float sy = (random.nextFloat() * 2f - 1f) * shakeIntensity;
                canvas.translate(sx, sy);
            }

            int arenaIdx = (mode == GameMode.TOURNAMENT && (screen == Screen.FIGHTING || screen == Screen.ROUND_OVER || screen == Screen.MATCH_OVER))
                    ? (currentStage - 1) % ArenaRenderer.ARENA_COUNT
                    : progress.getSelectedArena();
            float camX = (player != null && enemy != null) ? ((player.x + enemy.x) * 0.5f - viewW * 0.5f) : (gameTime * 35f);
            arenaRenderer.draw(canvas, viewW, viewH, groundY, arenaIdx, gameTime, camX);

            switch (screen) {
                case MAIN_MENU:
                    drawMainMenu(canvas);
                    break;
                case FIGHTER_SELECT:
                    drawFighterSelect(canvas);
                    break;
                case SHOP:
                    drawShop(canvas);
                    break;
                case FIGHTING:
                case ROUND_OVER:
                case MATCH_OVER:
                    drawCombatScene(canvas);
                    break;
            }

            canvas.restore();
        } finally {
            if (canvas != null) {
                try {
                    holder.unlockCanvasAndPost(canvas);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void drawMainMenu(Canvas canvas) {
        // Dark translucent overlay for crisp contrast
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(115, 8, 10, 20));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        // Live animated preview of selected fighter on the left side of the menu
        float previewScale = Math.min(viewW / 1280f, viewH / 720f) * 1.05f;
        previewFighters[progress.getSelectedFighter()].drawPreview(canvas, viewW * 0.10f, groundY + 18f, previewScale, gameTime);

        // Title
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(viewH * 0.095f);
        paint.setColor(Color.BLACK);
        canvas.drawText("SHADOW KUNG FU", viewW * 0.5f + 5f, viewH * 0.21f + 5f, paint);
        paint.setColor(Color.rgb(255, 214, 0));
        canvas.drawText("SHADOW KUNG FU", viewW * 0.5f, viewH * 0.21f, paint);

        paint.setTextSize(viewH * 0.045f);
        paint.setColor(Color.rgb(0, 229, 255));
        canvas.drawText("STREET FIGHT  •  CYNORA EDITION", viewW * 0.5f, viewH * 0.285f, paint);

        // Stats bar
        paint.setTextSize(viewH * 0.036f);
        paint.setColor(Color.WHITE);
        FighterProfile sel = FighterProfile.getById(progress.getSelectedFighter());
        String statsLine = "COINS: " + progress.getCoins()
                + "   |   FIGHTER: " + sel.name
                + "   |   BEST WAVE: " + progress.getBestWave()
                + "   |   TROPHIES: " + progress.getTournamentWins();
        canvas.drawText(statsLine, viewW * 0.5f, viewH * 0.35f, paint);

        // Menu buttons
        drawStyledButton(canvas, uiBtn1, "TOURNAMENT", Color.rgb(229, 57, 53), Color.WHITE);
        drawStyledButton(canvas, uiBtn2, "SURVIVAL WAVE", Color.rgb(0, 172, 193), Color.WHITE);
        drawStyledButton(canvas, uiBtn3, "FIGHTERS & ARENA", Color.rgb(94, 53, 177), Color.WHITE);
        drawStyledButton(canvas, uiBtn4, "UPGRADE SHOP", Color.rgb(245, 124, 0), Color.WHITE);

        // Sound toggle
        drawStyledButton(canvas, uiBtnSound, progress.isSoundEnabled() ? "SFX: ON" : "SFX: OFF",
                Color.argb(200, 38, 50, 56), Color.WHITE);
    }

    private void drawFighterSelect(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(175, 10, 12, 22));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawStyledButton(canvas, btnBack, "< BACK", Color.rgb(55, 71, 79), Color.WHITE);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(viewH * 0.062f);
        paint.setColor(Color.rgb(255, 214, 0));
        canvas.drawText("SELECT FIGHTER & ARENA", viewW * 0.5f, viewH * 0.11f, paint);

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(viewH * 0.042f);
        paint.setColor(Color.rgb(255, 214, 0));
        canvas.drawText("COINS: " + progress.getCoins(), viewW - viewW * 0.03f, viewH * 0.10f, paint);

        for (int i = 0; i < FighterProfile.ROSTER.length; i++) {
            FighterProfile f = FighterProfile.ROSTER[i];
            RectF r = fighterCards[i];
            boolean unlocked = progress.isFighterUnlocked(f.id);
            boolean selected = progress.getSelectedFighter() == f.id;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(selected ? Color.argb(235, 38, 52, 82) : Color.argb(210, 22, 26, 40));
            canvas.drawRoundRect(r, 16f, 16f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(selected ? 6f : 2.5f);
            paint.setColor(selected ? f.accentColor : Color.argb(120, 255, 255, 255));
            canvas.drawRoundRect(r, 16f, 16f, paint);
            paint.setStyle(Paint.Style.FILL);

            float cx = r.centerX();
            // Live animated real sprite preview on left half of each card
            float cardSpriteScale = Math.min(r.height() / 300f, 0.78f);
            previewFighters[i].drawPreview(canvas, r.left + r.width() * 0.24f, r.bottom - 14f, cardSpriteScale, gameTime + i * 0.4f);

            float infoX = r.left + r.width() * 0.46f;
            float infoW = r.width() * 0.48f;
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.032f);
            paint.setColor(f.accentColor);
            canvas.drawText(f.name, infoX, r.top + r.height() * 0.20f, paint);

            paint.setFakeBoldText(false);
            paint.setTextSize(viewH * 0.021f);
            paint.setColor(Color.LTGRAY);
            canvas.drawText(f.title, infoX, r.top + r.height() * 0.34f, paint);

            // Compact stat bars
            drawMiniStatBar(canvas, infoX, r.top + r.height() * 0.48f, infoW, "HP", f.baseHp / 190f, Color.rgb(76, 175, 80));
            drawMiniStatBar(canvas, infoX, r.top + r.height() * 0.67f, infoW, "ATK", f.baseAttack / 24f, Color.rgb(244, 67, 54));

            // Status footer
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.025f);
            if (selected) {
                paint.setColor(Color.rgb(0, 230, 118));
                canvas.drawText("SEÇİLİ ✓", infoX, r.bottom - r.height() * 0.08f, paint);
            } else if (unlocked) {
                paint.setColor(Color.WHITE);
                canvas.drawText("SEÇMEK İÇİN DOKUN", infoX, r.bottom - r.height() * 0.08f, paint);
            } else {
                paint.setColor(Color.rgb(255, 171, 64));
                canvas.drawText("AÇ (" + f.unlockCost + " COIN)", infoX, r.bottom - r.height() * 0.08f, paint);
            }
        }

        // Arena selector
        drawStyledButton(canvas, uiBtnArenaPrev, "<", Color.rgb(55, 71, 79), Color.WHITE);
        drawStyledButton(canvas, uiBtnArenaNext, ">", Color.rgb(55, 71, 79), Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(viewH * 0.040f);
        paint.setColor(Color.WHITE);
        canvas.drawText("ARENA: " + ArenaRenderer.ARENA_NAMES[progress.getSelectedArena()], viewW * 0.5f, viewH * 0.81f, paint);
    }

    private void drawShop(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(185, 10, 12, 22));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawStyledButton(canvas, btnBack, "< BACK", Color.rgb(55, 71, 79), Color.WHITE);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(viewH * 0.065f);
        paint.setColor(Color.rgb(255, 171, 64));
        canvas.drawText("DOJO UPGRADE SHOP", viewW * 0.5f, viewH * 0.12f, paint);

        paint.setTextSize(viewH * 0.044f);
        paint.setColor(Color.rgb(255, 214, 0));
        canvas.drawText("COINS: " + progress.getCoins(), viewW * 0.5f, viewH * 0.20f, paint);

        drawUpgradeRow(canvas, uiBtn1, "ATTACK POWER (+12%/LV)", progress.getAtkLevel(), Color.rgb(229, 57, 53));
        drawUpgradeRow(canvas, uiBtn2, "MAX HEALTH (+18 HP/LV)", progress.getHpLevel(), Color.rgb(67, 160, 71));
        drawUpgradeRow(canvas, uiBtn3, "SPECIAL CHARGE (+15%/LV)", progress.getEnergyLevel(), Color.rgb(0, 172, 193));
        boolean adReady = (adListener != null && adListener.isRewardedAdReady());
        drawStyledButton(canvas, uiBtn4, adReady ? "WATCH AD: +150 COINS" : "FREE COINS (LOADING AD)",
                adReady ? Color.rgb(255, 196, 0) : Color.rgb(96, 108, 120),
                adReady ? Color.BLACK : Color.WHITE);

        if (rewardToastTimer > 0f) {
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.045f);
            paint.setColor(Color.rgb(0, 230, 118));
            canvas.drawText(rewardToastText, viewW * 0.5f, viewH * 0.78f, paint);
        }
    }

    private void drawUpgradeRow(Canvas canvas, RectF rect, String title, int level, int color) {
        String label;
        if (level >= PlayerProgress.MAX_UPGRADE_LEVEL) {
            label = title + "  [MAX]";
        } else {
            label = title + "  LV " + level + " (" + progress.getUpgradeCost(level) + " C)";
        }
        drawStyledButton(canvas, rect, label, color, Color.WHITE);
    }

    private void drawCombatScene(Canvas canvas) {
        float scale = Math.min(viewW / 1280f, viewH / 720f);
        scale = Math.max(0.75f, Math.min(1.25f, scale));

        if (player != null) player.draw(canvas, scale);
        if (enemy != null) enemy.draw(canvas, scale);
        effects.draw(canvas);
        effects.drawScreenOverlay(canvas, viewW, viewH, koSlowMoTimer > 0f, gameTime);

        drawHud(canvas);
        if (screen == Screen.FIGHTING) {
            drawCombatControls(canvas);
        }

        // Round / KO banner
        if (bannerTimer > 0f && bannerText.length() > 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(150, 0, 0, 0));
            canvas.drawRect(0, viewH * 0.38f, viewW, viewH * 0.56f, paint);

            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.082f);
            paint.setColor(Color.BLACK);
            canvas.drawText(bannerText, viewW * 0.5f + 4f, viewH * 0.495f + 4f, paint);
            paint.setColor(bannerColor);
            canvas.drawText(bannerText, viewW * 0.5f, viewH * 0.495f, paint);
        }

        // Match over modal
        if (screen == Screen.MATCH_OVER) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(185, 8, 10, 18));
            canvas.drawRect(0, 0, viewW, viewH, paint);

            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.095f);
            paint.setColor(playerWonMatch ? Color.rgb(0, 230, 118) : Color.rgb(255, 82, 82));
            String headline = playerWonMatch
                    ? (mode == GameMode.TOURNAMENT && currentStage >= FighterProfile.ROSTER.length ? "CHAMPION!" : "VICTORY!")
                    : "KNOCKED OUT";
            canvas.drawText(headline, viewW * 0.5f, viewH * 0.25f, paint);

            paint.setTextSize(viewH * 0.044f);
            paint.setColor(Color.rgb(255, 214, 0));
            canvas.drawText("REWARD: +" + lastEarnedCoins + " COINS   |   TOTAL: " + progress.getCoins(), viewW * 0.5f, viewH * 0.34f, paint);

            String primaryBtn = playerWonMatch
                    ? (mode == GameMode.TOURNAMENT && currentStage >= FighterProfile.ROSTER.length ? "NEW TOURNAMENT" : "NEXT STAGE >")
                    : "RETRY MATCH";
            drawStyledButton(canvas, uiBtn1, primaryBtn, Color.rgb(67, 160, 71), Color.WHITE);
            drawStyledButton(canvas, uiBtn2, "UPGRADE SHOP", Color.rgb(245, 124, 0), Color.WHITE);
            drawStyledButton(canvas, uiBtn3, "MAIN MENU", Color.rgb(55, 71, 79), Color.WHITE);
            boolean adReady = (adListener != null && adListener.isRewardedAdReady());
            drawStyledButton(canvas, uiBtn4, adReady ? "WATCH AD: +150 COINS" : "BONUS AD LOADING...",
                    adReady ? Color.rgb(255, 196, 0) : Color.rgb(96, 108, 120),
                    adReady ? Color.BLACK : Color.WHITE);

            if (rewardToastTimer > 0f) {
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setFakeBoldText(true);
                paint.setTextSize(viewH * 0.044f);
                paint.setColor(Color.rgb(0, 230, 118));
                canvas.drawText(rewardToastText, viewW * 0.5f, viewH * 0.78f, paint);
            }
        }
    }

    private void drawHud(Canvas canvas) {
        float top = viewH * 0.03f;
        float barW = viewW * 0.36f;
        float barH = viewH * 0.042f;
        float leftX = viewW * 0.04f;
        float rightX = viewW - viewW * 0.04f - barW;

        // Player HP bar (left)
        drawHpBar(canvas, leftX, top, barW, barH, player, true);
        // Enemy HP bar (right)
        drawHpBar(canvas, rightX, top, barW, barH, enemy, false);

        // Center timer & stage
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(viewH * 0.068f);
        paint.setColor(roundTimer <= 10f ? Color.rgb(255, 82, 82) : Color.WHITE);
        canvas.drawText(String.valueOf((int) Math.ceil(roundTimer)), viewW * 0.5f, top + barH + viewH * 0.02f, paint);

        paint.setTextSize(viewH * 0.028f);
        paint.setColor(Color.rgb(255, 214, 0));
        String stageLabel = (mode == GameMode.SURVIVAL)
                ? "WAVE " + currentStage
                : "STAGE " + currentStage + "/" + FighterProfile.ROSTER.length + "  •  R" + currentRound;
        canvas.drawText(stageLabel, viewW * 0.5f, top + barH + viewH * 0.062f, paint);

        // Round win dots
        for (int i = 0; i < 2; i++) {
            paint.setColor(i < playerRoundWins ? Color.rgb(255, 214, 0) : Color.argb(90, 255, 255, 255));
            canvas.drawCircle(leftX + barW - 18f - i * 24f, top + barH + 34f, 8f, paint);

            paint.setColor(i < enemyRoundWins ? Color.rgb(255, 82, 82) : Color.argb(90, 255, 255, 255));
            canvas.drawCircle(rightX + 18f + i * 24f, top + barH + 34f, 8f, paint);
        }

        // Player combo badge
        if (player != null && player.currentComboCount >= 2) {
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTextSize(viewH * 0.055f);
            paint.setColor(Color.rgb(255, 214, 0));
            canvas.drawText(player.currentComboCount + "x COMBO!", leftX, top + barH + viewH * 0.13f, paint);
        }

        // Small exit/menu icon top-center below stage
        btnBack.set(viewW * 0.45f, top + barH + viewH * 0.075f, viewW * 0.55f, top + barH + viewH * 0.135f);
        drawStyledButton(canvas, btnBack, "MENU", Color.argb(150, 38, 50, 56), Color.WHITE);
    }

    private void drawHpBar(Canvas canvas, float x, float y, float w, float h, Fighter f, boolean isLeft) {
        if (f == null) return;
        float hpPct = Math.max(0f, Math.min(1f, f.hp / (float) f.maxHp));
        float trailPct = Math.max(0f, Math.min(1f, f.displayHp / (float) f.maxHp));

        // Background
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(190, 18, 22, 32));
        canvas.drawRoundRect(x, y, x + w, y + h, 8f, 8f, paint);

        // Red damage trail
        paint.setColor(Color.rgb(211, 47, 47));
        if (isLeft) {
            canvas.drawRoundRect(x, y, x + w * trailPct, y + h, 8f, 8f, paint);
        } else {
            canvas.drawRoundRect(x + w * (1f - trailPct), y, x + w, y + h, 8f, 8f, paint);
        }

        // Actual HP
        paint.setColor(hpPct > 0.30f ? Color.rgb(0, 230, 118) : Color.rgb(255, 145, 0));
        if (isLeft) {
            canvas.drawRoundRect(x, y, x + w * hpPct, y + h, 8f, 8f, paint);
        } else {
            canvas.drawRoundRect(x + w * (1f - hpPct), y, x + w, y + h, 8f, 8f, paint);
        }

        // Border
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.WHITE);
        canvas.drawRoundRect(x, y, x + w, y + h, 8f, 8f, paint);
        paint.setStyle(Paint.Style.FILL);

        // Special energy meter below HP
        float ey = y + h + 8f;
        float eh = h * 0.42f;
        float ePct = Math.max(0f, Math.min(1f, f.energy / 100f));
        paint.setColor(Color.argb(170, 18, 22, 32));
        canvas.drawRoundRect(x, ey, x + w * 0.72f, ey + eh, 6f, 6f, paint);
        paint.setColor(ePct >= 1f ? Color.rgb(255, 214, 0) : f.profile.accentColor);
        float ew = w * 0.72f * ePct;
        if (isLeft) {
            canvas.drawRoundRect(x, ey, x + ew, ey + eh, 6f, 6f, paint);
        } else {
            float rx = x + w * 0.28f;
            canvas.drawRoundRect(rx + (w * 0.72f - ew), ey, rx + w * 0.72f, ey + eh, 6f, 6f, paint);
        }

        // Fighter name
        paint.setTextAlign(isLeft ? Paint.Align.LEFT : Paint.Align.RIGHT);
        paint.setFakeBoldText(true);
        paint.setTextSize(viewH * 0.032f);
        paint.setColor(Color.WHITE);
        canvas.drawText(f.profile.name, isLeft ? x + 6f : x + w - 6f, ey + eh + viewH * 0.035f, paint);
    }

    private void drawCombatControls(Canvas canvas) {
        drawControlCircle(canvas, btnLeft, "<", holdLeft ? Color.argb(210, 0, 229, 255) : Color.argb(115, 255, 255, 255));
        drawControlCircle(canvas, btnRight, ">", holdRight ? Color.argb(210, 0, 229, 255) : Color.argb(115, 255, 255, 255));
        drawControlCircle(canvas, btnJump, "JUMP", Color.argb(120, 255, 255, 255));

        drawControlCircle(canvas, btnPunch, "PUNCH", Color.argb(165, 229, 57, 53));
        drawControlCircle(canvas, btnKick, "KICK", Color.argb(165, 255, 145, 0));
        drawControlCircle(canvas, btnBlock, "BLK", holdBlock ? Color.argb(220, 0, 229, 255) : Color.argb(145, 38, 166, 154));

        boolean specReady = player != null && player.energy >= 100f;
        int specColor = specReady ? Color.argb(230, 255, 214, 0) : Color.argb(90, 120, 120, 140);
        drawControlCircle(canvas, btnSpecial, "SPEC", specColor);
    }

    private void drawControlCircle(Canvas canvas, RectF r, String label, int bgColor) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(bgColor);
        canvas.drawOval(r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.argb(190, 255, 255, 255));
        canvas.drawOval(r, paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(r.height() * 0.27f);
        paint.setColor(Color.WHITE);
        canvas.drawText(label, r.centerX(), r.centerY() + r.height() * 0.10f, paint);
    }

    private void drawStyledButton(Canvas canvas, RectF r, String text, int bgColor, int textColor) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(bgColor);
        canvas.drawRoundRect(r, 14f, 14f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(Color.argb(170, 255, 255, 255));
        canvas.drawRoundRect(r, 14f, 14f, paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(Math.min(r.height() * 0.42f, viewH * 0.036f));
        paint.setColor(textColor);
        canvas.drawText(text, r.centerX(), r.centerY() + paint.getTextSize() * 0.34f, paint);
    }

    private void drawMiniStatBar(Canvas canvas, float x, float y, float w, String label, float pct, int color) {
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(viewH * 0.024f);
        paint.setColor(Color.WHITE);
        canvas.drawText(label, x, y, paint);

        float barTop = y + 6f;
        float barH = 12f;
        paint.setColor(Color.argb(110, 255, 255, 255));
        canvas.drawRoundRect(x, barTop, x + w, barTop + barH, 5f, 5f, paint);
        paint.setColor(color);
        canvas.drawRoundRect(x, barTop, x + w * Math.max(0.1f, Math.min(1f, pct)), barTop + barH, 5f, 5f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int idx = event.getActionIndex();
        float tx = event.getX(idx);
        float ty = event.getY(idx);

        if (screen == Screen.FIGHTING) {
            handleCombatTouch(event, action, tx, ty);
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            handleMenuTap(tx, ty);
        }
        return true;
    }

    private void handleCombatTouch(MotionEvent event, int action, float tx, float ty) {
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (btnBack.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
                layoutRegions();
                return;
            }
            if (btnJump.contains(tx, ty)) {
                if (player.jump(groundY)) {
                    effects.spawnGroundDust(player.x, groundY, 7);
                }
            } else if (btnPunch.contains(tx, ty)) {
                if (player.startPunch()) sound.playPunch();
            } else if (btnKick.contains(tx, ty)) {
                if (player.startKick()) sound.playKick();
            } else if (btnSpecial.contains(tx, ty)) {
                triggerSpecial(player);
            }
        }

        // Recompute held directional & block buttons across all active pointers
        boolean left = false;
        boolean right = false;
        boolean block = false;
        int count = event.getPointerCount();
        int upIndex = (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL)
                ? event.getActionIndex() : -1;

        for (int i = 0; i < count; i++) {
            if (i == upIndex) continue;
            float px = event.getX(i);
            float py = event.getY(i);
            if (btnLeft.contains(px, py)) left = true;
            if (btnRight.contains(px, py)) right = true;
            if (btnBlock.contains(px, py)) block = true;
        }
        holdLeft = left;
        holdRight = right;
        holdBlock = block;
    }

    private void handleMenuTap(float tx, float ty) {
        if (screen == Screen.MAIN_MENU) {
            if (uiBtn1.contains(tx, ty)) {
                sound.playUiClick();
                startMode(GameMode.TOURNAMENT);
            } else if (uiBtn2.contains(tx, ty)) {
                sound.playUiClick();
                startMode(GameMode.SURVIVAL);
            } else if (uiBtn3.contains(tx, ty)) {
                sound.playUiClick();
                layoutRegions();
                setScreen(Screen.FIGHTER_SELECT);
            } else if (uiBtn4.contains(tx, ty)) {
                sound.playUiClick();
                layoutRegions();
                setScreen(Screen.SHOP);
            } else if (uiBtnSound.contains(tx, ty)) {
                progress.toggleSound();
                sound.setEnabled(progress.isSoundEnabled());
                sound.playUiClick();
            }
        } else if (screen == Screen.FIGHTER_SELECT) {
            if (btnBack.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
                return;
            }
            if (uiBtnArenaPrev.contains(tx, ty)) {
                sound.playUiClick();
                progress.setSelectedArena(progress.getSelectedArena() - 1);
                return;
            }
            if (uiBtnArenaNext.contains(tx, ty)) {
                sound.playUiClick();
                progress.setSelectedArena(progress.getSelectedArena() + 1);
                return;
            }
            for (int i = 0; i < fighterCards.length; i++) {
                if (fighterCards[i].contains(tx, ty)) {
                    sound.playUiClick();
                    if (progress.isFighterUnlocked(i)) {
                        progress.setSelectedFighter(i);
                    } else {
                        progress.unlockFighter(i);
                    }
                    return;
                }
            }
        } else if (screen == Screen.SHOP) {
            if (btnBack.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
            } else if (uiBtn1.contains(tx, ty)) {
                if (progress.upgradeAtk()) sound.playVictory();
                else sound.playUiClick();
            } else if (uiBtn2.contains(tx, ty)) {
                if (progress.upgradeHp()) sound.playVictory();
                else sound.playUiClick();
            } else if (uiBtn3.contains(tx, ty)) {
                if (progress.upgradeEnergy()) sound.playVictory();
                else sound.playUiClick();
            } else if (uiBtn4.contains(tx, ty)) {
                sound.playUiClick();
                if (adListener != null) {
                    adListener.onRequestRewardedAd();
                }
            }
        } else if (screen == Screen.MATCH_OVER) {
            if (uiBtn1.contains(tx, ty)) {
                sound.playUiClick();
                if (playerWonMatch) {
                    if (mode == GameMode.TOURNAMENT && currentStage >= FighterProfile.ROSTER.length) {
                        currentStage = 1;
                    } else {
                        currentStage++;
                    }
                }
                startMatch();
            } else if (uiBtn2.contains(tx, ty)) {
                sound.playUiClick();
                layoutRegions();
                setScreen(Screen.SHOP);
            } else if (uiBtn3.contains(tx, ty)) {
                sound.playUiClick();
                layoutRegions();
                setScreen(Screen.MAIN_MENU);
            } else if (uiBtn4.contains(tx, ty)) {
                sound.playUiClick();
                if (adListener != null) {
                    adListener.onRequestRewardedAd();
                }
            }
        }
    }
}
