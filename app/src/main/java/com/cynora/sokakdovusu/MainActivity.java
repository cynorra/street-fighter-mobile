package com.cynora.sokakdovusu;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;

public class MainActivity extends Activity {
    private GameView gameView;
    private AdManager adManager;
    private ReviewHelper reviewHelper;
    private InviteHelper inviteHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        gameView = new GameView(this);
        root.addView(gameView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        adManager = new AdManager(this);
        adManager.initializeAndAttachBanner(root);
        reviewHelper = new ReviewHelper(this);
        inviteHelper = new InviteHelper(this);

        gameView.setHostListener(new GameView.HostListener() {
            @Override
            public void onGameplayStateChanged(boolean inGameplay) {
                adManager.setBannerVisible(!inGameplay);
            }

            @Override
            public boolean isRewardedAdReady() {
                return adManager.isRewardedReady();
            }

            @Override
            public void onRequestRewardedAd() {
                adManager.showRewardedAd(new AdManager.RewardCallback() {
                    @Override
                    public void onRewardEarned(String rewardType, int rewardAmount) {
                        gameView.grantAdReward(rewardAmount);
                    }

                    @Override
                    public void onAdClosedOrUnavailable() {
                        hideSystemUI();
                    }
                });
            }

            @Override
            public void onSuggestReview() {
                NotificationHelper.requestPermissionAfterGameplay(MainActivity.this);
                reviewHelper.maybePromptReview(() -> runOnUiThread(MainActivity.this::hideSystemUI));
            }

            @Override
            public void onManualReviewClick() {
                reviewHelper.launchGooglePlayInAppReview(() -> runOnUiThread(MainActivity.this::hideSystemUI));
            }

            @Override
            public void onInviteFriendsClick(PlayerProgress progress, int highestLevel) {
                inviteHelper.openInviteHub(progress, highestLevel, new InviteHelper.InviteCallback() {
                    @Override
                    public void onCoinsEarned(int amount, String message) {
                        gameView.notifyInviteCoinsEarned(message);
                    }

                    @Override
                    public void onDialogClosed() {
                        runOnUiThread(MainActivity.this::hideSystemUI);
                    }
                });
            }

            @Override
            public void onOpenPrivacyPolicy() {
                runOnUiThread(() -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://cynorra.github.io/sokak-dovusu/privacy.html")));
                    } catch (Throwable ignored) {
                    }
                });
            }

            @Override
            public boolean isAdPrivacyOptionsRequired() {
                return adManager != null && adManager.isPrivacyOptionsRequired();
            }

            @Override
            public void onOpenAdPrivacyOptions() {
                if (adManager != null) {
                    adManager.showPrivacyOptionsForm(() -> runOnUiThread(MainActivity.this::hideSystemUI));
                }
            }
        });

        setContentView(root);
        hideSystemUI();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUI();
        NotificationHelper.cancelAllPending(this);
        if (adManager != null) adManager.onResume();
        if (gameView != null) gameView.resumeGame();
    }

    @Override
    protected void onPause() {
        if (gameView != null) gameView.pauseGame();
        if (adManager != null) adManager.onPause();
        NotificationHelper.scheduleDailyReminders(this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (adManager != null) adManager.onDestroy();
        if (gameView != null) gameView.destroyGame();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (gameView != null && gameView.handleBackPressed()) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUI();
    }

    private void hideSystemUI() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            @SuppressWarnings("deprecation")
            int flags = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }
}
