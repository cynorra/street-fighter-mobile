package com.cynora.streetfury;

import android.graphics.Color;

public class FighterProfile {
    public enum SpecialType {
        ENERGY_WAVE,
        GROUND_SLAM,
        PHANTOM_DASH,
        FLAME_TORNADO
    }

    public final int id;
    public final String name;
    public final String title;
    public final String specialName;
    public final SpecialType specialType;
    public final int baseHp;
    public final int baseAttack;
    public final float moveSpeed;
    public final float attackSpeed;
    public final float critChance;
    public final int unlockCost;

    public final int primaryColor;
    public final int secondaryColor;
    public final int accentColor;
    public final int skinColor;
    public final int hairColor;

    public FighterProfile(
            int id,
            String name,
            String title,
            String specialName,
            SpecialType specialType,
            int baseHp,
            int baseAttack,
            float moveSpeed,
            float attackSpeed,
            float critChance,
            int unlockCost,
            int primaryColor,
            int secondaryColor,
            int accentColor,
            int skinColor,
            int hairColor
    ) {
        this.id = id;
        this.name = name;
        this.title = title;
        this.specialName = specialName;
        this.specialType = specialType;
        this.baseHp = baseHp;
        this.baseAttack = baseAttack;
        this.moveSpeed = moveSpeed;
        this.attackSpeed = attackSpeed;
        this.critChance = critChance;
        this.unlockCost = unlockCost;
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
        this.accentColor = accentColor;
        this.skinColor = skinColor;
        this.hairColor = hairColor;
    }

    public static final FighterProfile[] ROSTER = new FighterProfile[] {
            new FighterProfile(
                    0,
                    "KAZE",
                    "Neon Striker",
                    "PLASMA WAVE",
                    SpecialType.ENERGY_WAVE,
                    120,
                    14,
                    430f,
                    1.05f,
                    0.15f,
                    0,
                    Color.rgb(25, 118, 210),
                    Color.rgb(18, 24, 38),
                    Color.rgb(0, 229, 255),
                    Color.rgb(238, 194, 158),
                    Color.rgb(24, 28, 36)
            ),
            new FighterProfile(
                    1,
                    "DEMIR",
                    "Iron Brawler",
                    "QUAKE SLAM",
                    SpecialType.GROUND_SLAM,
                    155,
                    18,
                    365f,
                    0.90f,
                    0.12f,
                    0,
                    Color.rgb(183, 28, 28),
                    Color.rgb(55, 71, 79),
                    Color.rgb(255, 145, 0),
                    Color.rgb(218, 166, 128),
                    Color.rgb(42, 32, 26)
            ),
            new FighterProfile(
                    2,
                    "AYLIN",
                    "Shadow Blade",
                    "PHANTOM DASH",
                    SpecialType.PHANTOM_DASH,
                    110,
                    15,
                    505f,
                    1.25f,
                    0.28f,
                    250,
                    Color.rgb(123, 31, 162),
                    Color.rgb(26, 18, 38),
                    Color.rgb(255, 64, 129),
                    Color.rgb(244, 206, 178),
                    Color.rgb(245, 245, 255)
            ),
            new FighterProfile(
                    3,
                    "VOLKAN",
                    "Inferno Boss",
                    "FLAME VORTEX",
                    SpecialType.FLAME_TORNADO,
                    170,
                    20,
                    420f,
                    1.08f,
                    0.22f,
                    500,
                    Color.rgb(230, 81, 0),
                    Color.rgb(33, 21, 18),
                    Color.rgb(255, 214, 0),
                    Color.rgb(205, 150, 114),
                    Color.rgb(255, 87, 34)
            )
    };

    public static FighterProfile getById(int id) {
        if (id < 0 || id >= ROSTER.length) {
            return ROSTER[0];
        }
        return ROSTER[id];
    }
}
