import UIKit
import StoreKit

enum GameScreen {
    case menu, map, fighters, shop, quests, settings, playing, paused, victory, defeat
}

struct Brawler {
    var x: CGFloat
    var y: CGFloat
    var hp: Int
    var maxHp: Int
    var damage: Int
    var speed: CGFloat
    var sprite: String
    var facingRight: Bool = true
    var isBoss: Bool = false
    var attackTimer: CGFloat = 0
    var dashTimer: CGFloat = 0
    var dashCooldown: CGFloat = 0
    var hurtTimer: CGFloat = 0
    var animTime: CGFloat = 0
    var aiCooldown: CGFloat = 0.6
}

struct Pickup {
    var x: CGFloat
    var y: CGFloat
    var isHeart: Bool
    var life: CGFloat = 10
}

struct Spark {
    var x: CGFloat
    var y: CGFloat
    var vx: CGFloat
    var vy: CGFloat
    var life: CGFloat
    var color: UIColor
}

protocol GameViewDelegate: AnyObject {
    func gameDidToggleBanner(visible: Bool)
    func gameDidRequestRewardedAd(onReward: @escaping () -> Void)
    func gameDidRequestRewardedInterstitial(onReward: @escaping () -> Void)
    func gameDidRequestInvite(code: String)
    func gameDidRequestReview()
    func gameDidRequestPrivacyPolicy()
}

final class GameView: UIView {
    weak var delegate: GameViewDelegate?
    private var displayLink: CADisplayLink?
    private var lastTs: CFTimeInterval = 0

    private var screen: GameScreen = .menu
    private var currentStage: Int = 0
    private var wave: Int = 1
    private var maxWaves: Int = 10
    private var fighterPage: Int = 0

    private var player = Brawler(x: 240, y: 460, hp: 120, maxHp: 120, damage: 16, speed: 340, sprite: "kaan")
    private var enemies: [Brawler] = []
    private var pickups: [Pickup] = []
    private var sparks: [Spark] = []
    private var rage: CGFloat = 0
    private var combo: Int = 0
    private var comboTimer: CGFloat = 0
    private var shockwaveRadius: CGFloat = 0
    private var flashAlpha: CGFloat = 0
    private var toastText: String = ""
    private var toastTimer: CGFloat = 0

    // Touch controls
    private var joyTouch: UITouch?
    private var joyDir: CGPoint = .zero
    private var buttons: [(rect: CGRect, action: () -> Void)] = []

    override init(frame: CGRect) {
        super.init(frame: frame)
        isMultipleTouchEnabled = true
        backgroundColor = .black
        startLoop()
    }

    required init?(coder: NSCoder) { fatalError() }

