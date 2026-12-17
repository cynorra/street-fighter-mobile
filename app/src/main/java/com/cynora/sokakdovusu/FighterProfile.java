package com.cynora.sokakdovusu;

import android.graphics.Color;

public class FighterProfile {
    public final int id;
    public final String spriteKey;
    public final String name;
    public final String title;
    public final int baseHp;
    public final int baseAttack;
    public final float moveSpeed;
    public final float attackSpeed;
    public final int unlockCost;
    public final int accentColor;

    public FighterProfile(
            int id,
            String spriteKey,
            String name,
            String title,
            int baseHp,
            int baseAttack,
            float moveSpeed,
            float attackSpeed,
            int unlockCost,
            int accentColor
    ) {
        this.id = id;
        this.spriteKey = spriteKey;
        this.name = name;
        this.title = title;
        this.baseHp = baseHp;
        this.baseAttack = baseAttack;
        this.moveSpeed = moveSpeed;
        this.attackSpeed = attackSpeed;
        this.unlockCost = unlockCost;
        this.accentColor = accentColor;
    }

    // 8 playable characters (original Cemo + 7 newly playable characters!)
    public static final FighterProfile[] PLAYABLE = new FighterProfile[] {
            new FighterProfile(0, "cemo", "CEMO", "Mahalle Kahramanı", 120, 16, 360f, 1.08f, 0, Color.rgb(255, 193, 7)),
            new FighterProfile(1, "cemo_bat", "SOPALI CEMO", "Sopa Ustası", 135, 20, 345f, 1.02f, 0, Color.rgb(255, 138, 0)),
            new FighterProfile(2, "cemo_axe", "BALTALI CEMO", "Ağır Darbe", 145, 24, 330f, 0.96f, 180, Color.rgb(244, 67, 54)),
            new FighterProfile(3, "kabadayi_riza", "KABADAYI RIZA", "Eski Toprak", 165, 22, 320f, 0.94f, 250, Color.rgb(211, 47, 47)),
            new FighterProfile(4, "diva_sevim", "DİVA SEVİM", "Hız Kraliçesi", 115, 19, 430f, 1.24f, 320, Color.rgb(233, 30, 99)),
            new FighterProfile(5, "donerci_kemal", "DÖNERCİ KEMAL", "Usta Bıçak", 155, 25, 340f, 1.05f, 400, Color.rgb(255, 112, 67)),
            new FighterProfile(6, "demir_tahsin", "DEMİR TAHSİN", "Sanayi Devi", 190, 26, 300f, 0.92f, 480, Color.rgb(0, 188, 212)),
            new FighterProfile(7, "patron", "PATRON", "Yeraltı Lideri", 200, 28, 355f, 1.12f, 600, Color.rgb(171, 71, 188))
    };

    public static final FighterProfile ENEMY_SERSERI =
            new FighterProfile(100, "serseri", "SERSERİ", "Sokak Çetesi", 55, 8, 185f, 0.85f, 0, Color.LTGRAY);
    public static final FighterProfile ENEMY_SOPALI =
            new FighterProfile(101, "sopali", "SOPALI", "Mahalle Belası", 75, 11, 195f, 0.88f, 0, Color.rgb(255, 152, 0));

    public static FighterProfile getById(int id) {
        if (id < 0 || id >= PLAYABLE.length) return PLAYABLE[0];
        return PLAYABLE[id];
    }

    public static FighterProfile getBossForLevel(int level) {
        switch (level) {
            case 0: return PLAYABLE[3]; // Kabadayı Rıza
            case 1: return PLAYABLE[5]; // Dönerci Kemal
            case 2: return PLAYABLE[3]; // Kabadayı Rıza
            case 3: return PLAYABLE[6]; // Demir Tahsin
            case 4: return PLAYABLE[4]; // Diva Sevim
            case 5: return PLAYABLE[5]; // Dönerci Kemal
            case 6: return PLAYABLE[6]; // Demir Tahsin
            default: return PLAYABLE[7]; // Patron
        }
    }
}
