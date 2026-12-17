package com.cynora.sokakdovusu;

import java.util.Locale;

public class Strings {
    private static volatile boolean turkish = "tr".equalsIgnoreCase(Locale.getDefault().getLanguage());

    public static void setTurkish(boolean isTr) {
        turkish = isTr;
    }

    public static boolean isTr() {
        return turkish;
    }

    public static String t(String tr, String en) {
        return turkish ? tr : en;
    }

    public static String getArenaName(int index) {
        switch (index) {
            case 0: return t("1. GECEKONDU", "1. BACK ALLEY");
            case 1: return t("2. SEMT PAZARI", "2. STREET MARKET");
            case 2: return t("3. LİMAN", "3. HARBOR DOCKS");
            case 3: return t("4. SANAYİ", "4. INDUSTRIAL ZONE");
            case 4: return t("5. ÇARŞI", "5. GRAND BAZAAR");
            case 5: return t("6. METRO", "6. SUBWAY STATION");
            case 6: return t("7. PLAZA LOBİ", "7. PLAZA LOBBY");
            default: return t("8. PLAZA ÇATI", "8. ROOFTOP FINAL");
        }
    }
}
