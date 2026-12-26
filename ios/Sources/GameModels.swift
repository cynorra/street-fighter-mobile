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
        FighterProfile(id: "kaan", nameTr: "KAAN", nameEn: "KAAN", titleTr: "Sokak Savaşçısı", titleEn: "Street Striker", price: 0, maxHp: 120, damage: 16, speed: 360, tintHex: nil),
        FighterProfile(id: "cemo_bat", nameTr: "KAYA", nameEn: "KAYA", titleTr: "Demir Sopa", titleEn: "Iron Bat", price: 0, maxHp: 135, damage: 20, speed: 345, tintHex: nil),
        FighterProfile(id: "cemo_axe", nameTr: "BARAN", nameEn: "BARAN", titleTr: "Ağır Balta", titleEn: "Heavy Axe", price: 180, maxHp: 145, damage: 24, speed: 330, tintHex: nil),
        FighterProfile(id: "kabadayi_riza", nameTr: "ARSLAN", nameEn: "ARSLAN", titleTr: "Sokak Efsanesi", titleEn: "Street Legend", price: 240, maxHp: 165, damage: 22, speed: 325, tintHex: nil),
        FighterProfile(id: "diva_sevim", nameTr: "MİRA", nameEn: "MIRA", titleTr: "Gölge Kraliçe", titleEn: "Shadow Queen", price: 300, maxHp: 120, damage: 19, speed: 430, tintHex: nil),
        FighterProfile(id: "donerci_kemal", nameTr: "VOLKAN", nameEn: "VOLKAN", titleTr: "Alev Bıçağı", titleEn: "Flame Blade", price: 360, maxHp: 155, damage: 25, speed: 345, tintHex: nil),
        FighterProfile(id: "demir_tahsin", nameTr: "DEMİR", nameEn: "IRON", titleTr: "Çelik Dev", titleEn: "Steel Titan", price: 420, maxHp: 190, damage: 26, speed: 305, tintHex: nil),
        FighterProfile(id: "patron", nameTr: "VİCTOR", nameEn: "VICTOR", titleTr: "Yeraltı Lideri", titleEn: "Underworld Boss", price: 500, maxHp: 200, damage: 28, speed: 355, tintHex: nil),
        FighterProfile(id: "bas_koruma_cenk", nameTr: "CENK", nameEn: "AXEL", titleTr: "Elit Koruma", titleEn: "Elite Guard", price: 560, maxHp: 210, damage: 27, speed: 340, tintHex: nil),
        FighterProfile(id: "cambaz_bulent", nameTr: "RÜZGAR", nameEn: "ZEPHYR", titleTr: "Gölge Cambaz", titleEn: "Shadow Acrobat", price: 620, maxHp: 145, damage: 24, speed: 460, tintHex: nil),
        FighterProfile(id: "atesci", nameTr: "ATEŞ", nameEn: "BLAZE", titleTr: "Ateş Savaşçısı", titleEn: "Pyro Striker", price: 700, maxHp: 175, damage: 30, speed: 365, tintHex: nil),
        FighterProfile(id: "kaptan_dumen", nameTr: "KAPTAN", nameEn: "CAPTAIN", titleTr: "Liman Kralı", titleEn: "Harbor King", price: 800, maxHp: 225, damage: 32, speed: 330, tintHex: nil),
        FighterProfile(id: "bombaci_yasar", nameTr: "TİMUR", nameEn: "TITAN", titleTr: "Yıkım Ustası", titleEn: "Demolition Pro", price: 880, maxHp: 215, damage: 31, speed: 320, tintHex: nil),
        FighterProfile(id: "tilki_nuri", nameTr: "TİLKİ", nameEn: "FOX", titleTr: "Hızlı Gölge", titleEn: "Swift Rogue", price: 940, maxHp: 150, damage: 27, speed: 470, tintHex: nil),
        FighterProfile(id: "balikci_hasan", nameTr: "POYRAZ", nameEn: "STORM", titleTr: "Fırtına Savaşçısı", titleEn: "Storm Brawler", price: 1020, maxHp: 205, damage: 29, speed: 350, tintHex: nil),
        FighterProfile(id: "kazanci_bekir", nameTr: "KARTAL", nameEn: "HAWK", titleTr: "Çelik Kırıcı", titleEn: "Iron Crusher", price: 1200, maxHp: 240, damage: 35, speed: 335, tintHex: nil)
    ]

    /// Regular enemies per stage, alternating by position in the wave.
    static let stageEnemies: [[String]] = [
        ["serseri", "sopali"], ["kasap", "serseri"], ["denizci", "sopali"], ["kaynakci", "sopali"],
        ["kasap", "sopali"], ["metro_garibani", "serseri"], ["guvenlik", "koruma"], ["koruma", "guvenlik"]
    ]
    /// Roster index of each stage's boss.
    static let stageBosses = [3, 5, 11, 6, 4, 9, 8, 7]

    static let arenas: [(file: String, nameTr: String, nameEn: String)] = [
        ("b1_gecekondu", "GECEKONDU", "BACK ALLEY"),
        ("b2_pazar", "SEMT PAZARI", "STREET MARKET"),
        ("b3_liman", "LİMAN", "HARBOR DOCKS"),
        ("b4_sanayi", "SANAYİ", "INDUSTRIAL ZONE"),
        ("b5a_carsi", "ÇARŞI", "GRAND BAZAAR"),
        ("b5b_metro", "METRO", "SUBWAY STATION"),
        ("b6a_plaza_lobi", "PLAZA LOBİ", "PLAZA LOBBY"),
        ("b6b_plaza_cati", "PLAZA ÇATI", "ROOFTOP FINAL")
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
        if idx <= 1 { return true }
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