    private func startLoop() {
        displayLink = CADisplayLink(target: self, selector: #selector(tick(_:)))
        displayLink?.add(to: .main, forMode: .common)
    }

    deinit { displayLink?.invalidate() }

    private var tr: Bool { PlayerProgress.shared.isTurkish }

    @objc private func tick(_ link: CADisplayLink) {
        let dt = lastTs == 0 ? 0.016 : min(0.05, CGFloat(link.timestamp - lastTs))
        lastTs = link.timestamp
        if toastTimer > 0 { toastTimer -= dt }
        if screen == .playing { updatePlaying(dt) }
        setNeedsDisplay()
    }

    private func startStage(_ idx: Int) {
        currentStage = max(0, min(7, idx))
        wave = 1
        let prof = FighterProfile.roster[PlayerProgress.shared.selectedFighter]
        player = Brawler(x: bounds.width * 0.2, y: bounds.height * 0.68, hp: prof.maxHp, maxHp: prof.maxHp, damage: prof.damage, speed: prof.speed, sprite: prof.id)
        enemies.removeAll()
        pickups.removeAll()
        sparks.removeAll()
        rage = 25
        combo = 0
        spawnWave()
        screen = .playing
        delegate?.gameDidToggleBanner(visible: false)
    }

    private func spawnWave() {
        enemies.removeAll()
        let isBossWave = (wave == maxWaves)
        let count = isBossWave ? 2 : min(4, 2 + wave / 3)
        let enemySprite = FighterProfile.stageEnemies[currentStage % FighterProfile.stageEnemies.count]
        for i in 0..<count {
            let boss = isBossWave && i == 0
            let hp = boss ? (180 + currentStage * 60) : (60 + currentStage * 18 + wave * 6)
            let dmg = boss ? (18 + currentStage * 3) : (8 + currentStage * 2)
            let e = Brawler(
                x: bounds.width * 0.72 + CGFloat(i) * 70,
                y: bounds.height * (0.58 + CGFloat(i % 3) * 0.08),
                hp: hp, maxHp: hp, damage: dmg, speed: boss ? 160 : 145,
                sprite: boss ? "boss_diger_keko" : enemySprite,
                facingRight: false, isBoss: boss
            )
            enemies.append(e)
        }
    }

    private func updatePlaying(_ dt: CGFloat) {
        player.animTime += dt
        if player.attackTimer > 0 { player.attackTimer -= dt }
        if player.hurtTimer > 0 { player.hurtTimer -= dt }
        if player.dashCooldown > 0 { player.dashCooldown -= dt }
        if player.dashTimer > 0 {
            player.dashTimer -= dt
            player.x += (player.facingRight ? 1 : -1) * player.speed * 2.2 * dt
        } else {
            player.x += joyDir.x * player.speed * dt
            player.y += joyDir.y * player.speed * 0.65 * dt
            if abs(joyDir.x) > 0.1 { player.facingRight = joyDir.x > 0 }
        }
        player.x = max(48, min(bounds.width - 48, player.x))
        player.y = max(bounds.height * 0.50, min(bounds.height * 0.86, player.y))

        if comboTimer > 0 {
            comboTimer -= dt
            if comboTimer <= 0 { combo = 0 }
        }
        if shockwaveRadius > 0 {
            shockwaveRadius += 720 * dt
            if shockwaveRadius > bounds.width * 0.8 { shockwaveRadius = 0 }
        }
        if flashAlpha > 0 { flashAlpha = max(0, flashAlpha - dt * 2.4) }

        // Update enemies
        for i in enemies.indices {
            enemies[i].animTime += dt
            if enemies[i].hurtTimer > 0 { enemies[i].hurtTimer -= dt; continue }
            let dx = player.x - enemies[i].x
            let dy = player.y - enemies[i].y
            let dist = hypot(dx, dy)
            enemies[i].facingRight = dx >= 0
            if dist > 68 {
                enemies[i].x += (dx / max(1, dist)) * enemies[i].speed * dt
                enemies[i].y += (dy / max(1, dist)) * enemies[i].speed * 0.65 * dt
            } else {
                enemies[i].aiCooldown -= dt
                if enemies[i].aiCooldown <= 0 {
                    enemies[i].aiCooldown = 1.05
                    enemies[i].attackTimer = 0.25
                    if player.dashTimer <= 0 {
                        player.hp -= enemies[i].damage
                        player.hurtTimer = 0.22
                        combo = 0
                        if player.hp <= 0 {
                            player.hp = 0
                            screen = .defeat
                            delegate?.gameDidToggleBanner(visible: true)
                            return
                        }
                    }
                }
            }
        }

        // Update pickups
        for i in (0..<pickups.count).reversed() {
            pickups[i].life -= dt
            if hypot(pickups[i].x - player.x, pickups[i].y - player.y) < 55 {
                if pickups[i].isHeart {
                    player.hp = min(player.maxHp, player.hp + 25)
                } else {
                    PlayerProgress.shared.coins += 15
                }
                pickups.remove(at: i)
            } else if pickups[i].life <= 0 {
                pickups.remove(at: i)
            }
        }

        // Sparks
        for i in (0..<sparks.count).reversed() {
            sparks[i].x += sparks[i].vx * dt
            sparks[i].y += sparks[i].vy * dt
            sparks[i].life -= dt
            if sparks[i].life <= 0 { sparks.remove(at: i) }
        }

        if enemies.isEmpty {
            if wave < maxWaves {
                wave += 1
                spawnWave()
            } else {
                PlayerProgress.shared.coins += 120 + currentStage * 40
                if currentStage + 1 >= PlayerProgress.shared.unlockedLevel {
                    PlayerProgress.shared.unlockedLevel = min(8, currentStage + 2)
                }
                screen = .victory
                delegate?.gameDidToggleBanner(visible: true)
            }
        }
    }

    private func performAttack(mult: CGFloat, range: CGFloat, isUlti: Bool = false) {
        if isUlti {
            guard rage >= 100 else { return }
            rage = 0
            shockwaveRadius = 30
            flashAlpha = 0.6
        }
        player.attackTimer = 0.24
        let baseDmg = Int(CGFloat(player.damage) * mult)
        for i in (0..<enemies.count).reversed() {
            let dx = enemies[i].x - player.x
            let dy = abs(enemies[i].y - player.y)
            let inDir = isUlti || (player.facingRight ? dx > -20 : dx < 20)
            if abs(dx) < range && dy < (isUlti ? 180 : 75) && inDir {
                enemies[i].hp -= baseDmg
                enemies[i].hurtTimer = 0.25
                enemies[i].x += (dx >= 0 ? 1 : -1) * (isUlti ? 75 : 26)
                combo += 1
                comboTimer = 2.6
                PlayerProgress.shared.bestCombo = combo
                rage = min(100, rage + (isUlti ? 0 : 12))
                for _ in 0..<(isUlti ? 14 : 6) {
                    sparks.append(Spark(x: enemies[i].x, y: enemies[i].y - 36, vx: CGFloat.random(in: -220...220), vy: CGFloat.random(in: -220...120), life: 0.3, color: isUlti ? .orange : .yellow))
                }
                if enemies[i].hp <= 0 {
                    let dead = enemies.remove(at: i)
                    PlayerProgress.shared.totalKills += 1
                    if dead.isBoss { PlayerProgress.shared.bossesDefeated += 1 }
                    pickups.append(Pickup(x: dead.x, y: dead.y, isHeart: Int.random(in: 0...4) == 0))
                }
            }
        }
    }

    private func performDash() {
        guard player.dashCooldown <= 0 else { return }
        player.dashTimer = 0.22
        player.dashCooldown = 1.1
    }

    // MARK: - Drawing
    override func draw(_ rect: CGRect) {
        guard let ctx = UIGraphicsGetCurrentContext() else { return }
        buttons.removeAll()
        let w = rect.width, h = rect.height

        let arenaFile = FighterProfile.arenas[currentStage % FighterProfile.arenas.count].file
        if let bg = SpriteAtlas.shared.arenaImage(named: arenaFile) {
            bg.draw(in: rect)
        } else {
            UIColor(red: 0.14, green: 0.10, blue: 0.22, alpha: 1).setFill()
            ctx.fill(rect)
        }

        switch screen {
        case .menu: drawMenu(ctx, w: w, h: h)
        case .map: drawMap(ctx, w: w, h: h)
        case .fighters: drawFighters(ctx, w: w, h: h)
        case .shop: drawShop(ctx, w: w, h: h)
        case .quests: drawQuests(ctx, w: w, h: h)
        case .settings: drawSettings(ctx, w: w, h: h)
        case .playing, .paused, .victory, .defeat:
            drawGameplay(ctx, w: w, h: h)
            if screen != .playing { drawOverlay(ctx, w: w, h: h) }
        }

        if toastTimer > 0 && !toastText.isEmpty {
            let box = CGRect(x: w * 0.25, y: h * 0.12, width: w * 0.5, height: 38)
            drawPill(ctx, rect: box, fill: UIColor.black.withAlphaComponent(0.8), title: toastText, fontSize: 15)
        }
    }

    private func drawMenu(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        drawButton(ctx, rect: CGRect(x: 20, y: 18, width: 170, height: 42), color: .systemTeal, title: tr ? "DAVET (+200 K)" : "INVITE (+200 K)") {
            self.delegate?.gameDidRequestInvite(code: PlayerProgress.shared.inviteCode)
        }
        let dot = PlayerProgress.shared.canClaimDaily() ? " •" : ""
        drawButton(ctx, rect: CGRect(x: 202, y: 18, width: 190, height: 42), color: .systemOrange, title: (tr ? "GÜNLÜK & GÖREV" : "DAILY & QUESTS") + dot) {
            self.screen = .quests
        }

        drawCenteredText(tr ? "SOKAK DÖVÜŞÜ" : "STREET FIGHT", in: CGRect(x: 20, y: h * 0.18, width: w * 0.54, height: 64), size: 42, color: .systemYellow)
        drawCenteredText(tr ? "Şehir Efsanesi" : "Urban Brawl", in: CGRect(x: 20, y: h * 0.34, width: w * 0.54, height: 32), size: 20, color: .white)

        if let hero = SpriteAtlas.shared.frameImage(sheetName: FighterProfile.roster[PlayerProgress.shared.selectedFighter].id, index: 0) {
            hero.draw(in: CGRect(x: w * 0.18, y: h * 0.45, width: 120, height: 150))
        }

        let bx = w * 0.62, bw = w * 0.32, bh: CGFloat = 46, gap: CGFloat = 10
        let items: [(String, UIColor, () -> Void)] = [
            (tr ? "OYNA" : "PLAY", .systemGreen, { self.startStage(PlayerProgress.shared.unlockedLevel - 1) }),
            (tr ? "HARİTA" : "MAP", .systemBlue, { self.screen = .map }),
            (tr ? "DÖVÜŞÇÜLER" : "FIGHTERS", .systemPink, { self.screen = .fighters }),
            (tr ? "MAĞAZA" : "SHOP", .systemOrange, { self.screen = .shop }),
            (tr ? "AYARLAR" : "SETTINGS", .systemPurple, { self.screen = .settings })
        ]
        for (idx, it) in items.enumerated() {
            drawButton(ctx, rect: CGRect(x: bx, y: h * 0.16 + CGFloat(idx) * (bh + gap), width: bw, height: bh), color: it.1, title: it.0, action: it.2)
        }
        drawCenteredText("v3.3.1", in: CGRect(x: w - 90, y: h - 30, width: 80, height: 22), size: 13, color: UIColor.white.withAlphaComponent(0.75))
    }

    private func drawMap(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        drawBackHeader(ctx, w: w, title: tr ? "HARİTA (8 ARENA)" : "MAP (8 ARENAS)")
        let cols = 4, cw = (w - 100) / 4, ch: CGFloat = 90
        for i in 0..<8 {
            let r = i / cols, c = i % cols
            let unlocked = i < PlayerProgress.shared.unlockedLevel
            let ar = FighterProfile.arenas[i]
            let name = "\(i + 1). " + (tr ? ar.nameTr : ar.nameEn)
            drawButton(ctx, rect: CGRect(x: 40 + CGFloat(c) * (cw + 8), y: 95 + CGFloat(r) * (ch + 16), width: cw, height: ch), color: unlocked ? .systemBlue : .darkGray, title: unlocked ? name : "🔒 \(name)") {
                if unlocked { self.startStage(i) }
            }
        }
    }

    private func drawFighters(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        drawBackHeader(ctx, w: w, title: tr ? "DÖVÜŞÇÜLER (\(fighterPage + 1)/2)" : "FIGHTERS (\(fighterPage + 1)/2)")
        drawButton(ctx, rect: CGRect(x: w - 160, y: 18, width: 140, height: 38), color: .systemIndigo, title: fighterPage == 0 ? "2/2 →" : "← 1/2") {
            self.fighterPage = 1 - self.fighterPage
        }
        let startIdx = fighterPage * 8
        let cw = (w - 100) / 4, ch: CGFloat = 105
        for j in 0..<8 {
            let idx = startIdx + j
            let prof = FighterProfile.roster[idx]
            let unlocked = PlayerProgress.shared.isFighterUnlocked(idx)
            let selected = PlayerProgress.shared.selectedFighter == idx
            let col: UIColor = selected ? .systemGreen : (unlocked ? .systemBlue : .darkGray)
            let label = unlocked ? prof.displayName(tr: tr) : "\(prof.displayName(tr: tr)) (\(prof.price)K)"
            drawButton(ctx, rect: CGRect(x: 40 + CGFloat(j % 4) * (cw + 8), y: 85 + CGFloat(j / 4) * (ch + 14), width: cw, height: ch), color: col, title: label) {
                if unlocked {
                    PlayerProgress.shared.selectedFighter = idx
                } else if PlayerProgress.shared.coins >= prof.price {
                    PlayerProgress.shared.coins -= prof.price
                    PlayerProgress.shared.unlockFighter(idx)
                    PlayerProgress.shared.selectedFighter = idx
                } else {
                    self.showToast(self.tr ? "Yetersiz Altın!" : "Not enough coins!")
                }
            }
        }
    }

    private func drawShop(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        drawBackHeader(ctx, w: w, title: (tr ? "MAĞAZA" : "SHOP") + " — \(PlayerProgress.shared.coins) K")
        drawButton(ctx, rect: CGRect(x: w * 0.22, y: h * 0.34, width: w * 0.56, height: 64), color: .systemOrange, title: tr ? "🎬 REKLAM İZLE (+150 K)" : "🎬 WATCH AD (+150 K)") {
            self.delegate?.gameDidRequestRewardedAd {
                PlayerProgress.shared.coins += 150
                self.showToast("+150 K!")
            }
        }
        drawButton(ctx, rect: CGRect(x: w * 0.22, y: h * 0.54, width: w * 0.56, height: 56), color: .systemTeal, title: tr ? "ARKADAŞINI DAVET ET (+200 K)" : "INVITE FRIENDS (+200 K)") {
            self.delegate?.gameDidRequestInvite(code: PlayerProgress.shared.inviteCode)
        }
    }

    private func drawQuests(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        drawBackHeader(ctx, w: w, title: tr ? "GÜNLÜK ÖDÜL & GÖREVLER" : "DAILY REWARD & QUESTS")
        let canDaily = PlayerProgress.shared.canClaimDaily()
        let dailyReward = 50 + PlayerProgress.shared.dailyStreak * 25
        drawButton(ctx, rect: CGRect(x: 40, y: 100, width: w * 0.44, height: 60), color: canDaily ? .systemOrange : .darkGray, title: canDaily ? (tr ? "GÜN \(PlayerProgress.shared.dailyStreak) AL (+\(dailyReward) K)" : "CLAIM DAY \(PlayerProgress.shared.dailyStreak) (+\(dailyReward) K)") : (tr ? "BUGÜN ALINDI ✓" : "CLAIMED TODAY ✓")) {
            if canDaily {
                let r = PlayerProgress.shared.claimDaily()
                self.showToast("+\(r) K!")
            }
        }
        let k = PlayerProgress.shared.totalKills
        drawButton(ctx, rect: CGRect(x: w * 0.52, y: 100, width: w * 0.44, height: 60), color: k >= 10 ? .systemGreen : .darkGray, title: tr ? "10 DÜŞMAN YEN (\(min(10,k))/10)" : "DEFEAT 10 ENEMIES (\(min(10,k))/10)") {
            if PlayerProgress.shared.totalKills >= 10 {
                PlayerProgress.shared.totalKills -= 10
                PlayerProgress.shared.coins += 100
                self.showToast("+100 K!")
            }
        }
        let c = PlayerProgress.shared.bestCombo
        drawButton(ctx, rect: CGRect(x: 40, y: 180, width: w * 0.44, height: 60), color: c >= 5 ? .systemGreen : .darkGray, title: tr ? "5x KOMBO YAP (\(min(5,c))/5)" : "REACH 5x COMBO (\(min(5,c))/5)") {
            if PlayerProgress.shared.bestCombo >= 5 {
                PlayerProgress.shared.coins += 120
                self.showToast("+120 K!")
            }
        }
        let b = PlayerProgress.shared.bossesDefeated
        drawButton(ctx, rect: CGRect(x: w * 0.52, y: 180, width: w * 0.44, height: 60), color: b >= 1 ? .systemGreen : .darkGray, title: tr ? "1 BOSS YEN (\(min(1,b))/1)" : "DEFEAT 1 BOSS (\(min(1,b))/1)") {
            if PlayerProgress.shared.bossesDefeated >= 1 {
                PlayerProgress.shared.bossesDefeated -= 1
                PlayerProgress.shared.coins += 200
                self.showToast("+200 K!")
            }
        }
    }

    private func drawSettings(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        drawBackHeader(ctx, w: w, title: tr ? "AYARLAR" : "SETTINGS")
        drawButton(ctx, rect: CGRect(x: 40, y: 95, width: w * 0.44, height: 54), color: .systemBlue, title: (tr ? "SES EFEKTİ: " : "SFX SOUND: ") + (PlayerProgress.shared.soundEnabled ? "ON" : "OFF")) {
            PlayerProgress.shared.soundEnabled.toggle()
        }
        drawButton(ctx, rect: CGRect(x: w * 0.52, y: 95, width: w * 0.44, height: 54), color: .systemPurple, title: (tr ? "MÜZİK: " : "MUSIC: ") + (PlayerProgress.shared.musicEnabled ? "ON" : "OFF")) {
            PlayerProgress.shared.musicEnabled.toggle()
        }
        drawButton(ctx, rect: CGRect(x: 40, y: 165, width: w * 0.44, height: 54), color: .systemTeal, title: tr ? "DİL: TÜRKÇE (TR)" : "LANGUAGE: ENGLISH (EN)") {
            PlayerProgress.shared.isTurkish.toggle()
        }
        drawButton(ctx, rect: CGRect(x: w * 0.52, y: 165, width: w * 0.44, height: 54), color: .systemPink, title: tr ? "UYGULAMAYI DEĞERLENDİR ♥" : "RATE APP ♥") {
            self.delegate?.gameDidRequestReview()
        }
        drawButton(ctx, rect: CGRect(x: w * 0.28, y: 235, width: w * 0.44, height: 48), color: .darkGray, title: tr ? "GİZLİLİK POLİTİKASI" : "PRIVACY POLICY") {
            self.delegate?.gameDidRequestPrivacyPolicy()
        }
    }

    private func drawGameplay(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        // Pickups
        for p in pickups {
            let r = CGRect(x: p.x - 14, y: p.y - 14, width: 28, height: 28)
            (p.isHeart ? UIColor.systemRed : UIColor.systemYellow).setFill()
            UIBezierPath(ovalIn: r).fill()
        }

        // Draw entities sorted by Y
        var list: [(y: CGFloat, isPlayer: Bool, b: Brawler)] = [(player.y, true, player)]
        for e in enemies { list.append((e.y, false, e)) }
        list.sort { $0.y < $1.y }

        for item in list {
            let b = item.b
            let frameIdx = b.attackTimer > 0 ? 12 : Int(b.animTime * 8) % 6
            let size: CGFloat = b.isBoss ? 145 : 115
            let drawRect = CGRect(x: b.x - size / 2, y: b.y - size + 16, width: size, height: size)
            ctx.saveGState()
            if b.dashTimer > 0 { ctx.setAlpha(0.55) }
            if !b.facingRight {
                ctx.translateBy(x: b.x * 2, y: 0)
                ctx.scaleBy(x: -1, y: 1)
            }
            if let img = SpriteAtlas.shared.frameImage(sheetName: b.sprite, index: frameIdx) {
                img.draw(in: drawRect)
            } else {
                (item.isPlayer ? UIColor.systemCyan : UIColor.systemRed).setFill()
                ctx.fill(drawRect)
            }
            ctx.restoreGState()

            if !item.isPlayer {
                let hpRatio = max(0, CGFloat(b.hp) / CGFloat(max(1, b.maxHp)))
                let bar = CGRect(x: b.x - 32, y: drawRect.minY - 10, width: 64, height: 7)
                UIColor.black.setFill(); ctx.fill(bar)
                UIColor.systemRed.setFill(); ctx.fill(CGRect(x: bar.minX, y: bar.minY, width: bar.width * hpRatio, height: bar.height))
            }
        }

        // Shockwave & sparks
        if shockwaveRadius > 0 {
            UIColor.orange.withAlphaComponent(0.75).setStroke()
            let path = UIBezierPath(ovalIn: CGRect(x: player.x - shockwaveRadius, y: player.y - shockwaveRadius * 0.6, width: shockwaveRadius * 2, height: shockwaveRadius * 1.2))
            path.lineWidth = 6
            path.stroke()
        }
        for s in sparks {
            s.color.setFill()
            ctx.fill(CGRect(x: s.x - 4, y: s.y - 4, width: 8, height: 8))
        }
        if flashAlpha > 0 {
            UIColor.white.withAlphaComponent(flashAlpha).setFill()
            ctx.fill(bounds)
        }

        // HUD
        let hpRatio = max(0, CGFloat(player.hp) / CGFloat(max(1, player.maxHp)))
        drawPill(ctx, rect: CGRect(x: 20, y: 16, width: 220, height: 26), fill: .darkGray, title: "\(player.hp) / \(player.maxHp)", fontSize: 13)
        UIColor.systemGreen.setFill()
        ctx.fill(CGRect(x: 22, y: 18, width: 216 * hpRatio, height: 6))

        drawPill(ctx, rect: CGRect(x: 20, y: 46, width: 160, height: 18), fill: .darkGray, title: "RAGE \(Int(rage))%", fontSize: 11)
        drawPill(ctx, rect: CGRect(x: w / 2 - 75, y: 16, width: 150, height: 30), fill: UIColor.black.withAlphaComponent(0.7), title: "\(tr ? "DALGA" : "WAVE") \(wave)/\(maxWaves)", fontSize: 14)

        if combo >= 2 {
            drawCenteredText("\(combo)x COMBO!", in: CGRect(x: w / 2 - 90, y: 54, width: 180, height: 32), size: 22, color: .systemYellow)
        }

        drawButton(ctx, rect: CGRect(x: w - 62, y: 16, width: 42, height: 42), color: .darkGray, title: "||") {
            self.screen = .paused
            self.delegate?.gameDidToggleBanner(visible: true)
        }

        // Virtual joystick visual
        let jCenter = CGPoint(x: 95, y: h - 95)
        UIColor.white.withAlphaComponent(0.22).setFill()
        UIBezierPath(ovalIn: CGRect(x: jCenter.x - 58, y: jCenter.y - 58, width: 116, height: 116)).fill()
        UIColor.white.withAlphaComponent(0.55).setFill()
        UIBezierPath(ovalIn: CGRect(x: jCenter.x + joyDir.x * 32 - 22, y: jCenter.y + joyDir.y * 32 - 22, width: 44, height: 44)).fill()

        // Action buttons
        drawCircleButton(ctx, center: CGPoint(x: w - 95, y: h - 95), r: 44, color: .systemOrange, title: tr ? "VUR" : "HIT") {
            self.performAttack(mult: 1.0, range: 95)
        }
        drawCircleButton(ctx, center: CGPoint(x: w - 180, y: h - 62), r: 34, color: .systemBlue, title: tr ? "TEKME" : "KICK") {
            self.performAttack(mult: 1.35, range: 108)
        }
        drawCircleButton(ctx, center: CGPoint(x: w - 175, y: h - 145), r: 32, color: .systemTeal, title: "DASH") {
            self.performDash()
        }
        drawCircleButton(ctx, center: CGPoint(x: w - 65, y: h - 185), r: 34, color: rage >= 100 ? .systemRed : .darkGray, title: "ULTI") {
            self.performAttack(mult: 2.5, range: 220, isUlti: true)
        }
    }

    private func drawOverlay(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        UIColor.black.withAlphaComponent(0.68).setFill()
        ctx.fill(bounds)
        let title: String = {
            switch screen {
            case .paused: return tr ? "DURAKLATILDI" : "PAUSED"
            case .victory: return tr ? "ZAFER!" : "VICTORY!"
            default: return tr ? "YENİLGİ" : "DEFEAT"
            }
        }()
        drawCenteredText(title, in: CGRect(x: 0, y: h * 0.20, width: w, height: 54), size: 38, color: .systemYellow)
        if screen == .paused {
            drawButton(ctx, rect: CGRect(x: w * 0.34, y: h * 0.42, width: w * 0.32, height: 48), color: .systemGreen, title: tr ? "DEVAM ET" : "RESUME") {
                self.screen = .playing
                self.delegate?.gameDidToggleBanner(visible: false)
            }
        } else {
            drawButton(ctx, rect: CGRect(x: w * 0.34, y: h * 0.36, width: w * 0.32, height: 46), color: .systemOrange, title: tr ? "🎬 BONUS +200 K" : "🎬 BONUS +200 K") {
                self.delegate?.gameDidRequestRewardedInterstitial {
                    PlayerProgress.shared.coins += 200
                    self.showToast("+200 K!")
                }
            }
            drawButton(ctx, rect: CGRect(x: w * 0.34, y: h * 0.50, width: w * 0.32, height: 46), color: .systemGreen, title: tr ? "TEKRAR OYNA" : "PLAY AGAIN") {
                self.startStage(self.currentStage)
            }
        }
        drawButton(ctx, rect: CGRect(x: w * 0.34, y: h * 0.64, width: w * 0.32, height: 46), color: .systemBlue, title: tr ? "ANA MENÜ" : "MAIN MENU") {
            self.screen = .menu
            self.delegate?.gameDidToggleBanner(visible: true)
        }
    }

    private func drawBackHeader(_ ctx: CGContext, w: CGFloat, title: String) {
        UIColor.black.withAlphaComponent(0.55).setFill()
        ctx.fill(bounds)
        drawButton(ctx, rect: CGRect(x: 18, y: 18, width: 110, height: 40), color: .darkGray, title: tr ? "< GERİ" : "< BACK") {
            self.screen = .menu
        }
        drawCenteredText(title, in: CGRect(x: 140, y: 20, width: w - 280, height: 38), size: 24, color: .systemYellow)
    }

    private func drawButton(_ ctx: CGContext, rect: CGRect, color: UIColor, title: String, action: @escaping () -> Void) {
        buttons.append((rect, action))
        drawPill(ctx, rect: rect, fill: color, title: title, fontSize: 15)
    }

    private func drawCircleButton(_ ctx: CGContext, center: CGPoint, r: CGFloat, color: UIColor, title: String, action: @escaping () -> Void) {
        let rect = CGRect(x: center.x - r, y: center.y - r, width: r * 2, height: r * 2)
        buttons.append((rect, action))
        color.setFill()
        let path = UIBezierPath(ovalIn: rect)
        path.fill()
        UIColor.black.setStroke()
        path.lineWidth = 3
        path.stroke()
        drawCenteredText(title, in: rect, size: 15, color: .white)
    }

    private func drawPill(_ ctx: CGContext, rect: CGRect, fill: UIColor, title: String, fontSize: CGFloat) {
        let path = UIBezierPath(roundedRect: rect, cornerRadius: 12)
        fill.setFill(); path.fill()
        UIColor.black.withAlphaComponent(0.75).setStroke(); path.lineWidth = 2.5; path.stroke()
        drawCenteredText(title, in: rect, size: fontSize, color: .white)
    }

    private func drawCenteredText(_ text: String, in rect: CGRect, size: CGFloat, color: UIColor) {
        let p = NSMutableParagraphStyle(); p.alignment = .center
        let attrs: [NSAttributedString.Key: Any] = [
            .font: UIFont.boldSystemFont(ofSize: size),
            .foregroundColor: color,
            .paragraphStyle: p
        ]
        let sz = (text as NSString).size(withAttributes: attrs)
        let r = CGRect(x: rect.minX, y: rect.midY - sz.height / 2, width: rect.width, height: sz.height)
        (text as NSString).draw(in: r, withAttributes: attrs)
    }

    private func showToast(_ msg: String) { toastText = msg; toastTimer = 2.0 }

    // MARK: - Touch Handling
    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches {
            let pt = t.location(in: self)
            if screen == .playing && pt.x < bounds.width * 0.42 && joyTouch == nil {
                joyTouch = t
                updateJoystick(pt)
                continue
            }
            for b in buttons.reversed() {
                if b.rect.contains(pt) {
                    b.action()
                    break
                }
            }
        }
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        if let jt = joyTouch, touches.contains(jt) {
            updateJoystick(jt.location(in: self))
        }
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        if let jt = joyTouch, touches.contains(jt) {
            joyTouch = nil
            joyDir = .zero
        }
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        touchesEnded(touches, with: event)
    }

    private func updateJoystick(_ pt: CGPoint) {
        let c = CGPoint(x: 95, y: bounds.height - 95)
        let dx = pt.x - c.x, dy = pt.y - c.y
        let dist = max(1, hypot(dx, dy))
        let mag = min(1, dist / 55)
        joyDir = CGPoint(x: (dx / dist) * mag, y: (dy / dist) * mag)
    }
}
