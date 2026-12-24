package com.cynora.sokakdovusu;

import android.app.Activity;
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
 * - Never solicits specific star ratings or incentivizes reviews.
 * - Launches Google Play's native In-App Review sheet directly after a positive milestone
 *   with a 7-day cooldown and max once per session.
 */
public class ReviewHelper {
    private static final String PREFS_NAME = "sokak_dovusu_review_prefs";
    private static final String KEY_LAST_PROMPT_MS = "last_prompt_ms";
    private static final long COOLDOWN_MS = 7L * 24L * 60L * 60L * 1000L; // 7 days

    private final Activity activity;
    private final SharedPreferences prefs;
    private boolean shownThisSession = false;

    public ReviewHelper(Activity activity) {
        this.activity = activity;
        this.prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean shouldPromptPolitely() {
        if (shownThisSession) return false;
        long lastPrompt = prefs.getLong(KEY_LAST_PROMPT_MS, 0L);
        return lastPrompt == 0L || (System.currentTimeMillis() - lastPrompt) >= COOLDOWN_MS;
    }

    public void maybePromptReview(Runnable onDone) {
        if (!shouldPromptPolitely()) {
            if (onDone != null) onDone.run();
            return;
        }
        shownThisSession = true;
        prefs.edit().putLong(KEY_LAST_PROMPT_MS, System.currentTimeMillis()).apply();
        launchGooglePlayInAppReview(false, onDone);
    }

    public void launchGooglePlayInAppReview(Runnable onDone) {
        launchGooglePlayInAppReview(true, onDone);
    }

    private void launchGooglePlayInAppReview(boolean fallbackToStore, Runnable onDone) {
        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                if (onDone != null) onDone.run();
                return;
            }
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
                        if (fallbackToStore) openPlayStoreListing();
                        if (onDone != null) onDone.run();
                    }
                });
            } catch (Throwable ignored) {
                if (fallbackToStore) openPlayStoreListing();
                if (onDone != null) onDone.run();
            }
        });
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
                                Strings.t("Google Play sayfamız yakında aktif olacak! ♥",
                                        "Our Google Play page will be live soon! ♥"),
                                android.widget.Toast.LENGTH_SHORT).show());
            }
        }
    }
}
