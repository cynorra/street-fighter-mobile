package com.cynora.streetfury;

import android.content.Context;
import android.content.SharedPreferences;

public class PlayerProgress {
    private static final String PREFS_NAME = "street_fury_progress_v1";
    public static final int MAX_UPGRADE_LEVEL = 5;

    private final SharedPreferences prefs;

    private int coins;
    private int atkLevel;
    private int hpLevel;
    private int energyLevel;
    private int unlockedMask;
    private int selectedFighter;
    private int selectedArena;
    private int bestWave;
    private int tournamentWins;
    private boolean soundEnabled;

    public PlayerProgress(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        coins = prefs.getInt("coins", 150);
        atkLevel = prefs.getInt("atk_level", 0);
        hpLevel = prefs.getInt("hp_level", 0);
        energyLevel = prefs.getInt("energy_level", 0);
        unlockedMask = prefs.getInt("unlocked_mask", 0b0011); // KAZE & DEMIR unlocked
        selectedFighter = prefs.getInt("selected_fighter", 0);
        selectedArena = prefs.getInt("selected_arena", 0);
        bestWave = prefs.getInt("best_wave", 0);
        tournamentWins = prefs.getInt("tournament_wins", 0);
        soundEnabled = prefs.getBoolean("sound_enabled", true);
    }

    private void save() {
        prefs.edit()
                .putInt("coins", coins)
                .putInt("atk_level", atkLevel)
                .putInt("hp_level", hpLevel)
                .putInt("energy_level", energyLevel)
                .putInt("unlocked_mask", unlockedMask)
                .putInt("selected_fighter", selectedFighter)
                .putInt("selected_arena", selectedArena)
                .putInt("best_wave", bestWave)
                .putInt("tournament_wins", tournamentWins)
                .putBoolean("sound_enabled", soundEnabled)
                .apply();
    }

    public int getCoins() {
        return coins;
    }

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

    public int getAtkLevel() {
        return atkLevel;
    }

    public int getHpLevel() {
        return hpLevel;
    }

    public int getEnergyLevel() {
        return energyLevel;
    }

    public int getUpgradeCost(int currentLevel) {
        return 80 + currentLevel * 90;
    }

    public boolean upgradeAtk() {
        if (atkLevel >= MAX_UPGRADE_LEVEL) return false;
        int cost = getUpgradeCost(atkLevel);
        if (!spendCoins(cost)) return false;
        atkLevel++;
        save();
        return true;
    }

    public boolean upgradeHp() {
        if (hpLevel >= MAX_UPGRADE_LEVEL) return false;
        int cost = getUpgradeCost(hpLevel);
        if (!spendCoins(cost)) return false;
        hpLevel++;
        save();
        return true;
    }

    public boolean upgradeEnergy() {
        if (energyLevel >= MAX_UPGRADE_LEVEL) return false;
        int cost = getUpgradeCost(energyLevel);
        if (!spendCoins(cost)) return false;
        energyLevel++;
        save();
        return true;
    }

    public float getAttackMultiplier() {
        return 1.0f + atkLevel * 0.12f;
    }

    public int getBonusHp() {
        return hpLevel * 18;
    }

    public float getEnergyChargeMultiplier() {
        return 1.0f + energyLevel * 0.15f;
    }

    public boolean isFighterUnlocked(int fighterId) {
        return (unlockedMask & (1 << fighterId)) != 0;
    }

    public boolean unlockFighter(int fighterId) {
        if (isFighterUnlocked(fighterId)) return true;
        FighterProfile profile = FighterProfile.getById(fighterId);
        if (!spendCoins(profile.unlockCost)) return false;
        unlockedMask |= (1 << fighterId);
        selectedFighter = fighterId;
        save();
        return true;
    }

    public int getSelectedFighter() {
        return selectedFighter;
    }

    public void setSelectedFighter(int id) {
        if (isFighterUnlocked(id)) {
            selectedFighter = id;
            save();
        }
    }

    public int getSelectedArena() {
        return selectedArena;
    }

    public void setSelectedArena(int arena) {
        selectedArena = ((arena % ArenaRenderer.ARENA_COUNT) + ArenaRenderer.ARENA_COUNT) % ArenaRenderer.ARENA_COUNT;
        save();
    }

    public int getBestWave() {
        return bestWave;
    }

    public void recordWave(int wave) {
        if (wave > bestWave) {
            bestWave = wave;
            save();
        }
    }

    public int getTournamentWins() {
        return tournamentWins;
    }

    public void incrementTournamentWins() {
        tournamentWins++;
        save();
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    public void toggleSound() {
        soundEnabled = !soundEnabled;
        save();
    }
}
