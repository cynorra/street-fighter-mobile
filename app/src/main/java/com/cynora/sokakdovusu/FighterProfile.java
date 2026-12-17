package com.cynora.sokakdovusu;

import android.graphics.Color;

public class FighterProfile {
    public final int id;
    public final String spriteKey;
    public final String nameTr;
    public final String nameEn;
    public final String titleTr;
    public final String titleEn;
    public final int baseHp;
    public final int baseAttack;
    public final float moveSpeed;
    public final float attackSpeed;
    public final int unlockCost;
    public final int accentColor;

    public FighterProfile(
            int id,
            String spriteKey,
            String nameTr,
            String nameEn,
            String titleTr,
            String titleEn,
            int baseHp,
            int baseAttack,
            float moveSpeed,
            float attackSpeed,
            int unlockCost,
            int accentColor
    ) {
        this.id = id;
        this.spriteKey = spriteKey;
        this.nameTr = nameTr;
        this.nameEn = nameEn;
        this.titleTr = titleTr;
        this.titleEn = titleEn;
        this.baseHp = baseHp;
        this.baseAttack = baseAttack;
        this.moveSpeed = moveSpeed;
        this.attackSpeed = attackSpeed;
        this.unlockCost = unlockCost;
        this.accentColor = accentColor;
    }

    public String getName() {
        return Strings.isTr() ? nameTr : nameEn;
    }

    public String getTitle() {
        return Strings.isTr() ? titleTr : titleEn;
    }

    // 16 playable fighters (2 full pages of 8)
    public static final FighterProfile[] PLAYABLE = new FighterProfile[] {
            new FighterProfile(0, "kaan", "KAAN", "KAAN", "Sokak Savaşçısı", "Street Striker", 120, 16, 360f, 1.08f, 0, Color.rgb(0, 229, 255)),
            new FighterProfile(1, "cemo_bat", "KAYA", "KAYA", "Demir Sopa", "Iron Bat", 135, 20, 345f, 1.02f, 0, Color.rgb(255, 138, 0)),
            new FighterProfile(2, "cemo_axe", "BARAN", "BARAN", "Ağır Balta", "Heavy Axe", 145, 24, 330f, 0.96f, 180, Color.rgb(244, 67, 54)),
            new FighterProfile(3, "kabadayi_riza", "ARSLAN", "ARSLAN", "Sokak Efsanesi", "Street Legend", 165, 22, 325f, 0.95f, 240, Color.rgb(211, 47, 47)),
            new FighterProfile(4, "diva_sevim", "MİRA", "MIRA", "Gölge Kraliçe", "Shadow Queen", 120, 19, 430f, 1.24f, 300, Color.rgb(233, 30, 99)),
            new FighterProfile(5, "donerci_kemal", "VOLKAN", "VOLKAN", "Alev Bıçağı", "Flame Blade", 155, 25, 345f, 1.05f, 360, Color.rgb(255, 112, 67)),
            new FighterProfile(6, "demir_tahsin", "DEMİR", "IRON", "Çelik Dev", "Steel Titan", 190, 26, 305f, 0.92f, 420, Color.rgb(0, 188, 212)),
            new FighterProfile(7, "patron", "VİCTOR", "VICTOR", "Yeraltı Lideri", "Underworld Boss", 200, 28, 355f, 1.12f, 500, Color.rgb(171, 71, 188)),
            new FighterProfile(8, "bas_koruma_cenk", "CENK", "AXEL", "Elit Koruma", "Elite Guard", 210, 27, 340f, 1.08f, 560, Color.rgb(66, 165, 245)),
            new FighterProfile(9, "cambaz_bulent", "RÜZGAR", "ZEPHYR", "Gölge Cambaz", "Shadow Acrobat", 145, 24, 460f, 1.30f, 620, Color.rgb(38, 198, 218)),
            new FighterProfile(10, "atesci", "ATEŞ", "BLAZE", "Ateş Savaşçısı", "Pyro Striker", 175, 30, 365f, 1.14f, 700, Color.rgb(255, 87, 34)),
            new FighterProfile(11, "kaptan_dumen", "KAPTAN", "CAPTAIN", "Liman Kralı", "Harbor King", 225, 32, 330f, 1.06f, 800, Color.rgb(255, 215, 64)),
            new FighterProfile(12, "bombaci_yasar", "TİMUR", "TITAN", "Yıkım Ustası", "Demolition Pro", 215, 31, 320f, 1.02f, 880, Color.rgb(255, 110, 64)),
            new FighterProfile(13, "tilki_nuri", "TİLKİ", "FOX", "Hızlı Gölge", "Swift Rogue", 150, 27, 470f, 1.32f, 940, Color.rgb(255, 196, 0)),
            new FighterProfile(14, "balikci_hasan", "POYRAZ", "STORM", "Fırtına Savaşçısı", "Storm Brawler", 205, 29, 350f, 1.10f, 1020, Color.rgb(41, 182, 246)),
            new FighterProfile(15, "kazanci_bekir", "KARTAL", "HAWK", "Çelik Kırıcı", "Iron Crusher", 240, 35, 335f, 1.08f, 1200, Color.rgb(239, 83, 80))
    };

