package com.cynora.sokakdovusu;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

public class PlayerProgress {
    private static final String PREFS_NAME = "sokak_dovusu_progress_v2";
    public static final int MAX_UPGRADE_LEVEL = 5;
    public static final int[] DAILY_REWARDS = new int[] { 75, 125, 175, 250, 350, 500, 750 };
    private static final long DAY_MS = 24L * 60L * 60L * 1000L;

    private final SharedPreferences prefs;

    private int coins;
    private int atkLevel;
    private int hpLevel;
    private int rageLevel;
    private int unlockedCharMask;
    private int selectedCharacter;
    private int unlockedLevel; // 0..7
    private int selectedLevel; // 0..7
    private boolean soundEnabled;
    private boolean musicEnabled;
    private boolean turkishLang;
    private String inviteCode;
    private boolean redeemedFriendCode;
    private long lastShareBonusMs;

    // 7-day daily login reward
    private int dailyDay; // 0..6
    private long lastDailyClaimMs;

    // Repeatable missions
    private int missionKills;
    private int missionMaxCombo;
    private int missionBossKills;

    public PlayerProgress(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        coins = prefs.getInt("coins", 150);
        atkLevel = prefs.getInt("atk_level", 0);
        hpLevel = prefs.getInt("hp_level", 0);
        rageLevel = prefs.getInt("rage_level", 0);
        unlockedCharMask = prefs.getInt("unlocked_char_mask", 0b00000011);
        selectedCharacter = prefs.getInt("selected_char", 0);
        unlockedLevel = prefs.getInt("unlocked_level", 0);
        selectedLevel = prefs.getInt("selected_level", 0);
        soundEnabled = prefs.getBoolean("sound_enabled", true);
        musicEnabled = prefs.getBoolean("music_enabled", true);
        boolean defaultTr = "tr".equalsIgnoreCase(Locale.getDefault().getLanguage());
        turkishLang = prefs.getBoolean("turkish_lang", defaultTr);
        Strings.setTurkish(turkishLang);

        inviteCode = prefs.getString("invite_code", null);
        if (inviteCode == null || inviteCode.isEmpty() || inviteCode.startsWith("CEMO-")) {
            int num = 1000 + new java.util.Random().nextInt(9000);
            inviteCode = "FURY-" + num;
            prefs.edit().putString("invite_code", inviteCode).apply();
        }
        redeemedFriendCode = prefs.getBoolean("redeemed_friend_code", false);
        lastShareBonusMs = prefs.getLong("last_share_bonus_ms", 0L);

        dailyDay = prefs.getInt("daily_day", 0);
        lastDailyClaimMs = prefs.getLong("last_daily_claim_ms", 0L);

        missionKills = prefs.getInt("mission_kills", 0);
        missionMaxCombo = prefs.getInt("mission_max_combo", 0);
        missionBossKills = prefs.getInt("mission_boss_kills", 0);
    }

    private void save() {
        prefs.edit()
                .putInt("coins", coins)
                .putInt("atk_level", atkLevel)
                .putInt("hp_level", hpLevel)
                .putInt("rage_level", rageLevel)
                .putInt("unlocked_char_mask", unlockedCharMask)
                .putInt("selected_char", selectedCharacter)
                .putInt("unlocked_level", unlockedLevel)
                .putInt("selected_level", selectedLevel)
                .putBoolean("sound_enabled", soundEnabled)
                .putBoolean("music_enabled", musicEnabled)
                .putBoolean("turkish_lang", turkishLang)
                .putInt("daily_day", dailyDay)
                .putLong("last_daily_claim_ms", lastDailyClaimMs)
                .putInt("mission_kills", missionKills)
                .putInt("mission_max_combo", missionMaxCombo)
                .putInt("mission_boss_kills", missionBossKills)
                .apply();
    }

    public int getCoins() { return coins; }

    public void addCoins(int amount) {
        if (amount <= 0) return;
        coins += amount;
        save();
    }

    public boolean spendCoins(int amount) {
        if (amount <= 0 || coins < amount) return false;
        coins -= amount;
        save();
        return true;
    }

    public int getAtkLevel() { return atkLevel; }
    public int getHpLevel() { return hpLevel; }
    public int getRageLevel() { return rageLevel; }
    public int getUpgradeCost(int lv) { return 80 + lv * 90; }

    public boolean upgradeAtk() {
        if (atkLevel >= MAX_UPGRADE_LEVEL || !spendCoins(getUpgradeCost(atkLevel))) return false;
        atkLevel++;
        save();
        return true;
    }

    public boolean upgradeHp() {
        if (hpLevel >= MAX_UPGRADE_LEVEL || !spendCoins(getUpgradeCost(hpLevel))) return false;
        hpLevel++;
        save();
        return true;
    }

