package com.cynora.sokakdovusu;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.Toast;

import java.util.Locale;

/**
 * Viral friend invite, challenge sharing, and referral code system.
 * Uses Android's native share sheet (WhatsApp, Instagram, Telegram, SMS, etc.)
 * and automatically points to the app's Google Play Store URL (com.cynora.sokakdovusu).
 */
public class InviteHelper {
    public static final int FRIEND_CODE_BONUS = 200;
    public static final int DAILY_SHARE_BONUS = 50;

    public interface InviteCallback {
        void onCoinsEarned(int amount, String message);
        void onDialogClosed();
    }

    private final Activity activity;

    public InviteHelper(Activity activity) {
        this.activity = activity;
    }

    public String getStoreUrl() {
        return "https://play.google.com/store/apps/details?id=" + activity.getPackageName();
    }

    public void openInviteHub(PlayerProgress progress, int highestLevelReached, InviteCallback callback) {
        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            String myCode = progress.getInviteCode();
            boolean redeemed = progress.hasRedeemedFriendCode();

            String msg = "Arkadaşlarını Sokak Dövüşü'ne davet et, kimin daha güçlü olduğunu göster!\n\n"
                    + "Senin Davet Kodun: " + myCode + "\n"
                    + "• Arkadaşını davet et → Günlük +" + DAILY_SHARE_BONUS + " Altın\n"
                    + "• Arkadaşının kodunu gir → +" + FRIEND_CODE_BONUS + " Altın"
                    + (redeemed ? " (Kullanıldı ✓)" : "");

            AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                    .setTitle("Arkadaşını Davet Et & Meydan Oku")
                    .setMessage(msg)
                    .setCancelable(true)
                    .setPositiveButton("Davet Gönder", (d, w) -> {
                        shareInvite(progress, highestLevelReached, callback);
                    })
                    .setNegativeButton("Kapat", (d, w) -> {
                        if (callback != null) callback.onDialogClosed();
                    })
                    .setOnCancelListener(d -> {
                        if (callback != null) callback.onDialogClosed();
                    });

            if (!redeemed) {
                builder.setNeutralButton("Kod Gir (+200 K)", (d, w) -> showRedeemCodeDialog(progress, callback));
            }
            builder.show();
        });
    }

    public void shareInvite(PlayerProgress progress, int levelReached, InviteCallback callback) {
        String myCode = progress.getInviteCode();
        String shareText = "Sokak Dövüşü'nde " + (levelReached + 1) + ". Bölüme ulaştım! Beni geçebilir misin?\n"
                + "Davet Kodum: " + myCode + " (+200 Altın)\n"
                + "Hemen indir ve kapışalım:\n"
                + getStoreUrl();

        try {
            Intent sendIntent = new Intent(Intent.ACTION_SEND);
            sendIntent.setType("text/plain");
            sendIntent.putExtra(Intent.EXTRA_SUBJECT, "Sokak Dövüşü — Bana Meydan Oku!");
            sendIntent.putExtra(Intent.EXTRA_TEXT, shareText);
            Intent chooser = Intent.createChooser(sendIntent, "Arkadaşlarını Davet Et");
            activity.startActivity(chooser);

            if (progress.claimDailyShareBonus()) {
                if (callback != null) {
                    callback.onCoinsEarned(DAILY_SHARE_BONUS, "DAVET BONUSU: +" + DAILY_SHARE_BONUS + " ALTIN!");
                }
            }
        } catch (Throwable ignored) {
            Toast.makeText(activity, "Paylaşım uygulaması bulunamadı.", Toast.LENGTH_SHORT).show();
        } finally {
            if (callback != null) callback.onDialogClosed();
        }
    }

    private void showRedeemCodeDialog(PlayerProgress progress, InviteCallback callback) {
        EditText input = new EditText(activity);
        input.setHint("Örn: FURY-4829");
        input.setSingleLine(true);
        input.setFilters(new InputFilter[] { new InputFilter.LengthFilter(12) });

        new AlertDialog.Builder(activity)
                .setTitle("Arkadaş Davet Kodu Gir")
                .setMessage("Arkadaşından aldığın kodu girerek +" + FRIEND_CODE_BONUS + " Altın kazan!")
                .setView(input)
                .setPositiveButton("Onayla", (d, w) -> {
                    String entered = input.getText().toString().trim().toUpperCase(Locale.US);
                    if (entered.equals(progress.getInviteCode())) {
                        Toast.makeText(activity, "Kendi kodunu giremezsin!", Toast.LENGTH_SHORT).show();
                    } else if (entered.matches("(FURY|CEMO)-[0-9]{4}")) {
                        if (progress.redeemFriendCode()) {
                            if (callback != null) {
                                callback.onCoinsEarned(FRIEND_CODE_BONUS, "ARKADAŞ BONUSU: +" + FRIEND_CODE_BONUS + " ALTIN!");
                            }
                            Toast.makeText(activity, "+" + FRIEND_CODE_BONUS + " Altın hesabına eklendi!", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Toast.makeText(activity, "Geçersiz kod formatı (Örn: FURY-1234)", Toast.LENGTH_SHORT).show();
                    }
                    if (callback != null) callback.onDialogClosed();
                })
                .setNegativeButton("İptal", (d, w) -> {
                    if (callback != null) callback.onDialogClosed();
                })
                .setOnCancelListener(d -> {
                    if (callback != null) callback.onDialogClosed();
                })
                .show();
    }
}
