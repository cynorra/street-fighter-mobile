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
    public final String spriteKey;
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
    public final int accentColor;

    public FighterProfile(
            int id,
            String spriteKey,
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
            int accentColor
    ) {
        this.id = id;
        this.spriteKey = spriteKey;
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
        this.accentColor = accentColor;
    }

    public static final FighterProfile[] ROSTER = new FighterProfile[] {
            new FighterProfile(
                    0,
                    "cemo",
                    "CEMO",
                    "Mahalle Kahramanı",
                    "SOKAK ÖFKESİ",
                    SpecialType.ENERGY_WAVE,
                    130,
                    15,
                    445f,
                    1.08f,
                    0.16f,
                    0,
                    Color.rgb(25, 118, 210),
                    Color.rgb(0, 229, 255)
            ),
            new FighterProfile(
                    1,
                    "cemo_bat",
                    "SOPALI CEMO",
                    "Sopa Ustası",
                    "SERT DARBE",
                    SpecialType.GROUND_SLAM,
                    150,
                    18,
                    415f,
                    0.98f,
                    0.18f,
                    0,
                    Color.rgb(230, 81, 0),
                    Color.rgb(255, 171, 64)
            ),
            new FighterProfile(
                    2,
                    "kabadayi_riza",
                    "KABADAYI RIZA",
                    "Eski Toprak",
                    "DEPREM YUMRUĞU",
                    SpecialType.GROUND_SLAM,
                    165,
                    19,
                    385f,
                    0.94f,
                    0.15f,
                    200,
                    Color.rgb(183, 28, 28),
                    Color.rgb(255, 138, 101)
            ),
            new FighterProfile(
                    3,
                    "diva_sevim",
                    "DİVA SEVİM",
                    "Gölge Kraliçe",
                    "GÖLGE HÜCUMU",
                    SpecialType.PHANTOM_DASH,
                    120,
                    16,
                    510f,
                    1.25f,
                    0.28f,
                    300,
                    Color.rgb(142, 36, 170),
                    Color.rgb(255, 64, 129)
            ),
            new FighterProfile(
                    4,
                    "donerci_kemal",
                    "DÖNERCİ KEMAL",
                    "Usta Bıçak",
                    "ATEŞ FIRTINASI",
                    SpecialType.FLAME_TORNADO,
                    160,
                    20,
                    410f,
                    1.04f,
                    0.22f,
                    400,
                    Color.rgb(216, 67, 21),
                    Color.rgb(255, 214, 0)
            ),
            new FighterProfile(
                    5,
                    "patron",
                    "PATRON",
                    "Yeraltı Lideri",
                    "NİHAİ HÜKÜM",
                    SpecialType.FLAME_TORNADO,
                    185,
                    22,
                    430f,
                    1.10f,
                    0.25f,
                    550,
                    Color.rgb(40, 53, 147),
                    Color.rgb(255, 215, 64)
            )
    };

    public static FighterProfile getById(int id) {
        if (id < 0 || id >= ROSTER.length) {
            return ROSTER[0];
        }
        return ROSTER[id];
    }
}
