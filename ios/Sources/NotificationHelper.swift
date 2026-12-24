import Foundation
import UserNotifications

final class NotificationHelper {
    static let shared = NotificationHelper()
    private let center = UNUserNotificationCenter.current()
    private let askedKey = "ios_asked_notif_perm"

    private init() {}

    func requestPermissionAfterGameplay() {
        let d = UserDefaults.standard
        if d.bool(forKey: askedKey) { return }
        d.set(true, forKey: askedKey)
        center.requestAuthorization(options: [.alert, .sound, .badge]) { [weak self] granted, _ in
            if granted {
                self?.scheduleDailyReminders()
            }
        }
    }

    func clearPendingAndDelivered() {
        center.removeAllPendingNotificationRequests()
        center.removeAllDeliveredNotifications()
    }

    func scheduleDailyReminders() {
        center.getNotificationSettings { [weak self] settings in
            guard settings.authorizationStatus == .authorized else { return }
            self?.clearPendingAndDelivered()

            let tr = PlayerProgress.shared.isTurkish
            self?.scheduleOne(
                id: "sokak_day1",
                delaySeconds: 24 * 3600,
                title: tr ? "🎁 Günlük Ödülün Hazır!" : "🎁 Daily Reward Ready!",
                body: tr ? "7 günlük seri ödülünü kap, altınlarını katla!" : "Claim your 7-day streak bonus and grab free coins!"
            )
            self?.scheduleOne(
                id: "sokak_day2",
                delaySeconds: 48 * 3600,
                title: tr ? "🔥 Serini Bozma!" : "🔥 Keep Your Streak Alive!",
                body: tr ? "Yeni günlük ödül ve görevler seni bekliyor!" : "Your next daily reward and fresh combat quests are ready!"
            )
            self?.scheduleOne(
                id: "sokak_day4",
                delaySeconds: 96 * 3600,
                title: tr ? "🥊 Sokaklar Seni Bekliyor!" : "🥊 The Streets Miss You!",
                body: tr ? "Kaan ve dövüşçülerin hazır — kombonu konuştur!" : "Kaan and your fighters are ready — unleash your combos!"
            )
        }
    }

    private func scheduleOne(id: String, delaySeconds: TimeInterval, title: String, body: String) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: delaySeconds, repeats: false)
        let req = UNNotificationRequest(identifier: id, content: content, trigger: trigger)
        center.add(req, withCompletionHandler: nil)
    }
}