    // Stage-specific enemy profiles
    public static final FighterProfile ENEMY_SERSERI = new FighterProfile(100, "serseri", "SERSERİ", "THUG", "Sokak", "Street", 55, 8, 185f, 0.85f, 0, Color.LTGRAY);
    public static final FighterProfile ENEMY_SOPALI = new FighterProfile(101, "sopali", "SOPALI", "BRUISER", "Sokak", "Street", 75, 11, 195f, 0.88f, 0, Color.rgb(255, 152, 0));
    public static final FighterProfile ENEMY_KASAP = new FighterProfile(102, "kasap", "KASAP", "BUTCHER", "Pazar", "Market", 85, 13, 190f, 0.90f, 0, Color.rgb(229, 57, 53));
    public static final FighterProfile ENEMY_DENIZCI = new FighterProfile(103, "denizci", "DENİZCİ", "SAILOR", "Liman", "Harbor", 90, 13, 200f, 0.92f, 0, Color.rgb(30, 136, 229));
    public static final FighterProfile ENEMY_KAYNAKCI = new FighterProfile(104, "kaynakci", "KAYNAKÇI", "WELDER", "Sanayi", "Factory", 105, 15, 185f, 0.90f, 0, Color.rgb(255, 167, 38));
    public static final FighterProfile ENEMY_METRO = new FighterProfile(105, "metro_garibani", "YERALTICI", "SUBWAY THUG", "Metro", "Subway", 95, 14, 210f, 0.94f, 0, Color.rgb(120, 144, 156));
    public static final FighterProfile ENEMY_GUVENLIK = new FighterProfile(106, "guvenlik", "GÜVENLİK", "SECURITY", "Plaza", "Plaza", 110, 15, 205f, 0.95f, 0, Color.rgb(66, 165, 245));
    public static final FighterProfile ENEMY_KORUMA = new FighterProfile(107, "koruma", "KORUMA", "BODYGUARD", "Plaza", "Plaza", 125, 17, 210f, 0.98f, 0, Color.rgb(171, 71, 188));

    public static FighterProfile getById(int id) {
        if (id < 0 || id >= PLAYABLE.length) return PLAYABLE[0];
        return PLAYABLE[id];
    }

    public static FighterProfile getStageEnemy(int level, int index) {
        boolean alt = (index % 2 == 1);
        switch (level) {
            case 0: return alt ? ENEMY_SOPALI : ENEMY_SERSERI;
            case 1: return alt ? ENEMY_SERSERI : ENEMY_KASAP;
            case 2: return alt ? ENEMY_SOPALI : ENEMY_DENIZCI;
            case 3: return alt ? ENEMY_SOPALI : ENEMY_KAYNAKCI;
            case 4: return alt ? ENEMY_SOPALI : ENEMY_KASAP;
            case 5: return alt ? ENEMY_SERSERI : ENEMY_METRO;
            case 6: return alt ? ENEMY_KORUMA : ENEMY_GUVENLIK;
            default: return alt ? ENEMY_GUVENLIK : ENEMY_KORUMA;
        }
    }

    public static FighterProfile getBossForLevel(int level) {
        switch (level) {
            case 0: return PLAYABLE[3];  // ARSLAN
            case 1: return PLAYABLE[5];  // VOLKAN
            case 2: return PLAYABLE[11]; // KAPTAN / CAPTAIN
            case 3: return PLAYABLE[6];  // DEMİR / IRON
            case 4: return PLAYABLE[4];  // MİRA / MIRA
            case 5: return PLAYABLE[9];  // RÜZGAR / ZEPHYR
            case 6: return PLAYABLE[8];  // CENK / AXEL
            default: return PLAYABLE[7]; // VİCTOR / VICTOR
        }
    }
}