    public boolean upgradeRage() {
        if (rageLevel >= MAX_UPGRADE_LEVEL || !spendCoins(getUpgradeCost(rageLevel))) return false;
        rageLevel++;
        save();
        return true;
    }

    public float getAttackMultiplier() { return 1.0f + atkLevel * 0.14f; }
    public int getBonusHp() { return hpLevel * 20; }
    public float getRageMultiplier() { return 1.0f + rageLevel * 0.16f; }

    public boolean isCharUnlocked(int id) { return (unlockedCharMask & (1 << id)) != 0; }

    public boolean unlockChar(int id) {
        if (isCharUnlocked(id)) return true;
        FighterProfile p = FighterProfile.getById(id);
        if (!spendCoins(p.unlockCost)) return false;
        unlockedCharMask |= (1 << id);
        selectedCharacter = id;
        save();
        return true;
    }

    public int getSelectedCharacter() { return selectedCharacter; }

    public void setSelectedCharacter(int id) {
        if (isCharUnlocked(id)) {
            selectedCharacter = id;
            save();
        }
    }

    public int getUnlockedLevel() { return unlockedLevel; }
    public int getSelectedLevel() { return selectedLevel; }

    public void setSelectedLevel(int lvl) {
        if (lvl >= 0 && lvl < ArenaRenderer.ARENA_COUNT) {
            selectedLevel = lvl;
            save();
        }
    }

    public void unlockNextLevel(int completedLevel) {
        if (completedLevel + 1 > unlockedLevel && completedLevel + 1 < ArenaRenderer.ARENA_COUNT) {
            unlockedLevel = completedLevel + 1;
            save();
        }
    }

    public boolean isSoundEnabled() { return soundEnabled; }
    public void toggleSound() { soundEnabled = !soundEnabled; save(); }

    public boolean isMusicEnabled() { return musicEnabled; }
    public void toggleMusic() { musicEnabled = !musicEnabled; save(); }

    public boolean isTurkishLang() { return turkishLang; }
    public void toggleLanguage() {
        turkishLang = !turkishLang;
        Strings.setTurkish(turkishLang);
        save();
    }

    public String getInviteCode() { return inviteCode; }
    public boolean hasRedeemedFriendCode() { return redeemedFriendCode; }

    public boolean redeemFriendCode() {
        if (redeemedFriendCode) return false;
        redeemedFriendCode = true;
        coins += InviteHelper.FRIEND_CODE_BONUS;
        prefs.edit().putBoolean("redeemed_friend_code", true).putInt("coins", coins).apply();
        return true;
    }

    public boolean claimDailyShareBonus() {
        long now = System.currentTimeMillis();
        if (lastShareBonusMs > 0L && (now - lastShareBonusMs) < DAY_MS) return false;
        lastShareBonusMs = now;
        coins += InviteHelper.DAILY_SHARE_BONUS;
        prefs.edit().putLong("last_share_bonus_ms", lastShareBonusMs).putInt("coins", coins).apply();
        return true;
    }

    // 7-day Daily Login Reward
    public int getDailyDay() { return dailyDay; }

    public boolean canClaimDailyReward() {
        return lastDailyClaimMs == 0L || (System.currentTimeMillis() - lastDailyClaimMs) >= DAY_MS;
    }

    public int getNextDailyRewardAmount() {
        return DAILY_REWARDS[dailyDay % DAILY_REWARDS.length];
    }

    public int claimDailyReward() {
        if (!canClaimDailyReward()) return 0;
        int amount = getNextDailyRewardAmount();
        coins += amount;
        dailyDay = (dailyDay + 1) % DAILY_REWARDS.length;
        lastDailyClaimMs = System.currentTimeMillis();
        save();
        return amount;
    }

    // Missions tracking
    public void recordEnemyKill(boolean isBoss) {
        missionKills++;
        if (isBoss) missionBossKills++;
        save();
    }

    public void recordCombo(int combo) {
        if (combo > missionMaxCombo) {
            missionMaxCombo = combo;
            save();
        }
    }

    public int getMissionKills() { return missionKills; }
    public int getMissionMaxCombo() { return missionMaxCombo; }
    public int getMissionBossKills() { return missionBossKills; }

    public boolean claimKillsMission() {
        if (missionKills < 10) return false;
        missionKills -= 10;
        coins += 100;
        save();
        return true;
    }

    public boolean claimComboMission() {
        if (missionMaxCombo < 5) return false;
        missionMaxCombo = 0;
        coins += 120;
        save();
        return true;
    }

    public boolean claimBossMission() {
        if (missionBossKills < 1) return false;
        missionBossKills -= 1;
        coins += 250;
        save();
        return true;
    }

    public boolean hasClaimableMission() {
        return missionKills >= 10 || missionMaxCombo >= 5 || missionBossKills >= 1;
    }
}
