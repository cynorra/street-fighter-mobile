package com.cynora.sokakdovusu;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import com.google.android.gms.tasks.Task;
import com.google.android.play.core.review.ReviewInfo;
import com.google.android.play.core.review.ReviewManager;
import com.google.android.play.core.review.ReviewManagerFactory;

/**
 * Policy-compliant Google Play In-App Review helper.
 * - Never incentivizes or gates gameplay for a review.
 * - Asks politely only if the player hasn't reviewed yet and hasn't been asked recently.
 */
public class ReviewHelper {
    private static final String PREFS_NAME = "sokak_dovusu_review_prefs";
    private static final String KEY_REVIEWED = "has_reviewed";
    private static final String KEY_LAST_PROMPT_MS = "last_prompt_ms";
    private static final String KEY_LAUNCH_COUNT = "launch_count";
    private static final long COOLDOWN_MS = 7L * 24L * 60L * 60L * 1000L; // 7 days

    private final Activity activity;
    private final SharedPreferences prefs;
    private boolean shownThisSession = false;

    public ReviewHelper(Activity activity) {
        this.activity = activity;
        this.prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int launches = prefs.getInt(KEY_LAUNCH_COUNT, 0) + 1;
        prefs.edit().putInt(KEY_LAUNCH_COUNT, launches).apply();
    }

    public boolean shouldPromptPolitely() {
        if (shownThisSession) return false;
        if (prefs.getBoolean(KEY_REVIEWED, false)) return false;
        long lastPrompt = prefs.getLong(KEY_LAST_PROMPT_MS, 0L);
        if (lastPrompt > 0L && (System.currentTimeMillis() - lastPrompt) < COOLDOWN_MS) {
            return false;
        }
        return true;
    }

    public void maybePromptReview(Runnable onDone) {
        if (!shouldPromptPolitely()) {
            if (onDone != null) onDone.run();
            return;
        }
        shownThisSession = true;
        prefs.edit().putLong(KEY_LAST_PROMPT_MS, System.currentTimeMillis()).apply();

        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            new AlertDialog.Builder(activity)
                    .setTitle("Sokak Dövüşü'nü Beğendin mi? ♥")
                    .setMessage("Oyunu senin için her gün daha da güzelleştiriyoruz. Eğer keyif aldıysan Google Play'de samimi bir yorum bırakarak bize destek olabilirsin!")
                    .setCancelable(true)
                    .setPositiveButton("Değerlendir ♥", (dialog, which) -> {
                        prefs.edit().putBoolean(KEY_REVIEWED, true).apply();
                        launchGooglePlayInAppReview(onDone);
                    })
                    .setNegativeButton("Daha Sonra", (dialog, which) -> {
                        if (onDone != null) onDone.run();
                    })
                    .setOnCancelListener(dialog -> {
                        if (onDone != null) onDone.run();
                    })
                    .show();
        });
    }

    public void launchGooglePlayInAppReview(Runnable onDone) {
        try {
            ReviewManager manager = ReviewManagerFactory.create(activity);
            Task<ReviewInfo> request = manager.requestReviewFlow();
            request.addOnCompleteListener(task -> {
                if (task.isSuccessful() && task.getResult() != null) {
                    Task<Void> flow = manager.launchReviewFlow(activity, task.getResult());
                    flow.addOnCompleteListener(f -> {
                        if (onDone != null) onDone.run();
                    });
                } else {
                    openPlayStoreListing();
                    if (onDone != null) onDone.run();
                }
            });
        } catch (Throwable ignored) {
            openPlayStoreListing();
            if (onDone != null) onDone.run();
        }
    }

    private void openPlayStoreListing() {
        try {
            String pkg = activity.getPackageName();
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Throwable ignored) {
            try {
                String pkg = activity.getPackageName();
                Intent web = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=" + pkg));
                web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(web);
            } catch (Throwable ignored2) {
                activity.runOnUiThread(() ->
                        android.widget.Toast.makeText(activity,
                                "Google Play sayfamız yakında aktif olacak! ♥",
                                android.widget.Toast.LENGTH_SHORT).show());
            }
        }
    }
}
