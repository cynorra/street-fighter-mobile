package com.cynora.sokakdovusu;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

import java.util.concurrent.atomic.AtomicBoolean;

public class AdManager {
    public static final String BANNER_AD_UNIT_ID = "ca-app-pub-4674211063760769/6531898419";
    public static final String REWARDED_AD_UNIT_ID = "ca-app-pub-4674211063760769/8717234745";

    public interface RewardCallback {
        void onRewardEarned(String rewardType, int rewardAmount);
        void onAdClosedOrUnavailable();
    }

    private final Activity activity;
    private final AtomicBoolean isMobileAdsInitialized = new AtomicBoolean(false);
    private ConsentInformation consentInformation;
    private AdView bannerView;
    private RewardedAd rewardedAd;
    private boolean isLoadingRewarded = false;
    private boolean bannerAllowed = true;

    public AdManager(Activity activity) {
        this.activity = activity;
    }

    public void initializeAndAttachBanner(FrameLayout rootContainer) {
        bannerView = new AdView(activity);
        bannerView.setAdUnitId(BANNER_AD_UNIT_ID);
        bannerView.setAdSize(AdSize.BANNER);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        );
        rootContainer.addView(bannerView, params);
        bannerView.setVisibility(bannerAllowed ? View.VISIBLE : View.GONE);

        requestConsentAndInitializeAds();
    }

    private void requestConsentAndInitializeAds() {
        try {
            ConsentRequestParameters params = new ConsentRequestParameters.Builder().build();
            consentInformation = UserMessagingPlatform.getConsentInformation(activity);
            consentInformation.requestConsentInfoUpdate(
                    activity,
                    params,
                    () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(
                            activity,
                            loadAndShowError -> {
                                if (consentInformation.canRequestAds()) {
                                    initializeMobileAdsOnce();
                                }
                            }
                    ),
                    requestConsentError -> {
                        if (consentInformation == null || consentInformation.canRequestAds()) {
                            initializeMobileAdsOnce();
                        }
                    }
            );
            if (consentInformation.canRequestAds()) {
                initializeMobileAdsOnce();
            }
        } catch (Throwable ignored) {
            initializeMobileAdsOnce();
        }
    }

    private void initializeMobileAdsOnce() {
        if (isMobileAdsInitialized.getAndSet(true)) return;
        new Thread(() -> MobileAds.initialize(activity, initializationStatus ->
                activity.runOnUiThread(() -> {
                    loadBanner();
                    loadRewardedAd();
                })
        )).start();
    }

    private void loadBanner() {
        if (bannerView == null) return;
        bannerView.loadAd(new AdRequest.Builder().build());
    }

    public void setBannerVisible(boolean visible) {
        bannerAllowed = visible;
        activity.runOnUiThread(() -> {
            if (bannerView != null) {
                bannerView.setVisibility(bannerAllowed ? View.VISIBLE : View.GONE);
            }
        });
    }

    public boolean isRewardedReady() {
        return rewardedAd != null;
    }

    public void loadRewardedAd() {
        if (isLoadingRewarded || rewardedAd != null) return;
        isLoadingRewarded = true;
        RewardedAd.load(activity, REWARDED_AD_UNIT_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull RewardedAd ad) {
                rewardedAd = ad;
                isLoadingRewarded = false;
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                rewardedAd = null;
                isLoadingRewarded = false;
            }
        });
    }

    public void showRewardedAd(RewardCallback callback) {
        activity.runOnUiThread(() -> {
            if (rewardedAd == null) {
                loadRewardedAd();
                if (callback != null) callback.onAdClosedOrUnavailable();
                return;
            }
            RewardedAd adToShow = rewardedAd;
            rewardedAd = null;

            adToShow.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override
                public void onAdDismissedFullScreenContent() {
                    loadRewardedAd();
                    if (callback != null) callback.onAdClosedOrUnavailable();
                }

                @Override
                public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                    loadRewardedAd();
                    if (callback != null) callback.onAdClosedOrUnavailable();
                }
            });

            adToShow.show(activity, rewardItem -> {
                if (callback != null) {
                    callback.onRewardEarned(rewardItem.getType(), Math.max(1, rewardItem.getAmount()));
                }
            });
        });
    }

    public boolean isPrivacyOptionsRequired() {
        return consentInformation != null
                && consentInformation.getPrivacyOptionsRequirementStatus()
                == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
    }

    public void showPrivacyOptionsForm(Runnable onDismiss) {
        activity.runOnUiThread(() -> {
            try {
                UserMessagingPlatform.showPrivacyOptionsForm(activity, formError -> {
                    if (onDismiss != null) onDismiss.run();
                });
            } catch (Throwable ignored) {
                if (onDismiss != null) onDismiss.run();
            }
        });
    }

    public void onResume() {
        if (bannerView != null) bannerView.resume();
    }

    public void onPause() {
        if (bannerView != null) bannerView.pause();
    }

    public void onDestroy() {
        if (bannerView != null) {
            bannerView.destroy();
            bannerView = null;
        }
        rewardedAd = null;
    }
}
