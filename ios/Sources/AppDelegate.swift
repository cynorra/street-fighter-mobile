import UIKit

@main
class AppDelegate: UIResponder, UIApplicationDelegate {
    var window: UIWindow?

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?
    ) -> Bool {
        NotificationHelper.shared.clearPendingAndDelivered()
        let win = UIWindow(frame: UIScreen.main.bounds)
        win.rootViewController = GameViewController()
        win.makeKeyAndVisible()
        self.window = win
        return true
    }

    func applicationWillEnterForeground(_ application: UIApplication) {
        NotificationHelper.shared.clearPendingAndDelivered()
    }

    func applicationDidEnterBackground(_ application: UIApplication) {
        NotificationHelper.shared.scheduleDailyReminders()
    }
}
