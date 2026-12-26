import UIKit
import StoreKit

final class GameViewController: UIViewController, GameViewDelegate {
    private var gameView: GameView!
    private var adManager: AdManager!
    private var promptedReviewThisSession = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        gameView = GameView(frame: view.bounds)
        gameView.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        gameView.delegate = self
        gameView.backdrop.frame = view.bounds
        gameView.backdrop.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(gameView.backdrop)
        view.addSubview(gameView)

        adManager = AdManager(rootViewController: self)
        adManager.attachBannerAndStart()
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        SoundEngine.shared.updateMusicState()
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        SoundEngine.shared.stopMusic()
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
        if let pop = avc.popoverPresentationController {
            pop.sourceView = view
            pop.sourceRect = CGRect(x: view.bounds.midX, y: view.bounds.midY, width: 1, height: 1)
            pop.permittedArrowDirections = []
        }
        present(avc, animated: true)
    }

    func gameDidRequestReview() {
        if let scene = view.window?.windowScene {
            SKStoreReviewController.requestReview(in: scene)
        }
    }

    func gameDidFinishMatch(victory: Bool) {
        NotificationHelper.shared.requestPermissionAfterGameplay()
        guard victory, !promptedReviewThisSession else { return }
        let d = UserDefaults.standard
        let last = d.double(forKey: "ios_last_review_ts")
        let now = Date().timeIntervalSince1970
        // Apple-safe cooldown: 14 days
        guard last == 0 || (now - last) >= 14 * 24 * 3600 else { return }
        promptedReviewThisSession = true
        d.set(now, forKey: "ios_last_review_ts")
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { [weak self] in
            if let scene = self?.view.window?.windowScene {
                SKStoreReviewController.requestReview(in: scene)
            }
        }
    }

    func gameDidRequestPrivacyPolicy() {
        if let url = URL(string: AdConfig.privacyPolicyUrl) {
            UIApplication.shared.open(url)
        }
    }

    func isAdPrivacyOptionsRequired() -> Bool {
        adManager.isPrivacyOptionsRequired
    }

    func gameDidRequestAdPrivacy() {
        adManager.showPrivacyOptionsForm()
    }
}
