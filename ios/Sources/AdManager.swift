import UIKit
import AppTrackingTransparency
import GoogleMobileAds
import UserMessagingPlatform

final class AdManager: NSObject, GADFullScreenContentDelegate {
    private weak var rootVC: UIViewController?
    private var bannerView: GADBannerView?
    private var rewardedAd: GADRewardedAd?
    private var rewardedInterstitialAd: GADRewardedInterstitialAd?
    private var isLoadingRewarded = false
    private var isLoadingRewardedInterstitial = false
    private var started = false
    private var onRewardDismiss: (() -> Void)?

    init(rootViewController: UIViewController) {
        self.rootVC = rootViewController
        super.init()
    }

    var isPrivacyOptionsRequired: Bool {
        UMPConsentInformation.sharedInstance.privacyOptionsRequirementStatus == .required
    }

    func attachBannerAndStart() {
        guard let vc = rootVC else { return }
        let banner = GADBannerView(adSize: GADAdSizeBanner)
        banner.adUnitID = AdConfig.bannerUnitId
        banner.rootViewController = vc
        banner.translatesAutoresizingMaskIntoConstraints = false
        vc.view.addSubview(banner)
        NSLayoutConstraint.activate([
            banner.centerXAnchor.constraint(equalTo: vc.view.centerXAnchor),
            banner.bottomAnchor.constraint(equalTo: vc.view.safeAreaLayoutGuide.bottomAnchor)
        ])
        self.bannerView = banner

        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { [weak self] in
            self?.requestUmpThenAttAndStartAds()
        }
    }

    private func requestUmpThenAttAndStartAds() {
        guard let vc = rootVC else { return }
        let params = UMPRequestParameters()
        UMPConsentInformation.sharedInstance.requestConsentInfoUpdate(with: params) { [weak self] _ in
            UMPConsentForm.loadAndPresentIfRequired(from: vc) { [weak self] _ in
                self?.requestTrackingThenStartAds()
            }
        }
        if UMPConsentInformation.sharedInstance.canRequestAds {
            requestTrackingThenStartAds()
        }
    }

    private func requestTrackingThenStartAds() {
        if #available(iOS 14, *) {
            ATTrackingManager.requestTrackingAuthorization { [weak self] _ in
                DispatchQueue.main.async {
                    self?.startMobileAdsOnce()
                }
            }
        } else {
            startMobileAdsOnce()
        }
    }

    private func startMobileAdsOnce() {
        guard !started else { return }
        guard UMPConsentInformation.sharedInstance.canRequestAds else { return }
        started = true
        GADMobileAds.sharedInstance().start { [weak self] _ in
            DispatchQueue.main.async {
                self?.bannerView?.load(GADRequest())
                self?.loadRewarded()
                self?.loadRewardedInterstitial()
            }
        }
    }

    func showPrivacyOptionsForm() {
        guard let vc = rootVC else { return }
        UMPConsentForm.presentPrivacyOptionsForm(from: vc) { _ in }
    }

    func setBannerVisible(_ visible: Bool) {
        DispatchQueue.main.async { [weak self] in
            self?.bannerView?.isHidden = !visible
        }
    }

    func loadRewarded() {
        guard !isLoadingRewarded, rewardedAd == nil else { return }
        isLoadingRewarded = true
        GADRewardedAd.load(withAdUnitID: AdConfig.rewardedUnitId, request: GADRequest()) { [weak self] ad, _ in
            self?.isLoadingRewarded = false
            self?.rewardedAd = ad
            self?.rewardedAd?.fullScreenContentDelegate = self
        }
    }

    func showRewarded(onReward: @escaping () -> Void, onUnavailable: @escaping () -> Void) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self, let vc = self.rootVC, let ad = self.rewardedAd else {
                self?.loadRewarded()
                onUnavailable()
                return
            }
            self.rewardedAd = nil
            self.onRewardDismiss = { [weak self] in
                self?.loadRewarded()
            }
            ad.present(fromRootViewController: vc) {
                onReward()
            }
        }
    }

    func loadRewardedInterstitial() {
        guard !isLoadingRewardedInterstitial, rewardedInterstitialAd == nil else { return }
        isLoadingRewardedInterstitial = true
        GADRewardedInterstitialAd.load(withAdUnitID: AdConfig.rewardedInterstitialUnitId, request: GADRequest()) { [weak self] ad, _ in
            self?.isLoadingRewardedInterstitial = false
            self?.rewardedInterstitialAd = ad
            self?.rewardedInterstitialAd?.fullScreenContentDelegate = self
        }
    }

    func showRewardedInterstitial(onReward: @escaping () -> Void, onUnavailable: @escaping () -> Void) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self, let vc = self.rootVC, let ad = self.rewardedInterstitialAd else {
                self?.loadRewardedInterstitial()
                onUnavailable()
                return
            }
            self.rewardedInterstitialAd = nil
            self.onRewardDismiss = { [weak self] in
                self?.loadRewardedInterstitial()
            }
            ad.present(fromRootViewController: vc) {
                onReward()
            }
        }
    }

    func adDidDismissFullScreenContent(_ ad: GADFullScreenPresentingAd) {
        onRewardDismiss?()
        onRewardDismiss = nil
    }

    func ad(_ ad: GADFullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        onRewardDismiss?()
        onRewardDismiss = nil
    }
}
