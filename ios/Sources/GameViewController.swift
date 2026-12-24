import UIKit
import StoreKit

final class GameViewController: UIViewController, GameViewDelegate {
    private var gameView: GameView!
    private var adManager: AdManager!

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        gameView = GameView(frame: view.bounds)
        gameView.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        gameView.delegate = self
        view.addSubview(gameView)

        adManager = AdManager(rootViewController: self)
        adManager.attachBannerAndStart()
    }

    override var prefersStatusBarHidden: Bool { true }
    override var supportedInterfaceOrientations: UIInterfaceOrientationMask { .landscape }

    func gameDidToggleBanner(visible: Bool) {
        adManager.setBannerVisible(visible)
    }

    func gameDidRequestRewardedAd(onReward: @escaping () -> Void) {
        adManager.showRewarded(onReward: onReward, onUnavailable: {})
    }

    func gameDidRequestRewardedInterstitial(onReward: @escaping () -> Void) {
        adManager.showRewardedInterstitial(onReward: onReward, onUnavailable: {})
    }

    func gameDidRequestInvite(code: String) {
        let tr = PlayerProgress.shared.isTurkish
        let msg = tr
            ? "Sokak Dövüşü: Şehir Efsanesi oynuyorum! Davet kodum: \(code) — İndir: \(AdConfig.appStoreShareUrl)"
            : "I'm playing Street Fight: Urban Brawl! Invite code: \(code) — Play: \(AdConfig.appStoreShareUrl)"
        let avc = UIActivityViewController(activityItems: [msg], applicationActivities: nil)
        avc.popoverPresentationController?.sourceView = view
        present(avc, animated: true)
    }

    func gameDidRequestReview() {
        if let scene = view.window?.windowScene {
            SKStoreReviewController.requestReview(in: scene)
        }
    }

    func gameDidRequestPrivacyPolicy() {
        if let url = URL(string: AdConfig.privacyPolicyUrl) {
            UIApplication.shared.open(url)
        }
    }
}
