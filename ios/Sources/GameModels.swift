import Foundation

struct FighterProfile {
    let id: String
    let nameTr: String
    let nameEn: String
    let titleTr: String
    let titleEn: String
    let price: Int
    let maxHp: Int
    let damage: Int
    let speed: CGFloat
    let tintHex: UInt32?

    func displayName(tr: Bool) -> String { tr ? nameTr : nameEn }
    func displayTitle(tr: Bool) -> String { tr ? titleTr : titleEn }

    static let roster: [FighterProfile] = [
        FighterProfile(id: "kaan", nameTr: "KAAN", nameEn: "KAAN", titleTr: "Sokak Dövüşçüsü", titleEn: "Street Brawler", price: 0, maxHp: 120, damage: 16, speed: 340, tintHex: nil),
        FighterProfile(id: "diger_keko_1", nameTr: "TARIK", nameEn: "JAX", titleTr: "Sopa Ustası", titleEn: "Bat Striker", price: 350, maxHp: 135, damage: 18, speed: 350, tintHex: nil),
        FighterProfile(id: "siyah_keko", nameTr: "DEMİR", nameEn: "VEX", titleTr: "Gölge Dövüşçü", titleEn: "Shadow Striker", price: 650, maxHp: 150, damage: 21, speed: 360, tintHex: nil),
        FighterProfile(id: "boks", nameTr: "KAYA", nameEn: "TITAN", titleTr: "Ağır Siklet", titleEn: "Heavyweight", price: 1000, maxHp: 180, damage: 24, speed: 325, tintHex: nil),
        FighterProfile(id: "karateci", nameTr: "ARDA", nameEn: "RYUJI", titleTr: "Karate Ustası", titleEn: "Karate Master", price: 1400, maxHp: 160, damage: 26, speed: 380, tintHex: nil),
        FighterProfile(id: "kickbokscu", nameTr: "MERT", nameEn: "STRIKER", titleTr: "Kickboksçu", titleEn: "Kickboxer", price: 1850, maxHp: 170, damage: 28, speed: 390, tintHex: nil),
        FighterProfile(id: "siyah_keko_2", nameTr: "YİĞİT", nameEn: "BLADE", titleTr: "Gece Savaşçısı", titleEn: "Night Bruiser", price: 2400, maxHp: 190, damage: 31, speed: 375, tintHex: nil),
        FighterProfile(id: "boss_diger_keko", nameTr: "BARON", nameEn: "KINGPIN", titleTr: "Sokak Efsanesi", titleEn: "Street Legend", price: 3200, maxHp: 240, damage: 36, speed: 360, tintHex: nil),
        FighterProfile(id: "kaan", nameTr: "BORA", nameEn: "BLAZE", titleTr: "Alev Yumruk", titleEn: "Flame Fist", price: 4000, maxHp: 210, damage: 34, speed: 400, tintHex: 0xFF6B35),
        FighterProfile(id: "karateci", nameTr: "KENAN", nameEn: "STORM", titleTr: "Fırtına Tekme", titleEn: "Storm Kick", price: 4800, maxHp: 220, damage: 36, speed: 410, tintHex: 0x38BDF8),
        FighterProfile(id: "boks", nameTr: "ASLAN", nameEn: "CRUSHER", titleTr: "Demir Yumruk", titleEn: "Iron Knuckle", price: 5600, maxHp: 260, damage: 39, speed: 345, tintHex: 0xF59E0B),
        FighterProfile(id: "kickbokscu", nameTr: "EMRE", nameEn: "VIPER", titleTr: "Hızlı Gölge", titleEn: "Swift Viper", price: 6500, maxHp: 230, damage: 41, speed: 425, tintHex: 0x22C55E),
        FighterProfile(id: "siyah_keko", nameTr: "KURT", nameEn: "WOLF", titleTr: "Gece Kurdu", titleEn: "Night Wolf", price: 7500, maxHp: 255, damage: 43, speed: 395, tintHex: 0xA855F7),
        FighterProfile(id: "diger_keko_1", nameTr: "TOLGA", nameEn: "SPIKE", titleTr: "Çelik Sopa", titleEn: "Steel Bat", price: 8500, maxHp: 270, damage: 46, speed: 385, tintHex: 0xEF4444),
        FighterProfile(id: "siyah_keko_2", nameTr: "ALP", nameEn: "PHANTOM", titleTr: "Hayalet Dövüşçü", titleEn: "Ghost Fighter", price: 9800, maxHp: 285, damage: 49, speed: 415, tintHex: 0x06B6D4),
        FighterProfile(id: "boss_diger_keko", nameTr: "KAĞAN", nameEn: "EMPEROR", titleTr: "Şehir Kralı", titleEn: "City Emperor", price: 12000, maxHp: 330, damage: 55, speed: 395, tintHex: 0xFACC15)
    ]

