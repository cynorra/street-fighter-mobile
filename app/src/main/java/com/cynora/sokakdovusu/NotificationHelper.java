package com.cynora.sokakdovusu;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * Policy-compliant local daily & comeback notification scheduler.
 * - Uses inexact AlarmManager (no SCHEDULE_EXACT_ALARM permission required).
 * - Requests POST_NOTIFICATIONS on Android 13+ only after gameplay, never cold on launch.
 * - Cancels & refreshes schedules every time the user opens the app (zero spam).
 */
public class NotificationHelper {
    public static final String CHANNEL_ID = "sokak_daily_reminders";
    private static final String PREFS = "sokak_notif_prefs";
    private static final String KEY_ASKED_PERM = "asked_notif_perm";
    private static final int REQ_PERM = 5401;

    private static final int ID_DAY1 = 301;
    private static final int ID_DAY2 = 302;
    private static final int ID_DAY4 = 303;

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    Strings.t("Günlük Ödül ve Hatırlatıcılar", "Daily Rewards & Reminders"),
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            ch.setDescription(Strings.t(
                    "Günlük giriş ödülleri ve oyun hatırlatıcıları",
                    "Daily login reward and street fight reminders"
            ));
            nm.createNotificationChannel(ch);
        }
    }

    public static void requestPermissionAfterGameplay(Activity activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_ASKED_PERM, false)) return;
        if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            prefs.edit().putBoolean(KEY_ASKED_PERM, true).apply();
            return;
        }
        prefs.edit().putBoolean(KEY_ASKED_PERM, true).apply();
        activity.runOnUiThread(() -> {
            try {
                activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_PERM);
            } catch (Throwable ignored) {
            }
        });
    }

    public static void cancelAllPending(Context context) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancelAll();

            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            for (int id : new int[]{ID_DAY1, ID_DAY2, ID_DAY4}) {
                Intent i = new Intent(context, ReminderReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(
                        context, id, i, PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pi != null) {
                    am.cancel(pi);
                    pi.cancel();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void scheduleDailyReminders(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        ensureChannel(context);
        cancelAllPending(context);

        long now = System.currentTimeMillis();
        long hour = 60L * 60L * 1000L;

        scheduleOne(context, ID_DAY1, now + 24L * hour,
                Strings.t("🎁 Günlük Ödülün Hazır!", "🎁 Daily Reward Ready!"),
                Strings.t("7 günlük seri ödülünü kap, altınlarını katla!",
                        "Claim your 7-day streak bonus and grab free coins!"));

        scheduleOne(context, ID_DAY2, now + 48L * hour,
                Strings.t("🔥 Serini Bozma!", "🔥 Keep Your Streak Alive!"),
                Strings.t("Yeni günlük ödül ve görevler seni bekliyor!",
                        "Your next daily reward and fresh combat quests are ready!"));

        scheduleOne(context, ID_DAY4, now + 96L * hour,
                Strings.t("🥊 Sokaklar Seni Bekliyor!", "🥊 The Streets Miss You!"),
                Strings.t("Kaan ve dövüşçülerin hazır — kombonu konuştur!",
                        "Kaan and your fighters are ready — unleash your combos!"));
    }

    private static void scheduleOne(Context context, int id, long triggerAtMs, String title, String body) {
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent intent = new Intent(context, ReminderReceiver.class);
            intent.putExtra("notif_id", id);
            intent.putExtra("title", title);
            intent.putExtra("body", body);
            PendingIntent pi = PendingIntent.getBroadcast(
                    context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
        } catch (Throwable ignored) {
        }
    }
}
