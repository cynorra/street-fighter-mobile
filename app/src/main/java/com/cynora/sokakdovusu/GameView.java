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

    private BrawlerEntity player;
    private final List<BrawlerEntity> enemies = new ArrayList<>();
    private final List<BrawlerEntity> drawOrder = new ArrayList<>();
    private final List<FloatingText> texts = new ArrayList<>();

    // Animated menu cast (matches original menu scene!)
    private final BrawlerEntity menuCemo;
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
    private final RectF btnPause = new RectF();

    // Main menu buttons (exact right-column glossy pills from original!)
    private final RectF menuPlay = new RectF();
    private final RectF menuMap = new RectF();
    private final RectF menuShop = new RectF();
    private final RectF menuChars = new RectF();
    private final RectF menuSettings = new RectF();
    private final RectF menuInvite = new RectF();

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

        menuCemo = new BrawlerEntity(context, FighterProfile.PLAYABLE[0], true, false, 0, 0, 1, 1f, 0, 1f);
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
        showToast("ÖDÜL KAZANILDI: +" + bonus + " ALTIN!");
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
        stopLoop();
    }

    public void resumeGame() {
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

        // Analog joystick (bottom-left, matching original screenshot)
        joyRadius = viewH * 0.135f;
        joyCenterX = viewW * 0.135f;
        joyCenterY = viewH * 0.785f;
        joyThumbX = joyCenterX;
        joyThumbY = joyCenterY;

        // Combat buttons (exact positions from original screenshot!)
        float hitSize = viewH * 0.21f;
        float kickSize = viewH * 0.145f;
        float ultiSize = viewH * 0.155f;
        btnHit.set(viewW * 0.86f - hitSize * 0.5f, viewH * 0.76f - hitSize * 0.5f,
                viewW * 0.86f + hitSize * 0.5f, viewH * 0.76f + hitSize * 0.5f);
        btnKick.set(viewW * 0.755f - kickSize * 0.5f, viewH * 0.865f - kickSize * 0.5f,
                viewW * 0.755f + kickSize * 0.5f, viewH * 0.865f + kickSize * 0.5f);
        btnUlti.set(viewW * 0.92f - ultiSize * 0.5f, viewH * 0.59f - ultiSize * 0.5f,
                viewW * 0.92f + ultiSize * 0.5f, viewH * 0.59f + ultiSize * 0.5f);

        float pSize = viewH * 0.072f;
        btnPause.set(viewW * 0.81f - pSize * 0.5f, viewH * 0.065f - pSize * 0.5f,
                viewW * 0.81f + pSize * 0.5f, viewH * 0.065f + pSize * 0.5f);

        // Main menu right-side glossy pill buttons (matching original screenshot!)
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
        menuInvite.set(pad, pad, pad + viewW * 0.22f, pad + viewH * 0.088f);

        // Sub-screen back & action buttons
        btnBack.set(pad, pad, pad + viewW * 0.13f, pad + viewH * 0.085f);

        float sw = viewW * 0.38f;
        float sh = viewH * 0.115f;
        float cx = viewW * 0.5f;
        float sy = viewH * 0.30f;
        float sgap = viewH * 0.03f;
        subBtn1.set(cx - sw - pad, sy, cx - pad, sy + sh);
        subBtn2.set(cx + pad, sy, cx + sw + pad, sy + sh);
        subBtn3.set(cx - sw - pad, sy + sh + sgap, cx - pad, sy + sh * 2 + sgap);
        subBtn4.set(cx + pad, sy + sh + sgap, cx + sw + pad, sy + sh * 2 + sgap);

        // 4x2 grid for Map (8 levels) & Characters (8 per page, 2 pages = 12 fighters)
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
        enemies.clear();
        texts.clear();
        joyPointerId = -1;
        joyDirX = 0f;
        joyDirY = 0f;
        joyThumbX = joyCenterX;
        joyThumbY = joyCenterY;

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
        float diffMult = 0.85f + level * 0.15f + (wave - 1) * 0.06f;

        if (wave == TOTAL_WAVES) {
            // Final wave: Boss + 2 guards
            FighterProfile bossProf = FighterProfile.getBossForLevel(level);
            enemies.add(new BrawlerEntity(
                    getContext(), bossProf, false, true,
                    viewW * 0.88f, (streetTopY + streetBottomY) * 0.5f, -1,
                    diffMult, level * 25, 1f));
            enemies.add(new BrawlerEntity(
                    getContext(), FighterProfile.ENEMY_SOPALI, false, false,
                    viewW * 0.94f, streetTopY + 35f, -1, diffMult * 0.9f, level * 8, 1f));
            showToast("BOSS GELDİ: " + bossProf.name + "!");
        } else {
            int count = Math.min(4, 2 + (wave / 3));
            for (int i = 0; i < count; i++) {
                boolean fromLeft = (i % 2 == 1 && wave >= 3);
                float sx = fromLeft ? (viewW * 0.05f - i * 24f) : (viewW * 0.90f + i * 38f);
                float sy = streetTopY + 25f + random.nextFloat() * Math.max(20f, streetBottomY - streetTopY - 45f);
                FighterProfile ep = (i % 2 == 0) ? FighterProfile.ENEMY_SERSERI : FighterProfile.ENEMY_SOPALI;
                enemies.add(new BrawlerEntity(
                        getContext(), ep, false, false,
                        sx, sy, fromLeft ? 1 : -1, diffMult, level * 10 + wave * 4, 1f));
            }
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

        if (screen == Screen.MAIN_MENU) {
            menuCemo.animTime = gameTime;
            menuSopali.animTime = gameTime + 0.3f;
            menuSerseri.animTime = gameTime + 0.6f;
            return;
        }
        if (screen != Screen.PLAYING || player == null) return;

        // Player movement from analog joystick
        player.setMove(joyDirX, joyDirY);
        player.update(dt, viewW * 0.06f, viewW * 0.94f, streetTopY, streetBottomY);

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
            if (e.deadAndDone) {
                eit.remove();
            }
        }

        // Player attack hits enemies
        if (player.isAttackActive()) {
            boolean hitAny = false;
            float reachX = (player.state == BrawlerEntity.State.ULTI) ? 210f
                    : (player.state == BrawlerEntity.State.KICK ? 130f : 112f);
            float reachY = (player.state == BrawlerEntity.State.ULTI) ? 115f : 56f;
            float dmgMult = (player.state == BrawlerEntity.State.ULTI) ? 2.4f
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
                    float kb = (dx >= 0 ? 1f : -1f) * (player.state == BrawlerEntity.State.PUNCH ? 170f : 310f);
                    e.takeDamage(dmg, kb);
                    hitAny = true;
                    texts.add(new FloatingText("-" + dmg, e.x, e.y - 165f,
                            player.state == BrawlerEntity.State.ULTI ? Color.rgb(255, 214, 0) : Color.WHITE,
                            player.state == BrawlerEntity.State.ULTI ? 34f : 28f));

                    if (!e.isAlive()) {
                        int reward = e.isBoss ? 120 : 25;
                        progress.addCoins(reward);
                        sound.playCoin();
                        texts.add(new FloatingText("+" + reward + " K", e.x, e.y - 205f, Color.rgb(255, 214, 0), 28f));
                    }
                }
            }
            if (hitAny) {
                player.hitDelivered = true;
                if (player.state != BrawlerEntity.State.ULTI) {
                    player.addRage(16f);
                }
                if (player.state == BrawlerEntity.State.ULTI) {
                    sound.playHeavyHit();
                    triggerShake(0.24f, 13f);
                } else {
                    sound.playPunch();
                    triggerShake(0.09f, 5f);
                }
            }
        }

        // Enemy attacks hit player
        for (BrawlerEntity e : enemies) {
            if (!e.isAlive() || !e.isAttackActive()) continue;
            float dx = player.x - e.x;
            float dy = Math.abs(player.y - e.y);
            if (dx * e.facing >= -15f && Math.abs(dx) <= 105f && dy <= 48f) {
                e.hitDelivered = true;
                int dmg = Math.max(3, Math.round(e.profile.baseAttack * e.attackMultiplier));
                player.takeDamage(dmg, (dx >= 0 ? 1f : -1f) * 165f);
                sound.playKick();
                triggerShake(0.11f, 7f);
                texts.add(new FloatingText("-" + dmg, player.x, player.y - 170f, Color.rgb(255, 82, 82), 28f));
            }
        }

        // Floating combat text updates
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
                    showToast("DALGA " + currentWave + " TEMİZLENDİ!");
                    // Gently prompt Play Store review after wave 3 if not asked yet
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
                        if (hostListener != null) {
                            hostListener.onSuggestReview();
                        }
                    } else {
                        currentWave++;
                        // Small health recovery between waves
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
            if (len > 1f) {
                e.setMove(mx / len, my / len);
            }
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
                case MAIN_MENU:
                    drawMainMenu(canvas);
                    break;
                case MAP:
                    drawMapScreen(canvas);
                    break;
                case CHARACTERS:
                    drawCharactersScreen(canvas);
                    break;
                case SHOP:
                    drawShopScreen(canvas);
                    break;
                case SETTINGS:
                    drawSettingsScreen(canvas);
                    break;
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
                try {
                    holder.unlockCanvasAndPost(canvas);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void drawMainMenu(Canvas canvas) {
        arenaRenderer.drawArena(canvas, viewW, viewH, 0, 0f);

        float scale = Math.min(viewW / 1280f, viewH / 720f);
        // Animated original street cast on the left (reflects player's selected character!)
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
            menuCemo.x = viewW * 0.24f;
            menuCemo.y = viewH * 0.87f;
            menuCemo.draw(canvas, scale * 1.15f);
        }

        menuSerseri.x = viewW * 0.51f;
        menuSerseri.y = viewH * 0.89f;
        menuSerseri.draw(canvas, scale * 1.05f);

        // Bold yellow/orange outlined title matching original layout
        drawOutlinedText(canvas, "SOKAK", viewW * 0.36f, viewH * 0.29f, viewH * 0.155f,
                Color.rgb(255, 214, 0), Color.rgb(24, 18, 12), 10f);
        drawOutlinedText(canvas, "DÖVÜŞÜ", viewW * 0.36f, viewH * 0.43f, viewH * 0.140f,
                Color.rgb(255, 136, 28), Color.rgb(24, 18, 12), 10f);
        String subtitle = FighterProfile.isTurkish() ? "Sokak İntikamı" : "Street Revenge";
        drawOutlinedText(canvas, subtitle, viewW * 0.36f, viewH * 0.51f, viewH * 0.044f,
                Color.WHITE, Color.BLACK, 5f);

        // Glossy right-hand menu buttons + top-left viral Invite button
        drawGlossyPill(canvas, menuPlay, "PLAY", Color.rgb(67, 186, 82), Color.rgb(42, 138, 56));
        drawGlossyPill(canvas, menuMap, "MAP", Color.rgb(66, 155, 245), Color.rgb(34, 108, 196));
        drawGlossyPill(canvas, menuChars, "CHARACTERS", Color.rgb(233, 64, 118), Color.rgb(176, 32, 82));
        drawGlossyPill(canvas, menuShop, "SHOP", Color.rgb(255, 167, 38), Color.rgb(220, 118, 16));
        drawGlossyPill(canvas, menuSettings, "SETTINGS", Color.rgb(156, 106, 222), Color.rgb(112, 66, 178));
        drawGlossyPill(canvas, menuInvite, "DAVET ET (+200 K)", Color.rgb(0, 188, 212), Color.rgb(0, 131, 143));

        if (toastTimer > 0f) {
            drawOutlinedText(canvas, toastText, viewW * 0.5f, viewH * 0.12f, viewH * 0.044f,
                    Color.rgb(0, 230, 118), Color.BLACK, 5f);
        }

        // Version badge bottom-right
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(viewH * 0.030f);
        paint.setColor(Color.argb(210, 255, 255, 255));
        canvas.drawText("v2.6.0", viewW - 18f, viewH - 14f, paint);
    }

    private void drawMapScreen(Canvas canvas) {
        arenaRenderer.drawWorldMap(canvas, viewW, viewH);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(120, 10, 12, 20));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawGlossyPill(canvas, btnBack, "< GERİ", Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, "BÖLÜM HARİTASI", viewW * 0.5f, viewH * 0.11f, viewH * 0.068f,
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
            paint.setTextSize(viewH * 0.032f);
            paint.setColor(unlocked ? Color.WHITE : Color.GRAY);
            canvas.drawText(ArenaRenderer.ARENA_NAMES[i], r.centerX(), r.top + r.height() * 0.38f, paint);

            paint.setTextSize(viewH * 0.024f);
            paint.setColor(unlocked ? Color.rgb(255, 193, 7) : Color.DKGRAY);
            canvas.drawText("BOSS: " + FighterProfile.getBossForLevel(i).name, r.centerX(), r.top + r.height() * 0.60f, paint);

            paint.setTextSize(viewH * 0.026f);
            paint.setColor(unlocked ? Color.rgb(0, 230, 118) : Color.rgb(229, 57, 53));
            canvas.drawText(unlocked ? "OYNAMAK İÇİN DOKUN" : "KİLİTLİ", r.centerX(), r.bottom - r.height() * 0.14f, paint);
        }
    }

    private void drawCharactersScreen(Canvas canvas) {
        arenaRenderer.drawArena(canvas, viewW, viewH, progress.getSelectedLevel(), 0f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(175, 10, 12, 22));
        canvas.drawRect(0, 0, viewW, viewH, paint);

        drawGlossyPill(canvas, btnBack, "< GERİ", Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, "KARAKTER SEÇİMİ", viewW * 0.5f, viewH * 0.11f, viewH * 0.065f,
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

            // Live animated real sprite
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
            canvas.drawText(f.name, tx, r.top + r.height() * 0.24f, paint);

            paint.setFakeBoldText(false);
            paint.setTextSize(viewH * 0.018f);
            paint.setColor(Color.rgb(200, 210, 220));
            canvas.drawText(f.title, tx, r.top + r.height() * 0.40f, paint);

            paint.setTextSize(viewH * 0.019f);
            paint.setColor(Color.LTGRAY);
            canvas.drawText("HP: " + f.baseHp + "  ATK: " + f.baseAttack, tx, r.top + r.height() * 0.57f, paint);

            paint.setFakeBoldText(true);
            paint.setTextSize(viewH * 0.023f);
            if (selected) {
                paint.setColor(Color.rgb(0, 230, 118));
                canvas.drawText("SEÇİLİ ✓", tx, r.bottom - r.height() * 0.14f, paint);
            } else if (unlocked) {
                paint.setColor(Color.WHITE);
                canvas.drawText("SEÇ", tx, r.bottom - r.height() * 0.14f, paint);
            } else {
                paint.setColor(Color.rgb(255, 193, 7));
                canvas.drawText("AÇ (" + f.unlockCost + " K)", tx, r.bottom - r.height() * 0.14f, paint);
            }
        }

        // Page navigation for 12 fighters (Page 1/2 & Page 2/2)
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

        drawGlossyPill(canvas, btnBack, "< GERİ", Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, "MAĞAZA & YÜKSELTME", viewW * 0.5f, viewH * 0.12f, viewH * 0.065f,
                Color.rgb(255, 193, 7), Color.BLACK, 6f);
        drawCoinBadge(canvas, viewW - viewW * 0.15f, viewH * 0.065f);

        drawUpgradeButton(canvas, subBtn1, "SALDIRI GÜCÜ (+14%)", progress.getAtkLevel(), Color.rgb(229, 57, 53));
        drawUpgradeButton(canvas, subBtn2, "MAKSİMUM CAN (+20)", progress.getHpLevel(), Color.rgb(67, 160, 71));
        drawUpgradeButton(canvas, subBtn3, "RAGE HIZI (+16%)", progress.getRageLevel(), Color.rgb(0, 172, 193));

        boolean adReady = (hostListener != null && hostListener.isRewardedAdReady());
        drawGlossyPill(canvas, subBtn4, adReady ? "REKLAM İZLE: +150 ALTIN" : "ÖDÜLLÜ REKLAM YÜKLENİYOR...",
                adReady ? Color.rgb(255, 196, 0) : Color.rgb(96, 108, 120),
                adReady ? Color.rgb(214, 148, 0) : Color.rgb(66, 76, 86));

        if (toastTimer > 0f) {
            drawOutlinedText(canvas, toastText, viewW * 0.5f, viewH * 0.72f, viewH * 0.045f,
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

        drawGlossyPill(canvas, btnBack, "< GERİ", Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
        drawOutlinedText(canvas, "AYARLAR", viewW * 0.5f, viewH * 0.14f, viewH * 0.070f,
                Color.rgb(186, 136, 255), Color.BLACK, 6f);

        drawGlossyPill(canvas, subBtn1, progress.isSoundEnabled() ? "SES EFEKTLERİ: AÇIK" : "SES EFEKTLERİ: KAPALI",
                Color.rgb(66, 155, 245), Color.rgb(34, 108, 196));
        drawGlossyPill(canvas, subBtn2, "PLAY STORE'DA DEĞERLENDİR ♥",
                Color.rgb(233, 64, 118), Color.rgb(176, 32, 82));
        drawGlossyPill(canvas, subBtn3, "ARKADAŞINI DAVET ET (" + progress.getInviteCode() + ")",
                Color.rgb(0, 188, 212), Color.rgb(0, 131, 143));
    }

    private void drawGameplayScene(Canvas canvas) {
        float camNorm = (player != null) ? ((player.x - viewW * 0.5f) / (viewW * 0.5f)) : 0f;
        arenaRenderer.drawArena(canvas, viewW, viewH, progress.getSelectedLevel(), camNorm);

        // Y-depth sort player + enemies for genuine 2.5D beat-'em-up layering
        drawOrder.clear();
        if (player != null) drawOrder.add(player);
        drawOrder.addAll(enemies);
        Collections.sort(drawOrder, (a, b) -> Float.compare(a.y, b.y));

        float scale = Math.min(viewW / 1280f, viewH / 720f);
        for (BrawlerEntity entity : drawOrder) {
            entity.draw(canvas, scale);
        }

        // Floating damage & coin texts
        for (FloatingText ft : texts) {
            int alpha = Math.max(0, Math.min(255, (int) ((ft.life / ft.maxLife) * 255f)));
            drawOutlinedText(canvas, ft.text, ft.x, ft.y, ft.size,
                    Color.argb(alpha, Color.red(ft.color), Color.green(ft.color), Color.blue(ft.color)),
                    Color.argb(alpha, 0, 0, 0), 4f);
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

            String title = (screen == Screen.PAUSED) ? "DURAKLATILDI"
                    : (screen == Screen.LEVEL_COMPLETE ? "BÖLÜM TAMAMLANDI!" : "OYUN BİTTİ");
            int tColor = (screen == Screen.LEVEL_COMPLETE) ? Color.rgb(0, 230, 118)
                    : (screen == Screen.GAME_OVER ? Color.rgb(255, 82, 82) : Color.rgb(255, 214, 0));
            drawOutlinedText(canvas, title, viewW * 0.5f, viewH * 0.22f, viewH * 0.080f, tColor, Color.BLACK, 7f);

            String primary = (screen == Screen.PAUSED) ? "DEVAM ET"
                    : (screen == Screen.LEVEL_COMPLETE ? "SONRAKİ BÖLÜM >" : "TEKRAR DENE");
            drawGlossyPill(canvas, subBtn1, primary, Color.rgb(67, 186, 82), Color.rgb(42, 138, 56));
            drawGlossyPill(canvas, subBtn2, "MAĞAZA", Color.rgb(255, 167, 38), Color.rgb(220, 118, 16));
            drawGlossyPill(canvas, subBtn3, "ANA MENÜ", Color.rgb(74, 88, 102), Color.rgb(46, 56, 66));
            boolean adReady = (hostListener != null && hostListener.isRewardedAdReady());
            drawGlossyPill(canvas, subBtn4, adReady ? "REKLAM İZLE: +150 ALTIN" : "ÖDÜLLÜ REKLAM YÜKLENİYOR...",
                    adReady ? Color.rgb(255, 196, 0) : Color.rgb(96, 108, 120),
                    adReady ? Color.rgb(214, 148, 0) : Color.rgb(66, 76, 86));
        }
    }

    private void drawGameplayHud(Canvas canvas) {
        if (player == null) return;
        // Exact top-left circular portrait + name + green HP bar + RAGE bar from original screenshot!
        float pRad = viewH * 0.068f;
        float px = viewW * 0.055f;
        float py = viewH * 0.11f;

        // Portrait frame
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

        // Name
        float bx = px + pRad + 14f;
        drawOutlinedTextLeft(canvas, player.profile.name, bx, viewH * 0.065f, viewH * 0.036f, Color.WHITE, Color.BLACK, 4f);

        // Green HP bar with "120 / 120" inside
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

        // RAGE bar below HP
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

        // Top-center dark pill "WAVE 1/10"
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

        // Top-right Pause button + Coin badge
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

        // Golden "K" coin icon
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
        // Translucent analog joystick (matching original screenshot!)
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(72, 235, 235, 240));
        canvas.drawCircle(joyCenterX, joyCenterY, joyRadius, paint);
        paint.setColor(Color.argb(155, 255, 255, 255));
        canvas.drawCircle(joyThumbX, joyThumbY, joyRadius * 0.36f, paint);

        // HIT (orange), KICK (blue), ULTI (grey -> glowing gold when RAGE 100%)
        drawActionCircle(canvas, btnHit, "HIT", Color.rgb(232, 114, 38));
        drawActionCircle(canvas, btnKick, "KICK", Color.rgb(68, 126, 198));
        boolean ultiReady = (player != null && player.rage >= 100f);
        drawActionCircle(canvas, btnUlti, "ULTI", ultiReady ? Color.rgb(255, 193, 7) : Color.argb(165, 86, 92, 102));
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

        // Top gloss highlight
        paint.setColor(Color.argb(65, 255, 255, 255));
        canvas.drawRoundRect(r.left + 6f, r.top + 4f, r.right - 6f, r.centerY(), 12f, 12f, paint);

        // Crisp dark outline
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4.5f);
        paint.setColor(Color.rgb(20, 20, 26));
        canvas.drawRoundRect(r, 18f, 18f, paint);
        paint.setStyle(Paint.Style.FILL);

        drawOutlinedText(canvas, text, r.centerX(), r.centerY() + r.height() * 0.16f,
                Math.min(r.height() * 0.46f, viewH * 0.042f), Color.WHITE, Color.rgb(20, 20, 26), 4f);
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
            if (btnUlti.contains(tx, ty)) {
                if (player.startUlti()) {
                    sound.playSpecial();
                    triggerShake(0.20f, 10f);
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
                if (pIdx >= 0) {
                    updateJoystick(event.getX(pIdx), event.getY(pIdx));
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
            if (pointerId == joyPointerId || action == MotionEvent.ACTION_CANCEL) {
                joyPointerId = -1;
                joyDirX = 0f;
                joyDirY = 0f;
                joyThumbX = joyCenterX;
                joyThumbY = joyCenterY;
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
                if (hostListener != null) {
                    hostListener.onInviteFriendsClick(progress, progress.getUnlockedLevel());
                }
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
                if (progress.upgradeAtk()) sound.playVictory();
                else sound.playUiClick();
            } else if (subBtn2.contains(tx, ty)) {
                if (progress.upgradeHp()) sound.playVictory();
                else sound.playUiClick();
            } else if (subBtn3.contains(tx, ty)) {
                if (progress.upgradeRage()) sound.playVictory();
                else sound.playUiClick();
            } else if (subBtn4.contains(tx, ty)) {
                sound.playUiClick();
                if (hostListener != null) hostListener.onRequestRewardedAd();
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
                sound.playUiClick();
                if (hostListener != null) hostListener.onManualReviewClick();
            } else if (subBtn3.contains(tx, ty)) {
                sound.playUiClick();
                if (hostListener != null) {
                    hostListener.onInviteFriendsClick(progress, progress.getUnlockedLevel());
                }
            }
        } else if (screen == Screen.PAUSED || screen == Screen.LEVEL_COMPLETE || screen == Screen.GAME_OVER) {
            if (subBtn1.contains(tx, ty)) {
                sound.playUiClick();
                if (screen == Screen.PAUSED) {
                    setScreen(Screen.PLAYING);
                } else if (screen == Screen.LEVEL_COMPLETE) {
                    int next = (progress.getSelectedLevel() + 1) % ArenaRenderer.ARENA_COUNT;
                    startLevel(next);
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