    static let stageEnemies: [String] = [
        "diger_keko_1", "siyah_keko", "denizci", "kaynakci",
        "kasap", "metro_garibani", "guvenlik", "koruma"
    ]

    static let arenas: [(file: String, nameTr: String, nameEn: String)] = [
        ("b1_gecekondu", "GECEKONDU", "BACK ALLEY"),
        ("b2_iskele", "İSKELE", "HARBOR DOCK"),
        ("b3_sanayi", "SANAYİ", "INDUSTRIAL ZONE"),
        ("b4_pazar", "SEMT PAZARI", "NIGHT MARKET"),
        ("b5_metro", "METRO İSTASYONU", "SUBWAY STATION"),
        ("b5b_metro_ici", "METRO VAGONU", "METRO TRAIN"),
        ("b6_plaza", "PLAZA GİRİŞİ", "PLAZA LOBBY"),
        ("b6b_plaza_cati", "PLAZA ÇATISI", "SKYLINE ROOFTOP")
    ]
}

final class PlayerProgress {
    static let shared = PlayerProgress()
    private let d = UserDefaults.standard

    var coins: Int {
        get { d.object(forKey: "coins") == nil ? 150 : d.integer(forKey: "coins") }
        set { d.set(max(0, newValue), forKey: "coins") }
    }
    var selectedFighter: Int {
        get { d.integer(forKey: "selected_fighter") }
        set { d.set(max(0, min(FighterProfile.roster.count - 1, newValue)), forKey: "selected_fighter") }
    }
    var unlockedLevel: Int {
        get { max(1, d.integer(forKey: "unlocked_level")) }
        set { d.set(max(1, min(8, newValue)), forKey: "unlocked_level") }
    }
    var soundEnabled: Bool {
        get { d.object(forKey: "sound") == nil ? true : d.bool(forKey: "sound") }
        set { d.set(newValue, forKey: "sound") }
    }
    var musicEnabled: Bool {
        get { d.object(forKey: "music") == nil ? true : d.bool(forKey: "music") }
        set { d.set(newValue, forKey: "music") }
    }
    var isTurkish: Bool {
        get {
            if d.object(forKey: "is_tr") != nil { return d.bool(forKey: "is_tr") }
            return Locale.preferredLanguages.first?.lowercased().hasPrefix("tr") == true
        }
        set { d.set(newValue, forKey: "is_tr") }
    }
    var totalKills: Int {
        get { d.integer(forKey: "q_kills") }
        set { d.set(newValue, forKey: "q_kills") }
    }
    var bestCombo: Int {
        get { d.integer(forKey: "q_combo") }
        set { d.set(max(bestCombo, newValue), forKey: "q_combo") }
    }
    var bossesDefeated: Int {
        get { d.integer(forKey: "q_boss") }
        set { d.set(newValue, forKey: "q_boss") }
    }

    func isFighterUnlocked(_ idx: Int) -> Bool {
        if idx == 0 { return true }
        return d.bool(forKey: "fighter_\(idx)")
    }
    func unlockFighter(_ idx: Int) { d.set(true, forKey: "fighter_\(idx)") }

    var dailyStreak: Int { max(1, d.integer(forKey: "daily_streak")) }
    func canClaimDaily() -> Bool {
        let last = d.double(forKey: "daily_last")
        return Date().timeIntervalSince1970 - last > 20 * 3600
    }
    func claimDaily() -> Int {
        let reward = 50 + dailyStreak * 25
        coins += reward
        d.set(Date().timeIntervalSince1970, forKey: "daily_last")
        d.set((dailyStreak % 7) + 1, forKey: "daily_streak")
        return reward
    }

    var inviteCode: String {
        if let c = d.string(forKey: "invite_code"), !c.isEmpty { return c }
        let code = String(format: "FURY-%04d", Int.random(in: 1000...9999))
        d.set(code, forKey: "invite_code")
        return code
    }
}
