package com.cynora.sokakdovusu;

import android.content.Context;
import android.content.SharedPreferences;

public class PlayerProgress {
    private static final String PREFS_NAME = "sokak_dovusu_progress_v2";
    public static final int MAX_UPGRADE_LEVEL = 5;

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
    private String inviteCode;
    private boolean redeemedFriendCode;
    private long lastShareBonusMs;

    public PlayerProgress(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        coins = prefs.getInt("coins", 150);
        atkLevel = prefs.getInt("atk_level", 0);
        hpLevel = prefs.getInt("hp_level", 0);
        rageLevel = prefs.getInt("rage_level", 0);
        unlockedCharMask = prefs.getInt("unlocked_char_mask", 0b00000011); // CEMO + SOPALI CEMO unlocked
        selectedCharacter = prefs.getInt("selected_char", 0);
        unlockedLevel = prefs.getInt("unlocked_level", 0);
        selectedLevel = prefs.getInt("selected_level", 0);
        soundEnabled = prefs.getBoolean("sound_enabled", true);
        inviteCode = prefs.getString("invite_code", null);
        if (inviteCode == null || inviteCode.isEmpty() || inviteCode.startsWith("CEMO-")) {
            int num = 1000 + new java.util.Random().nextInt(9000);
            inviteCode = "FURY-" + num;
            prefs.edit().putString("invite_code", inviteCode).apply();
        }
        redeemedFriendCode = prefs.getBoolean("redeemed_friend_code", false);
        lastShareBonusMs = prefs.getLong("last_share_bonus_ms", 0L);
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

    public void toggleSound() {
        soundEnabled = !soundEnabled;
        save();
    }

    public String getInviteCode() { return inviteCode; }

    public boolean hasRedeemedFriendCode() { return redeemedFriendCode; }

    public boolean redeemFriendCode() {
        if (redeemedFriendCode) return false;
        redeemedFriendCode = true;
        coins += InviteHelper.FRIEND_CODE_BONUS;
        prefs.edit()
                .putBoolean("redeemed_friend_code", true)
                .putInt("coins", coins)
                .apply();
        return true;
    }

    public boolean claimDailyShareBonus() {
        long now = System.currentTimeMillis();
        long dayMs = 24L * 60L * 60L * 1000L;
        if (lastShareBonusMs > 0L && (now - lastShareBonusMs) < dayMs) {
            return false;
        }
        lastShareBonusMs = now;
        coins += InviteHelper.DAILY_SHARE_BONUS;
        prefs.edit()
                .putLong("last_share_bonus_ms", lastShareBonusMs)
                .putInt("coins", coins)
                .apply();
        return true;
    }
}
