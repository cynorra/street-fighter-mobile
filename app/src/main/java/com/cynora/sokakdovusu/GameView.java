package com.cynora.sokakdovusu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    private enum Screen {
        MAIN_MENU,
        MAP,
        SHOP,
        CHARACTERS,
        QUESTS,
        SETTINGS,
        PLAYING,
        PAUSED,
        LEVEL_COMPLETE,
        GAME_OVER
    }

    public interface HostListener {
        void onGameplayStateChanged(boolean inGameplay);
        boolean isRewardedAdReady();
        void onRequestRewardedAd();
        void onSuggestReview();
        void onManualReviewClick();
        void onInviteFriendsClick(PlayerProgress progress, int highestLevel);
        void onOpenPrivacyPolicy();
        boolean isAdPrivacyOptionsRequired();
        void onOpenAdPrivacyOptions();
    }

    private static class FloatingText {
        String text;
        float x, y, life, maxLife, size;
        int color;

        FloatingText(String text, float x, float y, int color, float size) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.color = color;
            this.size = size;
            this.life = 0.85f;
            this.maxLife = 0.85f;
        }
    }

    private static class Spark {
        float x, y, vx, vy, size, life, maxLife;
        int color;

        Spark(float x, float y, float vx, float vy, float size, float life, int color) {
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

    private static class PickupItem {
        boolean isHeart;
        float x, y, life;
        int value;

        PickupItem(boolean isHeart, float x, float y, int value) {
            this.isHeart = isHeart;
            this.x = x;
            this.y = y;
            this.value = value;
            this.life = 12f;
        }
    }

    private final PlayerProgress progress;
    private final SoundEngine sound;
    private final ArenaRenderer arenaRenderer;
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private HostListener hostListener;
    private Thread gameThread;
    private volatile boolean running = false;

    private int viewW = 1280;
    private int viewH = 720;
    private float streetTopY = 470f;
    private float streetBottomY = 675f;
    private float gameTime = 0f;

    private Screen screen = Screen.MAIN_MENU;
    private int currentWave = 1;
    private static final int TOTAL_WAVES = 10;
    private float waveDelayTimer = 0f;
    private float shakeTimer = 0f;
    private float shakeIntensity = 0f;
    private float toastTimer = 0f;
    private String toastText = "";

    // Combo & ULTI visual juice
    private int comboCount = 0;
    private float comboTimer = 0f;
    private float ultiFlashTimer = 0f;
    private float shockwaveRadius = 0f;
    private float shockwaveAlpha = 0f;
    private float shockwaveX = 0f;
    private float shockwaveY = 0f;

    private BrawlerEntity player;
    private final List<BrawlerEntity> enemies = new ArrayList<>();
    private final List<BrawlerEntity> drawOrder = new ArrayList<>();
    private final List<FloatingText> texts = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private final List<PickupItem> pickups = new ArrayList<>();

    private final BrawlerEntity menuHero;
    private final BrawlerEntity menuSopali;
    private final BrawlerEntity menuSerseri;
    private final SpriteAtlas[] playableAtlases = new SpriteAtlas[FighterProfile.PLAYABLE.length];

    // Analog 360° virtual joystick
    private float joyCenterX, joyCenterY, joyRadius;
    private float joyThumbX, joyThumbY;
    private float joyDirX = 0f, joyDirY = 0f;
    private int joyPointerId = -1;

    // Combat buttons
    private final RectF btnHit = new RectF();
    private final RectF btnKick = new RectF();
    private final RectF btnUlti = new RectF();
    private final RectF btnDash = new RectF();
    private final RectF btnPause = new RectF();

    // Main menu buttons
    private final RectF menuPlay = new RectF();
    private final RectF menuMap = new RectF();
    private final RectF menuShop = new RectF();
    private final RectF menuChars = new RectF();
    private final RectF menuSettings = new RectF();
    private final RectF menuInvite = new RectF();
    private final RectF menuQuests = new RectF();

    // Sub-screen buttons
    private final RectF btnBack = new RectF();
    private final RectF subBtn1 = new RectF();
    private final RectF subBtn2 = new RectF();
    private final RectF subBtn3 = new RectF();
    private final RectF subBtn4 = new RectF();
    private final RectF[] gridCards = new RectF[8];
    private final RectF btnCharPrev = new RectF();
    private final RectF btnCharNext = new RectF();
    private int charPage = 0;

    public GameView(Context context) {
        super(context);
        progress = new PlayerProgress(context);
        sound = new SoundEngine();
        arenaRenderer = new ArenaRenderer(context);
        sound.setEnabled(progress.isSoundEnabled());
        sound.setMusicEnabled(progress.isMusicEnabled());

        menuHero = new BrawlerEntity(context, FighterProfile.PLAYABLE[0], true, false, 0, 0, 1, 1f, 0, 1f);
        menuSopali = new BrawlerEntity(context, FighterProfile.ENEMY_SOPALI, false, false, 0, 0, -1, 1f, 0, 1f);
        menuSerseri = new BrawlerEntity(context, FighterProfile.ENEMY_SERSERI, false, false, 0, 0, -1, 1f, 0, 1f);
        menuSopali.showHpBar = false;
        menuSerseri.showHpBar = false;

        for (int i = 0; i < FighterProfile.PLAYABLE.length; i++) {
            playableAtlases[i] = SpriteAtlas.load(context, FighterProfile.PLAYABLE[i].spriteKey);
        }
        for (int i = 0; i < gridCards.length; i++) {
            gridCards[i] = new RectF();
        }

        getHolder().addCallback(this);
        setFocusable(true);
    }

    public void setHostListener(HostListener listener) {
        this.hostListener = listener;
        notifyGameplayState();
    }

    public void grantAdReward(int amount) {
        int bonus = 150 * Math.max(1, amount);
        progress.addCoins(bonus);
        sound.playVictory();
        showToast(Strings.t("ÖDÜL KAZANILDI: +" + bonus + " ALTIN!", "REWARD EARNED: +" + bonus + " COINS!"));
    }

    public void notifyInviteCoinsEarned(String message) {
        sound.playVictory();
        showToast(message);
    }

    private void resetJoystick() {
        joyPointerId = -1;
        joyDirX = 0f;
        joyDirY = 0f;
        joyThumbX = joyCenterX;
        joyThumbY = joyCenterY;
    }

    public boolean handleBackPressed() {
        if (screen == Screen.PLAYING) {
            resetJoystick();
            setScreen(Screen.PAUSED);
            return true;
        }
        if (screen == Screen.PAUSED) {
            setScreen(Screen.PLAYING);
            return true;
        }
        if (screen != Screen.MAIN_MENU) {
            setScreen(Screen.MAIN_MENU);
            return true;
        }
        return false;
    }

    private void setScreen(Screen next) {
        if (next != Screen.PLAYING) {
            resetJoystick();
        }
        screen = next;
        notifyGameplayState();
    }

    private void notifyGameplayState() {
        if (hostListener != null) {
            hostListener.onGameplayStateChanged(screen == Screen.PLAYING);
        }
    }

    private void showToast(String msg) {
        toastText = msg;
        toastTimer = 2.4f;
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        viewW = Math.max(640, getWidth());
        viewH = Math.max(360, getHeight());
        layoutUI();
        running = true;
        gameThread = new Thread(this, "SokakDovusuLoop");
        gameThread.start();
        if (progress.isMusicEnabled()) sound.startMusic();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        viewW = Math.max(640, width);
        viewH = Math.max(360, height);
        layoutUI();
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        stopLoop();
    }

    public void pauseGame() {
        sound.stopMusic();
        stopLoop();
    }

    public void resumeGame() {
        if (progress.isMusicEnabled()) sound.startMusic();
        if (!running && getHolder().getSurface() != null && getHolder().getSurface().isValid()) {
            running = true;
            gameThread = new Thread(this, "SokakDovusuLoop");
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

    private void layoutUI() {
        streetTopY = viewH * 0.66f;
        streetBottomY = viewH * 0.94f;
        float pad = Math.min(viewW, viewH) * 0.025f;

        // Analog joystick (bottom-left)
        joyRadius = viewH * 0.135f;
        joyCenterX = viewW * 0.135f;
        joyCenterY = viewH * 0.785f;
        joyThumbX = joyCenterX;
        joyThumbY = joyCenterY;

        // Combat buttons (HIT, KICK, ULTI, DASH)
        float hitSize = viewH * 0.205f;
        float kickSize = viewH * 0.145f;
        float ultiSize = viewH * 0.150f;
        float dashSize = viewH * 0.132f;
        btnHit.set(viewW * 0.87f - hitSize * 0.5f, viewH * 0.76f - hitSize * 0.5f,
                viewW * 0.87f + hitSize * 0.5f, viewH * 0.76f + hitSize * 0.5f);
        btnKick.set(viewW * 0.76f - kickSize * 0.5f, viewH * 0.865f - kickSize * 0.5f,
                viewW * 0.76f + kickSize * 0.5f, viewH * 0.865f + kickSize * 0.5f);
        btnUlti.set(viewW * 0.92f - ultiSize * 0.5f, viewH * 0.575f - ultiSize * 0.5f,
                viewW * 0.92f + ultiSize * 0.5f, viewH * 0.575f + ultiSize * 0.5f);
        btnDash.set(viewW * 0.775f - dashSize * 0.5f, viewH * 0.68f - dashSize * 0.5f,
                viewW * 0.775f + dashSize * 0.5f, viewH * 0.68f + dashSize * 0.5f);

        float pSize = viewH * 0.072f;
        btnPause.set(viewW * 0.81f - pSize * 0.5f, viewH * 0.065f - pSize * 0.5f,
                viewW * 0.81f + pSize * 0.5f, viewH * 0.065f + pSize * 0.5f);

        // Main menu right-side glossy pill buttons + top-left Invite & Daily/Quests
        float bx0 = viewW * 0.625f;
        float bx1 = viewW * 0.915f;
        float bh = viewH * 0.10f;
        float bgap = viewH * 0.022f;
        float by = viewH * 0.19f;
        menuPlay.set(bx0, by, bx1, by + bh);
        menuMap.set(bx0, by + (bh + bgap), bx1, by + (bh + bgap) + bh);
        menuChars.set(bx0, by + (bh + bgap) * 2, bx1, by + (bh + bgap) * 2 + bh);
        menuShop.set(bx0, by + (bh + bgap) * 3, bx1, by + (bh + bgap) * 3 + bh);
        menuSettings.set(bx0, by + (bh + bgap) * 4, bx1, by + (bh + bgap) * 4 + bh);

        menuInvite.set(pad, pad, pad + viewW * 0.21f, pad + viewH * 0.084f);
        menuQuests.set(pad + viewW * 0.225f, pad, pad + viewW * 0.445f, pad + viewH * 0.084f);

        // Sub-screen back & action buttons
        btnBack.set(pad, pad, pad + viewW * 0.13f, pad + viewH * 0.085f);

        float sw = viewW * 0.40f;
        float sh = viewH * 0.115f;
        float cx = viewW * 0.5f;
        float sy = viewH * 0.28f;
        float sgap = viewH * 0.03f;
        subBtn1.set(cx - sw - pad, sy, cx - pad, sy + sh);
        subBtn2.set(cx + pad, sy, cx + sw + pad, sy + sh);
        subBtn3.set(cx - sw - pad, sy + sh + sgap, cx - pad, sy + sh * 2 + sgap);
        subBtn4.set(cx + pad, sy + sh + sgap, cx + sw + pad, sy + sh * 2 + sgap);

        // 4x2 grid for Map & Characters (16 fighters = 2 full pages)
        float gxGap = viewW * 0.018f;
        float gyGap = viewH * 0.022f;
        float cw = (viewW - pad * 2f - gxGap * 3f) / 4f;
        float ch = viewH * 0.275f;
        float gy0 = viewH * 0.165f;
        for (int i = 0; i < 8; i++) {
            int col = i % 4;
            int row = i / 4;
            float x0 = pad + col * (cw + gxGap);
            float y0 = gy0 + row * (ch + gyGap);
            gridCards[i].set(x0, y0, x0 + cw, y0 + ch);
        }
        btnCharPrev.set(cx - viewW * 0.18f, viewH * 0.76f, cx - viewW * 0.09f, viewH * 0.845f);
        btnCharNext.set(cx + viewW * 0.09f, viewH * 0.76f, cx + viewW * 0.18f, viewH * 0.845f);
    }

    private void startLevel(int levelIndex) {
        progress.setSelectedLevel(levelIndex);
        currentWave = 1;
        waveDelayTimer = 0f;
        comboCount = 0;
        comboTimer = 0f;
        ultiFlashTimer = 0f;
        shockwaveAlpha = 0f;
        enemies.clear();
        texts.clear();
        sparks.clear();
        pickups.clear();
        resetJoystick();

        FighterProfile pProf = FighterProfile.getById(progress.getSelectedCharacter());
        player = new BrawlerEntity(
                getContext(),
                pProf,
                true,
                false,
                viewW * 0.22f,
                (streetTopY + streetBottomY) * 0.5f,
                1,
                progress.getAttackMultiplier(),
                progress.getBonusHp(),
                progress.getRageMultiplier()
        );
        spawnWave(currentWave);
        setScreen(Screen.PLAYING);
    }

    private void spawnWave(int wave) {
        enemies.clear();
        int level = progress.getSelectedLevel();
        float diffMult = 0.85f + level * 0.14f + (wave - 1) * 0.06f;

        if (wave == TOTAL_WAVES) {
            FighterProfile bossProf = FighterProfile.getBossForLevel(level);
            enemies.add(new BrawlerEntity(
                    getContext(), bossProf, false, true,
                    viewW * 0.88f, (streetTopY + streetBottomY) * 0.5f, -1,
                    diffMult, level * 25, 1f));
            enemies.add(new BrawlerEntity(
                    getContext(), FighterProfile.getStageEnemy(level, 1), false, false,
                    viewW * 0.94f, streetTopY + 35f, -1, diffMult * 0.9f, level * 8, 1f));
            showToast(Strings.t("BOSS GELDİ: ", "BOSS INCOMING: ") + bossProf.getName() + "!");
        } else {
            int count = Math.min(4, 2 + (wave / 3));
            for (int i = 0; i < count; i++) {
                boolean fromLeft = (i % 2 == 1 && wave >= 3);
                float sx = fromLeft ? (viewW * 0.05f - i * 24f) : (viewW * 0.90f + i * 38f);
                float sy = streetTopY + 25f + random.nextFloat() * Math.max(20f, streetBottomY - streetTopY - 45f);
                FighterProfile ep = FighterProfile.getStageEnemy(level, i);
                enemies.add(new BrawlerEntity(
                        getContext(), ep, false, false,
                        sx, sy, fromLeft ? 1 : -1, diffMult, level * 10 + wave * 4, 1f));
            }
        }
    }

    private void spawnSparks(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            float spd = 110f + random.nextFloat() * 300f;
            sparks.add(new Spark(x, y,
                    (float) Math.cos(ang) * spd,
                    (float) Math.sin(ang) * spd - 60f,
                    4f + random.nextFloat() * 6f,
                    0.22f + random.nextFloat() * 0.24f,
                    (i % 3 == 0) ? Color.WHITE : color));
        }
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
        if (toastTimer > 0f) toastTimer = Math.max(0f, toastTimer - dt);
        if (ultiFlashTimer > 0f) ultiFlashTimer = Math.max(0f, ultiFlashTimer - dt);
        if (shockwaveAlpha > 0f) {
            shockwaveRadius += 720f * dt;
            shockwaveAlpha = Math.max(0f, shockwaveAlpha - 2.4f * dt);
        }
        if (comboTimer > 0f) {
            comboTimer -= dt;
            if (comboTimer <= 0f) comboCount = 0;
        }

        if (screen == Screen.MAIN_MENU) {
            menuHero.animTime = gameTime;
            menuSopali.animTime = gameTime + 0.3f;
            menuSerseri.animTime = gameTime + 0.6f;
            return;
        }
        if (screen != Screen.PLAYING || player == null) return;

        // Player movement (skip overriding velocity while dashing)
        if (player.dashTimer <= 0f) {
            player.setMove(joyDirX, joyDirY);
        }
        player.update(dt, viewW * 0.06f, viewW * 0.94f, streetTopY, streetBottomY);

        // Ground pickup collection
        Iterator<PickupItem> pit = pickups.iterator();
        while (pit.hasNext()) {
            PickupItem item = pit.next();
            item.life -= dt;
            if (item.life <= 0f) {
                pit.remove();
                continue;
            }
            if (Math.hypot(player.x - item.x, player.y - item.y) < 74f) {
                if (item.isHeart) {
                    player.hp = Math.min(player.maxHp, player.hp + item.value);
                    sound.playHeart();
                    texts.add(new FloatingText("+" + item.value + " HP", player.x, player.y - 185f, Color.rgb(74, 222, 82), 30f));
                } else {
                    progress.addCoins(item.value);
                    sound.playCoin();
                    texts.add(new FloatingText("+" + item.value + " K", player.x, player.y - 185f, Color.rgb(255, 214, 0), 30f));
                }
                spawnSparks(item.x, item.y - 20f, item.isHeart ? Color.rgb(74, 222, 82) : Color.rgb(255, 214, 0), 8);
                pit.remove();
            }
        }

        // Enemy AI & updates
        int aliveCount = 0;
        Iterator<BrawlerEntity> eit = enemies.iterator();
        while (eit.hasNext()) {
            BrawlerEntity e = eit.next();
            if (e.isAlive()) {
                aliveCount++;
                updateEnemyAI(e);
            }
            e.update(dt, viewW * 0.04f, viewW * 0.96f, streetTopY, streetBottomY);
            if (e.deadAndDone) eit.remove();
        }

        // Player attacks
        if (player.isAttackActive()) {
            boolean hitAny = false;
            float reachX = (player.state == BrawlerEntity.State.ULTI) ? 230f
                    : (player.state == BrawlerEntity.State.KICK ? 132f : 114f);
            float reachY = (player.state == BrawlerEntity.State.ULTI) ? 125f : 56f;
            float dmgMult = (player.state == BrawlerEntity.State.ULTI) ? 2.5f
                    : (player.state == BrawlerEntity.State.KICK ? 1.3f : 1.0f);

            for (BrawlerEntity e : enemies) {
                if (!e.isAlive()) continue;
                float dx = e.x - player.x;
                float dy = Math.abs(e.y - player.y);
                boolean inFront = (player.state == BrawlerEntity.State.ULTI)
                        ? Math.abs(dx) <= reachX
                        : (dx * player.facing >= -18f && Math.abs(dx) <= reachX);
                if (inFront && dy <= reachY) {
                    int dmg = Math.round(player.profile.baseAttack * dmgMult * player.attackMultiplier);
                    float kb = (dx >= 0 ? 1f : -1f) * (player.state == BrawlerEntity.State.PUNCH ? 170f : 320f);
                    e.takeDamage(dmg, kb);
                    hitAny = true;

                    spawnSparks((player.x + e.x) * 0.5f, e.y - 115f,
                            player.state == BrawlerEntity.State.ULTI ? Color.rgb(255, 214, 0) : player.profile.accentColor,
                            player.state == BrawlerEntity.State.ULTI ? 16 : 9);
                    texts.add(new FloatingText("-" + dmg, e.x, e.y - 165f,
                            player.state == BrawlerEntity.State.ULTI ? Color.rgb(255, 214, 0) : Color.WHITE,
                            player.state == BrawlerEntity.State.ULTI ? 34f : 28f));

                    if (!e.isAlive()) {
                        progress.recordEnemyKill(e.isBoss);
                        int coinDrop = e.isBoss ? 120 : 30;
                        pickups.add(new PickupItem(false, e.x, e.y, coinDrop));
                        if (e.isBoss || random.nextFloat() < 0.30f) {
                            pickups.add(new PickupItem(true, e.x + 28f, e.y + 6f, 30));
                        }
                    }
                }
            }
            if (hitAny) {
                player.hitDelivered = true;
                comboCount++;
                comboTimer = 2.2f;
                progress.recordCombo(comboCount);

                if (player.state != BrawlerEntity.State.ULTI) {
                    player.addRage(16f + Math.min(8f, comboCount));
                }
                if (player.state == BrawlerEntity.State.ULTI) {
                    sound.playHeavyHit();
                    triggerShake(0.26f, 14f);
                } else {
                    sound.playPunch();
                    triggerShake(0.09f, 5f);
                }
            }
        }

        // Enemy attacks
        for (BrawlerEntity e : enemies) {
            if (!e.isAlive() || !e.isAttackActive()) continue;
            float dx = player.x - e.x;
            float dy = Math.abs(player.y - e.y);
            if (dx * e.facing >= -15f && Math.abs(dx) <= 105f && dy <= 48f) {
                e.hitDelivered = true;
                if (player.isInvincible()) {
                    texts.add(new FloatingText("DODGE!", player.x, player.y - 175f, Color.rgb(0, 229, 255), 26f));
                } else {
                    int dmg = Math.max(3, Math.round(e.profile.baseAttack * e.attackMultiplier));
                    player.takeDamage(dmg, (dx >= 0 ? 1f : -1f) * 165f);
                    comboCount = 0;
                    comboTimer = 0f;
                    sound.playKick();
                    triggerShake(0.11f, 7f);
                    spawnSparks(player.x, player.y - 115f, Color.rgb(255, 82, 82), 8);
                    texts.add(new FloatingText("-" + dmg, player.x, player.y - 170f, Color.rgb(255, 82, 82), 28f));
                }
            }
        }

        // Sparks & floating texts
        Iterator<Spark> sit = sparks.iterator();
        while (sit.hasNext()) {
            Spark s = sit.next();
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vy += 580f * dt;
            s.life -= dt;
            if (s.life <= 0f) sit.remove();
        }
        Iterator<FloatingText> tit = texts.iterator();
        while (tit.hasNext()) {
            FloatingText ft = tit.next();
            ft.y -= 70f * dt;
            ft.life -= dt;
            if (ft.life <= 0f) tit.remove();
        }

        // Check player defeat
        if (!player.isAlive() && player.deadAndDone) {
            sound.playKO();
            setScreen(Screen.GAME_OVER);
            return;
        }

        // Check wave clear
        if (aliveCount == 0 && enemies.isEmpty()) {
            if (waveDelayTimer <= 0f) {
                waveDelayTimer = 1.15f;
                if (currentWave < TOTAL_WAVES) {
                    showToast(Strings.t("DALGA " + currentWave + " TEMİZLENDİ!", "WAVE " + currentWave + " CLEARED!"));
                    if (currentWave == 3 && hostListener != null) {
                        hostListener.onSuggestReview();
                    }
                }
            } else {
                waveDelayTimer -= dt;
                if (waveDelayTimer <= 0f) {
                    if (currentWave >= TOTAL_WAVES) {
                        progress.unlockNextLevel(progress.getSelectedLevel());
                        progress.addCoins(150);
                        sound.playVictory();
                        setScreen(Screen.LEVEL_COMPLETE);
                        if (hostListener != null) hostListener.onSuggestReview();
                    } else {
                        currentWave++;
                        player.hp = Math.min(player.maxHp, player.hp + 15);
                        spawnWave(currentWave);
                    }
                }
            }
        }
    }

    private void updateEnemyAI(BrawlerEntity e) {
        if (e.isLocked()) return;
        float dx = player.x - e.x;
        float dy = player.y - e.y;
        e.facing = (dx >= 0f) ? 1 : -1;

        if (Math.abs(dx) <= 98f && Math.abs(dy) <= 40f) {
            e.setMove(0f, 0f);
            if (e.aiCooldown <= 0f) {
                if (e.isBoss && random.nextFloat() < 0.25f) {
                    e.startUlti();
                } else if (random.nextFloat() < 0.65f) {
                    e.startPunch();
                } else {
                    e.startKick();
                }
                e.aiCooldown = e.isBoss ? 0.85f : (1.15f + random.nextFloat() * 0.55f);
            }
        } else {
            float targetX = player.x - (dx >= 0 ? 85f : -85f);
            float mx = targetX - e.x;
            float my = player.y - e.y;
            float len = (float) Math.hypot(mx, my);
            if (len > 1f) e.setMove(mx / len, my / len);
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
                canvas.translate(
                        (random.nextFloat() * 2f - 1f) * shakeIntensity,
                        (random.nextFloat() * 2f - 1f) * shakeIntensity
                );
            }

            switch (screen) {
                case MAIN_MENU: drawMainMenu(canvas); break;
                case MAP: drawMapScreen(canvas); break;
                case CHARACTERS: drawCharactersScreen(canvas); break;
                case SHOP: drawShopScreen(canvas); break;
                case QUESTS: drawQuestsScreen(canvas); break;
                case SETTINGS: drawSettingsScreen(canvas); break;
                case PLAYING:
                case PAUSED:
                case LEVEL_COMPLETE:
                case GAME_OVER:
                    drawGameplayScene(canvas);
                    break;
            }

            canvas.restore();
        } finally {
            if (canvas != null) {
                try { holder.unlockCanvasAndPost(canvas); } catch (Throwable ignored) {}
            }
        }
    }

    private void drawMainMenu(Canvas canvas) {
        arenaRenderer.drawArena(canvas, viewW, viewH, 0, 0f);

        float scale = Math.min(viewW / 1280f, viewH / 720f);
        menuSopali.x = viewW * 0.37f;
        menuSopali.y = viewH * 0.78f;
        menuSopali.draw(canvas, scale * 1.05f);

        SpriteAtlas selectedAtlas = playableAtlases[progress.getSelectedCharacter()];
        if (selectedAtlas != null) {
            int fCount = Math.max(1, selectedAtlas.getFrameCount("idle"));
            int fIdx = ((int) (gameTime * 9f)) % fCount;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(115, 0, 0, 0));
            canvas.drawOval(viewW * 0.24f - 52f * scale, viewH * 0.87f - 10f * scale,
                    viewW * 0.24f + 52f * scale, viewH * 0.87f + 12f * scale, paint);
            selectedAtlas.drawFrame(canvas, "idle", fIdx, viewW * 0.24f, viewH * 0.87f,
                    235f * scale * 1.15f, 1, 255, false);
        } else {
            menuHero.x = viewW * 0.24f;
            menuHero.y = viewH * 0.87f;
            menuHero.draw(canvas, scale * 1.15f);
        }

        menuSerseri.x = viewW * 0.51f;
        menuSerseri.y = viewH * 0.89f;
        menuSerseri.draw(canvas, scale * 1.05f);

        drawOutlinedText(canvas, Strings.t("SOKAK", "STREET"), viewW * 0.36f, viewH * 0.29f, viewH * 0.155f,
                Color.rgb(255, 214, 0), Color.rgb(24, 18, 12), 10f);
        drawOutlinedText(canvas, Strings.t("DÖVÜŞÜ", "FIGHT"), viewW * 0.36f, viewH * 0.43f, viewH * 0.140f,
                Color.rgb(255, 136, 28), Color.rgb(24, 18, 12), 10f);
        drawOutlinedText(canvas, Strings.t("Sokak İntikamı", "Street Revenge"), viewW * 0.36f, viewH * 0.51f, viewH * 0.044f,
                Color.WHITE, Color.BLACK, 5f);

        drawGlossyPill(canvas, menuPlay, Strings.t("OYNA", "PLAY"), Color.rgb(67, 186, 82), Color.rgb(42, 138, 56));
        drawGlossyPill(canvas, menuMap, Strings.t("HARİTA", "MAP"), Color.rgb(66, 155, 245), Color.rgb(34, 108, 196));
        drawGlossyPill(canvas, menuChars, Strings.t("KARAKTERLER", "FIGHTERS"), Color.rgb(233, 64, 118), Color.rgb(176, 32, 82));
        drawGlossyPill(canvas, menuShop, Strings.t("MAĞAZA", "SHOP"), Color.rgb(255, 167, 38), Color.rgb(220, 118, 16));
        drawGlossyPill(canvas, menuSettings, Strings.t("AYARLAR", "SETTINGS"), Color.rgb(156, 106, 222), Color.rgb(112, 66, 178));

        drawGlossyPill(canvas, menuInvite, Strings.t("DAVET ET (+200 K)", "INVITE (+200 K)"),
                Color.rgb(0, 188, 212), Color.rgb(0, 131, 143));
        boolean hasNotif = progress.canClaimDailyReward() || progress.hasClaimableMission();
        drawGlossyPill(canvas, menuQuests,
                Strings.t(hasNotif ? "ÖDÜL & GÖREV ●" : "ÖDÜL & GÖREV", hasNotif ? "DAILY & QUESTS ●" : "DAILY & QUESTS"),
                hasNotif ? Color.rgb(255, 193, 7) : Color.rgb(84, 110, 122),
                hasNotif ? Color.rgb(230, 138, 0) : Color.rgb(55, 71, 79));

        if (toastTimer > 0f) {
            drawOutlinedText(canvas, toastText, viewW * 0.5f, viewH * 0.14f, viewH * 0.042f,
                    Color.rgb(0, 230, 118), Color.BLACK, 5f);
        }

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(viewH * 0.030f);
        paint.setColor(Color.argb(210, 255, 255, 255));
        canvas.drawText("v3.5.0", viewW - 18f, viewH - 14f, paint);
    }

    private void drawMapScreen(Canvas canvas) {
        arenaRenderer.drawWorldMap(canvas, viewW, viewH);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(120, 10, 12, 20));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawGlossyPill(canvas, btnBack, Strings.t("< GERİ", "< BACK"), Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, Strings.t("BÖLÜM HARİTASI", "STAGE MAP"), viewW * 0.5f, viewH * 0.11f, viewH * 0.068f,
                Color.rgb(255, 214, 0), Color.BLACK, 6f);

        for (int i = 0; i < ArenaRenderer.ARENA_COUNT; i++) {
            RectF r = gridCards[i];
            boolean unlocked = i <= progress.getUnlockedLevel();
            boolean selected = i == progress.getSelectedLevel();

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(unlocked ? Color.argb(225, 28, 36, 52) : Color.argb(190, 20, 20, 26));
            canvas.drawRoundRect(r, 16f, 16f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(selected ? 6f : 3f);
            paint.setColor(selected ? Color.rgb(255, 214, 0) : (unlocked ? Color.rgb(0, 229, 255) : Color.GRAY));
            canvas.drawRoundRect(r, 16f, 16f, paint);
            paint.setStyle(Paint.Style.FILL);

            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.030f);
            paint.setColor(unlocked ? Color.WHITE : Color.GRAY);
            canvas.drawText(Strings.getArenaName(i), r.centerX(), r.top + r.height() * 0.36f, paint);

            paint.setTextSize(viewH * 0.023f);
            paint.setColor(unlocked ? Color.rgb(255, 193, 7) : Color.DKGRAY);
            canvas.drawText("BOSS: " + FighterProfile.getBossForLevel(i).getName(), r.centerX(), r.top + r.height() * 0.58f, paint);

            paint.setTextSize(viewH * 0.024f);
            paint.setColor(unlocked ? Color.rgb(0, 230, 118) : Color.rgb(229, 57, 53));
            canvas.drawText(unlocked ? Strings.t("OYNAMAK İÇİN DOKUN", "TAP TO FIGHT") : Strings.t("KİLİTLİ", "LOCKED"),
                    r.centerX(), r.bottom - r.height() * 0.14f, paint);
        }
    }

    private void drawCharactersScreen(Canvas canvas) {
        arenaRenderer.drawArena(canvas, viewW, viewH, progress.getSelectedLevel(), 0f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(175, 10, 12, 22));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawGlossyPill(canvas, btnBack, Strings.t("< GERİ", "< BACK"), Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, Strings.t("KARAKTER SEÇİMİ", "SELECT FIGHTER"), viewW * 0.5f, viewH * 0.11f, viewH * 0.065f,
                Color.rgb(255, 214, 0), Color.BLACK, 6f);
        drawCoinBadge(canvas, viewW - viewW * 0.15f, viewH * 0.065f);

        int pageStart = charPage * 8;
        int pageEnd = Math.min(FighterProfile.PLAYABLE.length, pageStart + 8);
        for (int slot = 0; slot < (pageEnd - pageStart); slot++) {
            int i = pageStart + slot;
            FighterProfile f = FighterProfile.PLAYABLE[i];
            RectF r = gridCards[slot];
            boolean unlocked = progress.isCharUnlocked(f.id);
            boolean selected = progress.getSelectedCharacter() == f.id;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(selected ? Color.argb(235, 36, 52, 82) : Color.argb(215, 22, 26, 38));
            canvas.drawRoundRect(r, 16f, 16f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(selected ? 6f : 2.5f);
            paint.setColor(selected ? Color.rgb(255, 214, 0) : f.accentColor);
            canvas.drawRoundRect(r, 16f, 16f, paint);
            paint.setStyle(Paint.Style.FILL);

            SpriteAtlas atlas = playableAtlases[i];
            if (atlas != null) {
                int frames = Math.max(1, atlas.getFrameCount("idle"));
                int frame = ((int) ((gameTime + i * 0.25f) * 9f)) % frames;
                atlas.drawFrame(canvas, "idle", frame, r.left + r.width() * 0.27f, r.bottom - 14f,
                        r.height() * 0.90f, 1, unlocked ? 255 : 140, false);
            }

            float tx = r.left + r.width() * 0.50f;
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.026f);
            paint.setColor(f.accentColor);
            canvas.drawText(f.getName(), tx, r.top + r.height() * 0.24f, paint);

            paint.setFakeBoldText(false);
            paint.setTextSize(viewH * 0.018f);
            paint.setColor(Color.rgb(200, 210, 220));
            canvas.drawText(f.getTitle(), tx, r.top + r.height() * 0.40f, paint);

            paint.setTextSize(viewH * 0.019f);
            paint.setColor(Color.LTGRAY);
            canvas.drawText("HP: " + f.baseHp + "  ATK: " + f.baseAttack, tx, r.top + r.height() * 0.57f, paint);

            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.022f);
            if (selected) {
                paint.setColor(Color.rgb(0, 230, 118));
                canvas.drawText(Strings.t("SEÇİLİ ✓", "SELECTED ✓"), tx, r.bottom - r.height() * 0.14f, paint);
            } else if (unlocked) {
                paint.setColor(Color.WHITE);
                canvas.drawText(Strings.t("SEÇ", "SELECT"), tx, r.bottom - r.height() * 0.14f, paint);
            } else {
                paint.setColor(Color.rgb(255, 193, 7));
                canvas.drawText(Strings.t("AÇ (", "UNLOCK (") + f.unlockCost + " K)", tx, r.bottom - r.height() * 0.14f, paint);
            }
        }

        drawGlossyPill(canvas, btnCharPrev, "<", Color.rgb(66, 155, 245), Color.rgb(34, 108, 196));
        drawGlossyPill(canvas, btnCharNext, ">", Color.rgb(66, 155, 245), Color.rgb(34, 108, 196));
        drawOutlinedText(canvas, (charPage + 1) + " / 2", viewW * 0.5f, viewH * 0.822f, viewH * 0.042f,
                Color.WHITE, Color.BLACK, 5f);
    }

    private void drawShopScreen(Canvas canvas) {
        arenaRenderer.drawArena(canvas, viewW, viewH, progress.getSelectedLevel(), 0f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(180, 10, 12, 22));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawGlossyPill(canvas, btnBack, Strings.t("< GERİ", "< BACK"), Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, Strings.t("MAĞAZA & YÜKSELTME", "SHOP & UPGRADES"), viewW * 0.5f, viewH * 0.12f, viewH * 0.065f,
                Color.rgb(255, 193, 7), Color.BLACK, 6f);
        drawCoinBadge(canvas, viewW - viewW * 0.15f, viewH * 0.065f);

        drawUpgradeButton(canvas, subBtn1, Strings.t("SALDIRI GÜCÜ (+14%)", "ATTACK POWER (+14%)"), progress.getAtkLevel(), Color.rgb(229, 57, 53));
        drawUpgradeButton(canvas, subBtn2, Strings.t("MAKSİMUM CAN (+20)", "MAX HEALTH (+20)"), progress.getHpLevel(), Color.rgb(67, 160, 71));
        drawUpgradeButton(canvas, subBtn3, Strings.t("RAGE HIZI (+16%)", "RAGE CHARGE (+16%)"), progress.getRageLevel(), Color.rgb(0, 172, 193));

        boolean adReady = (hostListener != null && hostListener.isRewardedAdReady());
        drawGlossyPill(canvas, subBtn4,
                adReady ? Strings.t("REKLAM İZLE: +150 ALTIN", "WATCH AD: +150 COINS")
                        : Strings.t("ÖDÜLLÜ REKLAM YÜKLENİYOR...", "LOADING REWARDED AD..."),
                adReady ? Color.rgb(255, 196, 0) : Color.rgb(96, 108, 120),
                adReady ? Color.rgb(214, 148, 0) : Color.rgb(66, 76, 86));

        if (toastTimer > 0f) {
            drawOutlinedText(canvas, toastText, viewW * 0.5f, viewH * 0.70f, viewH * 0.045f,
                    Color.rgb(0, 230, 118), Color.BLACK, 5f);
        }
    }

    private void drawQuestsScreen(Canvas canvas) {
        arenaRenderer.drawArena(canvas, viewW, viewH, progress.getSelectedLevel(), 0f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(185, 10, 12, 22));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawGlossyPill(canvas, btnBack, Strings.t("< GERİ", "< BACK"), Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, Strings.t("GÜNLÜK ÖDÜL & GÖREVLER", "DAILY REWARD & QUESTS"), viewW * 0.5f, viewH * 0.12f, viewH * 0.062f,
                Color.rgb(255, 214, 0), Color.BLACK, 6f);
        drawCoinBadge(canvas, viewW - viewW * 0.15f, viewH * 0.065f);

        // Button 1: 7-day Daily Login Reward
        boolean dailyReady = progress.canClaimDailyReward();
        String dailyLbl = dailyReady
                ? Strings.t("GÜN " + (progress.getDailyDay() + 1) + " ÖDÜLÜ AL (+" + progress.getNextDailyRewardAmount() + " K)",
                        "CLAIM DAY " + (progress.getDailyDay() + 1) + " (+" + progress.getNextDailyRewardAmount() + " K)")
                : Strings.t("GÜNLÜK ÖDÜL ALINDI ✓", "DAILY REWARD CLAIMED ✓");
        drawGlossyPill(canvas, subBtn1, dailyLbl,
                dailyReady ? Color.rgb(255, 193, 7) : Color.rgb(74, 88, 102),
                dailyReady ? Color.rgb(220, 140, 0) : Color.rgb(46, 56, 66));

        // Button 2: Defeat 10 enemies (+100 K)
        boolean m1 = progress.getMissionKills() >= 10;
        String m1Lbl = m1
                ? Strings.t("10 DÜŞMAN YEN — AL (+100 K)", "DEFEAT 10 ENEMIES — CLAIM (+100 K)")
                : Strings.t("10 DÜŞMAN YEN (" + progress.getMissionKills() + "/10)", "DEFEAT 10 ENEMIES (" + progress.getMissionKills() + "/10)");
        drawGlossyPill(canvas, subBtn2, m1Lbl,
                m1 ? Color.rgb(67, 186, 82) : Color.rgb(55, 71, 79),
                m1 ? Color.rgb(42, 138, 56) : Color.rgb(38, 50, 56));

        // Button 3: Reach 5x Combo (+120 K)
        boolean m2 = progress.getMissionMaxCombo() >= 5;
        String m2Lbl = m2
                ? Strings.t("5x KOMBO YAP — AL (+120 K)", "5x COMBO — CLAIM (+120 K)")
                : Strings.t("5x KOMBO YAP (" + progress.getMissionMaxCombo() + "/5)", "REACH 5x COMBO (" + progress.getMissionMaxCombo() + "/5)");
        drawGlossyPill(canvas, subBtn3, m2Lbl,
                m2 ? Color.rgb(0, 188, 212) : Color.rgb(55, 71, 79),
                m2 ? Color.rgb(0, 131, 143) : Color.rgb(38, 50, 56));

        // Button 4: Defeat 1 Boss (+250 K)
        boolean m3 = progress.getMissionBossKills() >= 1;
        String m3Lbl = m3
                ? Strings.t("1 BOSS YEN — AL (+250 K)", "DEFEAT 1 BOSS — CLAIM (+250 K)")
                : Strings.t("1 BOSS YEN (" + progress.getMissionBossKills() + "/1)", "DEFEAT 1 BOSS (" + progress.getMissionBossKills() + "/1)");
        drawGlossyPill(canvas, subBtn4, m3Lbl,
                m3 ? Color.rgb(233, 64, 118) : Color.rgb(55, 71, 79),
                m3 ? Color.rgb(176, 32, 82) : Color.rgb(38, 50, 56));

        if (toastTimer > 0f) {
            drawOutlinedText(canvas, toastText, viewW * 0.5f, viewH * 0.70f, viewH * 0.045f,
                    Color.rgb(0, 230, 118), Color.BLACK, 5f);
        }
    }

    private void drawUpgradeButton(Canvas canvas, RectF r, String title, int lv, int color) {
        String label = (lv >= PlayerProgress.MAX_UPGRADE_LEVEL)
                ? title + " [MAX]"
                : title + "  LV " + lv + " (" + progress.getUpgradeCost(lv) + " K)";
        drawGlossyPill(canvas, r, label, color, Color.rgb(
                Math.max(0, Color.red(color) - 45),
                Math.max(0, Color.green(color) - 45),
                Math.max(0, Color.blue(color) - 45)));
    }

    private void drawSettingsScreen(Canvas canvas) {
        arenaRenderer.drawArena(canvas, viewW, viewH, 0, 0f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(180, 10, 12, 22));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawGlossyPill(canvas, btnBack, Strings.t("< GERİ", "< BACK"), Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, Strings.t("AYARLAR", "SETTINGS"), viewW * 0.5f, viewH * 0.14f, viewH * 0.070f,
                Color.rgb(186, 136, 255), Color.BLACK, 6f);

        drawGlossyPill(canvas, subBtn1,
                Strings.t(progress.isSoundEnabled() ? "SES EFEKTLERİ: AÇIK" : "SES EFEKTLERİ: KAPALI",
                        progress.isSoundEnabled() ? "SFX SOUND: ON" : "SFX SOUND: OFF"),
                Color.rgb(66, 155, 245), Color.rgb(34, 108, 196));
        drawGlossyPill(canvas, subBtn2,
                Strings.t(progress.isMusicEnabled() ? "MÜZİK: AÇIK" : "MÜZİK: KAPALI",
                        progress.isMusicEnabled() ? "MUSIC: ON" : "MUSIC: OFF"),
                Color.rgb(156, 106, 222), Color.rgb(112, 66, 178));
        drawGlossyPill(canvas, subBtn3,
                Strings.t("DİL: TÜRKÇE (TR)", "LANGUAGE: ENGLISH (EN)"),
                Color.rgb(0, 188, 212), Color.rgb(0, 131, 143));
        drawGlossyPill(canvas, subBtn4,
                Strings.t("PLAY STORE'DA DEĞERLENDİR ♥", "RATE ON PLAY STORE ♥"),
                Color.rgb(233, 64, 118), Color.rgb(176, 32, 82));

        boolean showGdpr = hostListener != null && hostListener.isAdPrivacyOptionsRequired();
        float rowY = subBtn3.bottom + viewH * 0.04f;
        float rowH = subBtn3.height() * 0.88f;
        if (showGdpr) {
            RectF privRect = new RectF(subBtn3.left, rowY, subBtn3.right, rowY + rowH);
            RectF gdprRect = new RectF(subBtn4.left, rowY, subBtn4.right, rowY + rowH);
            drawGlossyPill(canvas, privRect, Strings.t("GİZLİLİK POLİTİKASI", "PRIVACY POLICY"),
                    Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
            drawGlossyPill(canvas, gdprRect, Strings.t("REKLAM GİZLİLİĞİ (GDPR)", "AD PRIVACY (GDPR)"),
                    Color.rgb(96, 125, 139), Color.rgb(55, 71, 79));
        } else {
            RectF privRect = new RectF(viewW * 0.28f, rowY, viewW * 0.72f, rowY + rowH);
            drawGlossyPill(canvas, privRect, Strings.t("GİZLİLİK POLİTİKASI", "PRIVACY POLICY"),
                    Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        }
    }

    private void drawGameplayScene(Canvas canvas) {
        float camNorm = (player != null) ? ((player.x - viewW * 0.5f) / (viewW * 0.5f)) : 0f;
        arenaRenderer.drawArena(canvas, viewW, viewH, progress.getSelectedLevel(), camNorm);

        // Ground pickups (bouncing coins & health hearts)
        for (PickupItem item : pickups) {
            float bob = (float) Math.abs(Math.sin(gameTime * 6f + item.x * 0.02f)) * 10f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(110, 0, 0, 0));
            canvas.drawOval(item.x - 16f, item.y - 4f, item.x + 16f, item.y + 6f, paint);
            if (item.isHeart) {
                paint.setColor(Color.rgb(244, 67, 54));
                canvas.drawCircle(item.x, item.y - 20f - bob, 18f, paint);
                drawOutlinedText(canvas, "♥", item.x, item.y - 12f - bob, 26f, Color.WHITE, Color.rgb(140, 0, 0), 3f);
            } else {
                paint.setColor(Color.rgb(255, 214, 0));
                canvas.drawCircle(item.x, item.y - 20f - bob, 16f, paint);
                drawOutlinedText(canvas, "K", item.x, item.y - 12f - bob, 22f, Color.rgb(120, 72, 0), Color.BLACK, 2f);
            }
        }

        // Y-depth sorted fighters
        drawOrder.clear();
        if (player != null) drawOrder.add(player);
        drawOrder.addAll(enemies);
        Collections.sort(drawOrder, (a, b) -> Float.compare(a.y, b.y));

        float scale = Math.min(viewW / 1280f, viewH / 720f);
        for (BrawlerEntity entity : drawOrder) {
            entity.draw(canvas, scale);
        }

        // ULTI shockwave ring
        if (shockwaveAlpha > 0f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(14f * shockwaveAlpha);
            paint.setColor(Color.argb((int) (220 * shockwaveAlpha), 255, 214, 0));
            canvas.drawCircle(shockwaveX, shockwaveY, shockwaveRadius, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        // Hit sparks
        for (Spark s : sparks) {
            int a = Math.max(0, Math.min(255, (int) ((s.life / s.maxLife) * 255f)));
            paint.setColor(Color.argb(a, Color.red(s.color), Color.green(s.color), Color.blue(s.color)));
            canvas.drawCircle(s.x, s.y, s.size * (s.life / s.maxLife), paint);
        }

        // Floating damage & pickup texts
        for (FloatingText ft : texts) {
            int alpha = Math.max(0, Math.min(255, (int) ((ft.life / ft.maxLife) * 255f)));
            drawOutlinedText(canvas, ft.text, ft.x, ft.y, ft.size,
                    Color.argb(alpha, Color.red(ft.color), Color.green(ft.color), Color.blue(ft.color)),
                    Color.argb(alpha, 0, 0, 0), 4f);
        }

        // ULTI screen flash
        if (ultiFlashTimer > 0f) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb((int) (130 * (ultiFlashTimer / 0.25f)), 255, 224, 130));
            canvas.drawRect(0, 0, viewW, viewH, paint);
        }

        drawGameplayHud(canvas);
        if (screen == Screen.PLAYING) {
            drawGameplayControls(canvas);
        }

        if (toastTimer > 0f) {
            drawOutlinedText(canvas, toastText, viewW * 0.5f, viewH * 0.24f, viewH * 0.055f,
                    Color.rgb(255, 214, 0), Color.BLACK, 6f);
        }

        if (screen == Screen.PAUSED || screen == Screen.LEVEL_COMPLETE || screen == Screen.GAME_OVER) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(180, 8, 10, 18));
            canvas.drawRect(0, 0, viewW, viewH, paint);

            String title = (screen == Screen.PAUSED) ? Strings.t("DURAKLATILDI", "PAUSED")
                    : (screen == Screen.LEVEL_COMPLETE ? Strings.t("BÖLÜM TAMAMLANDI!", "STAGE CLEARED!") : Strings.t("OYUN BİTTİ", "GAME OVER"));
            int tColor = (screen == Screen.LEVEL_COMPLETE) ? Color.rgb(0, 230, 118)
                    : (screen == Screen.GAME_OVER ? Color.rgb(255, 82, 82) : Color.rgb(255, 214, 0));
            drawOutlinedText(canvas, title, viewW * 0.5f, viewH * 0.21f, viewH * 0.078f, tColor, Color.BLACK, 7f);

            String primary = (screen == Screen.PAUSED) ? Strings.t("DEVAM ET", "RESUME")
                    : (screen == Screen.LEVEL_COMPLETE ? Strings.t("SONRAKİ BÖLÜM >", "NEXT STAGE >") : Strings.t("TEKRAR DENE", "RETRY"));
            drawGlossyPill(canvas, subBtn1, primary, Color.rgb(67, 186, 82), Color.rgb(42, 138, 56));
            drawGlossyPill(canvas, subBtn2, Strings.t("MAĞAZA", "SHOP"), Color.rgb(255, 167, 38), Color.rgb(220, 118, 16));
            drawGlossyPill(canvas, subBtn3, Strings.t("ANA MENÜ", "MAIN MENU"), Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
            boolean adReady = (hostListener != null && hostListener.isRewardedAdReady());
            drawGlossyPill(canvas, subBtn4,
                    adReady ? Strings.t("REKLAM İZLE: +150 ALTIN", "WATCH AD: +150 COINS")
                            : Strings.t("ÖDÜLLÜ REKLAM YÜKLENİYOR...", "LOADING REWARDED AD..."),
                    adReady ? Color.rgb(255, 196, 0) : Color.rgb(96, 108, 120),
                    adReady ? Color.rgb(214, 148, 0) : Color.rgb(66, 76, 86));
        }
    }

    private void drawGameplayHud(Canvas canvas) {
        if (player == null) return;
        float pRad = viewH * 0.068f;
        float px = viewW * 0.055f;
        float py = viewH * 0.11f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(42, 34, 28));
        canvas.drawCircle(px, py, pRad + 5f, paint);
        if (player.atlas != null) {
            player.atlas.drawPortraitCircle(canvas, px, py, pRad);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5f);
        paint.setColor(Color.rgb(24, 18, 14));
        canvas.drawCircle(px, py, pRad + 2f, paint);
        paint.setStyle(Paint.Style.FILL);

        float bx = px + pRad + 14f;
        drawOutlinedTextLeft(canvas, player.profile.getName(), bx, viewH * 0.065f, viewH * 0.036f, Color.WHITE, Color.BLACK, 4f);

        float hpW = viewW * 0.28f;
        float hpH = viewH * 0.048f;
        float hpY = viewH * 0.078f;
        float hpPct = Math.max(0f, Math.min(1f, player.hp / (float) player.maxHp));
        paint.setColor(Color.rgb(26, 30, 38));
        canvas.drawRoundRect(bx, hpY, bx + hpW, hpY + hpH, hpH * 0.5f, hpH * 0.5f, paint);
        paint.setColor(Color.rgb(74, 222, 82));
        canvas.drawRoundRect(bx, hpY, bx + hpW * hpPct, hpY + hpH, hpH * 0.5f, hpH * 0.5f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4f);
        paint.setColor(Color.BLACK);
        canvas.drawRoundRect(bx, hpY, bx + hpW, hpY + hpH, hpH * 0.5f, hpH * 0.5f, paint);
        paint.setStyle(Paint.Style.FILL);
        drawOutlinedTextLeft(canvas, player.hp + " / " + player.maxHp, bx + 12f, hpY + hpH * 0.74f, viewH * 0.030f, Color.WHITE, Color.BLACK, 3f);

        float rW = viewW * 0.22f;
        float rH = viewH * 0.030f;
        float rY = hpY + hpH + 8f;
        float rPct = Math.max(0f, Math.min(1f, player.rage / 100f));
        paint.setColor(Color.rgb(38, 42, 54));
        canvas.drawRoundRect(bx, rY, bx + rW, rY + rH, rH * 0.5f, rH * 0.5f, paint);
        paint.setColor(rPct >= 1f ? Color.rgb(255, 214, 0) : Color.rgb(255, 112, 67));
        canvas.drawRoundRect(bx, rY, bx + rW * rPct, rY + rH, rH * 0.5f, rH * 0.5f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.BLACK);
        canvas.drawRoundRect(bx, rY, bx + rW, rY + rH, rH * 0.5f, rH * 0.5f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(viewH * 0.021f);
        paint.setColor(Color.WHITE);
        canvas.drawText("RAGE", bx + rW * 0.5f, rY + rH * 0.76f, paint);

        // Live Combo Badge below portrait
        if (comboCount >= 2) {
            drawOutlinedTextLeft(canvas, comboCount + "x COMBO!", viewW * 0.04f, viewH * 0.24f, viewH * 0.052f,
                    Color.rgb(255, 214, 0), Color.BLACK, 5f);
        }

        // Top-center WAVE pill
        float wW = viewW * 0.165f;
        float wH = viewH * 0.062f;
        float wx = viewW * 0.5f - wW * 0.5f;
        float wy = viewH * 0.035f;
        paint.setColor(Color.argb(205, 24, 24, 30));
        canvas.drawRoundRect(wx, wy, wx + wW, wy + wH, wH * 0.5f, wH * 0.5f, paint);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(viewH * 0.036f);
        paint.setColor(Color.rgb(255, 214, 0));
        canvas.drawText("WAVE " + currentWave + "/" + TOTAL_WAVES, viewW * 0.5f, wy + wH * 0.70f, paint);

        // Pause + Coin badge
        paint.setColor(Color.argb(215, 42, 46, 56));
        canvas.drawOval(btnPause, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.BLACK);
        canvas.drawOval(btnPause, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(btnPause.height() * 0.48f);
        paint.setColor(Color.WHITE);
        canvas.drawText("||", btnPause.centerX(), btnPause.centerY() + btnPause.height() * 0.16f, paint);

        drawCoinBadge(canvas, viewW * 0.92f, viewH * 0.065f);
    }

    private void drawCoinBadge(Canvas canvas, float cx, float cy) {
        float w = viewW * 0.135f;
        float h = viewH * 0.058f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(210, 26, 26, 32));
        canvas.drawRoundRect(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f, h * 0.5f, h * 0.5f, paint);

        float cr = h * 0.42f;
        float coinX = cx - w * 0.5f + cr + 6f;
        paint.setColor(Color.rgb(255, 214, 0));
        canvas.drawCircle(coinX, cy, cr, paint);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(cr * 1.25f);
        paint.setColor(Color.rgb(120, 72, 0));
        canvas.drawText("K", coinX, cy + cr * 0.42f, paint);

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(h * 0.62f);
        paint.setColor(Color.rgb(255, 214, 0));
        canvas.drawText(String.valueOf(progress.getCoins()), cx + w * 0.5f - 14f, cy + h * 0.22f, paint);
    }

    private void drawGameplayControls(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(72, 235, 235, 240));
        canvas.drawCircle(joyCenterX, joyCenterY, joyRadius, paint);
        paint.setColor(Color.argb(155, 255, 255, 255));
        canvas.drawCircle(joyThumbX, joyThumbY, joyRadius * 0.36f, paint);

        drawActionCircle(canvas, btnHit, "HIT", Color.rgb(232, 114, 38));
        drawActionCircle(canvas, btnKick, "KICK", Color.rgb(68, 126, 198));
        boolean ultiReady = (player != null && player.rage >= 100f);
        drawActionCircle(canvas, btnUlti, "ULTI", ultiReady ? Color.rgb(255, 193, 7) : Color.argb(165, 86, 92, 102));
        boolean dashReady = (player != null && player.dashCooldown <= 0f);
        drawActionCircle(canvas, btnDash, "DASH", dashReady ? Color.rgb(0, 172, 193) : Color.argb(140, 70, 82, 92));
    }

    private void drawActionCircle(Canvas canvas, RectF r, String label, int bgColor) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(bgColor);
        canvas.drawOval(r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5f);
        paint.setColor(Color.rgb(24, 24, 28));
        canvas.drawOval(r, paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(r.height() * 0.26f);
        paint.setColor(Color.WHITE);
        canvas.drawText(label, r.centerX(), r.centerY() + r.height() * 0.09f, paint);
    }

    private void drawGlossyPill(Canvas canvas, RectF r, String text, int topColor, int botColor) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(r.left, r.top, r.left, r.bottom, topColor, botColor, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(r, 18f, 18f, paint);
        paint.setShader(null);

        paint.setColor(Color.argb(65, 255, 255, 255));
        canvas.drawRoundRect(r.left + 6f, r.top + 4f, r.right - 6f, r.centerY(), 12f, 12f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4.5f);
        paint.setColor(Color.rgb(20, 20, 26));
        canvas.drawRoundRect(r, 18f, 18f, paint);
        paint.setStyle(Paint.Style.FILL);

        drawOutlinedText(canvas, text, r.centerX(), r.centerY() + r.height() * 0.16f,
                Math.min(r.height() * 0.44f, viewH * 0.038f), Color.WHITE, Color.rgb(20, 20, 26), 4f);
    }

    private void drawOutlinedText(Canvas canvas, String text, float x, float y, float size, int fill, int stroke, float sw) {
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(size);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(sw);
        paint.setColor(stroke);
        canvas.drawText(text, x, y, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        canvas.drawText(text, x, y, paint);
    }

    private void drawOutlinedTextLeft(Canvas canvas, String text, float x, float y, float size, int fill, int stroke, float sw) {
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        paint.setTextSize(size);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(sw);
        paint.setColor(stroke);
        canvas.drawText(text, x, y, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        canvas.drawText(text, x, y, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int idx = event.getActionIndex();
        int pointerId = event.getPointerId(idx);
        float tx = event.getX(idx);
        float ty = event.getY(idx);

        if (screen == Screen.PLAYING) {
            handleGameplayTouch(event, action, pointerId, tx, ty);
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            handleMenuTap(tx, ty);
        }
        return true;
    }

    private void handleGameplayTouch(MotionEvent event, int action, int pointerId, float tx, float ty) {
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (btnPause.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.PAUSED);
                return;
            }
            if (btnHit.contains(tx, ty)) {
                if (player.startPunch()) sound.playPunch();
                return;
            }
            if (btnKick.contains(tx, ty)) {
                if (player.startKick()) sound.playKick();
                return;
            }
            if (btnDash.contains(tx, ty)) {
                if (player.startDash()) {
                    sound.playDash();
                    spawnSparks(player.x, player.y - 40f, Color.rgb(0, 229, 255), 8);
                }
                return;
            }
            if (btnUlti.contains(tx, ty)) {
                if (player.startUlti()) {
                    sound.playSpecial();
                    ultiFlashTimer = 0.25f;
                    shockwaveX = player.x;
                    shockwaveY = player.y - 100f;
                    shockwaveRadius = 20f;
                    shockwaveAlpha = 1.0f;
                    triggerShake(0.24f, 12f);
                }
                return;
            }
            if (joyPointerId == -1 && tx < viewW * 0.45f) {
                joyPointerId = pointerId;
                updateJoystick(tx, ty);
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (joyPointerId != -1) {
                int pIdx = event.findPointerIndex(joyPointerId);
                if (pIdx >= 0) updateJoystick(event.getX(pIdx), event.getY(pIdx));
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
            if (pointerId == joyPointerId || action == MotionEvent.ACTION_CANCEL) {
                resetJoystick();
            }
        }
    }

    private void updateJoystick(float tx, float ty) {
        float dx = tx - joyCenterX;
        float dy = ty - joyCenterY;
        float dist = (float) Math.hypot(dx, dy);
        if (dist > joyRadius) {
            dx = (dx / dist) * joyRadius;
            dy = (dy / dist) * joyRadius;
        }
        joyThumbX = joyCenterX + dx;
        joyThumbY = joyCenterY + dy;
        joyDirX = dx / joyRadius;
        joyDirY = dy / joyRadius;
    }

    private void handleMenuTap(float tx, float ty) {
        if (screen == Screen.MAIN_MENU) {
            if (menuPlay.contains(tx, ty)) {
                sound.playUiClick();
                startLevel(progress.getSelectedLevel());
            } else if (menuMap.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAP);
            } else if (menuChars.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.CHARACTERS);
            } else if (menuShop.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.SHOP);
            } else if (menuSettings.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.SETTINGS);
            } else if (menuInvite.contains(tx, ty)) {
                sound.playUiClick();
                if (hostListener != null) hostListener.onInviteFriendsClick(progress, progress.getUnlockedLevel());
            } else if (menuQuests.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.QUESTS);
            }
        } else if (screen == Screen.MAP) {
            if (btnBack.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
                return;
            }
            for (int i = 0; i < ArenaRenderer.ARENA_COUNT; i++) {
                if (gridCards[i].contains(tx, ty) && i <= progress.getUnlockedLevel()) {
                    sound.playUiClick();
                    startLevel(i);
                    return;
                }
            }
        } else if (screen == Screen.CHARACTERS) {
            if (btnBack.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
                return;
            }
            if (btnCharPrev.contains(tx, ty)) {
                sound.playUiClick();
                charPage = (charPage == 0) ? 1 : 0;
                return;
            }
            if (btnCharNext.contains(tx, ty)) {
                sound.playUiClick();
                charPage = (charPage == 1) ? 0 : 1;
                return;
            }
            int pageStart = charPage * 8;
            int pageEnd = Math.min(FighterProfile.PLAYABLE.length, pageStart + 8);
            for (int slot = 0; slot < (pageEnd - pageStart); slot++) {
                int i = pageStart + slot;
                if (gridCards[slot].contains(tx, ty)) {
                    sound.playUiClick();
                    if (progress.isCharUnlocked(i)) {
                        progress.setSelectedCharacter(i);
                    } else if (progress.unlockChar(i)) {
                        sound.playVictory();
                    }
                    return;
                }
            }
        } else if (screen == Screen.SHOP) {
            if (btnBack.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
            } else if (subBtn1.contains(tx, ty)) {
                if (progress.upgradeAtk()) sound.playVictory(); else sound.playUiClick();
            } else if (subBtn2.contains(tx, ty)) {
                if (progress.upgradeHp()) sound.playVictory(); else sound.playUiClick();
            } else if (subBtn3.contains(tx, ty)) {
                if (progress.upgradeRage()) sound.playVictory(); else sound.playUiClick();
            } else if (subBtn4.contains(tx, ty)) {
                sound.playUiClick();
                if (hostListener != null) hostListener.onRequestRewardedAd();
            }
        } else if (screen == Screen.QUESTS) {
            if (btnBack.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
            } else if (subBtn1.contains(tx, ty)) {
                int amt = progress.claimDailyReward();
                if (amt > 0) {
                    sound.playVictory();
                    showToast(Strings.t("GÜNLÜK ÖDÜL: +" + amt + " ALTIN!", "DAILY REWARD: +" + amt + " COINS!"));
                } else {
                    sound.playUiClick();
                }
            } else if (subBtn2.contains(tx, ty)) {
                if (progress.claimKillsMission()) {
                    sound.playVictory();
                    showToast("+100 K!");
                } else sound.playUiClick();
            } else if (subBtn3.contains(tx, ty)) {
                if (progress.claimComboMission()) {
                    sound.playVictory();
                    showToast("+120 K!");
                } else sound.playUiClick();
            } else if (subBtn4.contains(tx, ty)) {
                if (progress.claimBossMission()) {
                    sound.playVictory();
                    showToast("+250 K!");
                } else sound.playUiClick();
            }
        } else if (screen == Screen.SETTINGS) {
            if (btnBack.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
            } else if (subBtn1.contains(tx, ty)) {
                progress.toggleSound();
                sound.setEnabled(progress.isSoundEnabled());
                sound.playUiClick();
            } else if (subBtn2.contains(tx, ty)) {
                progress.toggleMusic();
                sound.setMusicEnabled(progress.isMusicEnabled());
                sound.playUiClick();
            } else if (subBtn3.contains(tx, ty)) {
                progress.toggleLanguage();
                sound.playUiClick();
            } else if (subBtn4.contains(tx, ty)) {
                sound.playUiClick();
                if (hostListener != null) hostListener.onManualReviewClick();
            } else {
                boolean showGdpr = hostListener != null && hostListener.isAdPrivacyOptionsRequired();
                float rowY = subBtn3.bottom + viewH * 0.04f;
                float rowH = subBtn3.height() * 0.88f;
                if (showGdpr) {
                    RectF privRect = new RectF(subBtn3.left, rowY, subBtn3.right, rowY + rowH);
                    RectF gdprRect = new RectF(subBtn4.left, rowY, subBtn4.right, rowY + rowH);
                    if (privRect.contains(tx, ty)) {
                        sound.playUiClick();
                        if (hostListener != null) hostListener.onOpenPrivacyPolicy();
                    } else if (gdprRect.contains(tx, ty)) {
                        sound.playUiClick();
                        if (hostListener != null) hostListener.onOpenAdPrivacyOptions();
                    }
                } else {
                    RectF privRect = new RectF(viewW * 0.28f, rowY, viewW * 0.72f, rowY + rowH);
                    if (privRect.contains(tx, ty)) {
                        sound.playUiClick();
                        if (hostListener != null) hostListener.onOpenPrivacyPolicy();
                    }
                }
            }
        } else if (screen == Screen.PAUSED || screen == Screen.LEVEL_COMPLETE || screen == Screen.GAME_OVER) {
            if (subBtn1.contains(tx, ty)) {
                sound.playUiClick();
                if (screen == Screen.PAUSED) {
                    setScreen(Screen.PLAYING);
                } else if (screen == Screen.LEVEL_COMPLETE) {
                    startLevel((progress.getSelectedLevel() + 1) % ArenaRenderer.ARENA_COUNT);
                } else {
                    startLevel(progress.getSelectedLevel());
                }
            } else if (subBtn2.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.SHOP);
            } else if (subBtn3.contains(tx, ty)) {
                sound.playUiClick();
                setScreen(Screen.MAIN_MENU);
            } else if (subBtn4.contains(tx, ty)) {
                sound.playUiClick();
                if (hostListener != null) hostListener.onRequestRewardedAd();
            }
        }
    }
}
