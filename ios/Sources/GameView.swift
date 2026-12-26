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
    var move: String = "punch"
    var moveDuration: CGFloat = 0.24
    var moving = false
    var deadTimer: CGFloat = 0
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
    func gameDidFinishMatch(victory: Bool)
    func gameDidRequestPrivacyPolicy()
    func isAdPrivacyOptionsRequired() -> Bool
    func gameDidRequestAdPrivacy()
}

final class GameView: UIView {
    weak var delegate: GameViewDelegate?
    private var displayLink: CADisplayLink?
    /// The arena sits in its own layer under the game, so it is not redrawn every frame.
    let backdrop = UIImageView()
    private var backdropName = ""
    /// Android moves in pixels on a screen about 2340 wide; this keeps the same pace in points.
    private var unit: CGFloat { bounds.width / 2340 }
    private var lastTs: CFTimeInterval = 0

    private var screen: GameScreen = .menu
    private var currentStage: Int = 0
    private var wave: Int = 1
    private var maxWaves: Int = 10
    private var fighterPage: Int = 0

    private var player = Brawler(x: 240, y: 460, hp: 120, maxHp: 120, damage: 16, speed: 340, sprite: "kaan")
    private var enemies: [Brawler] = []
    private var fallen: [Brawler] = []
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
        backgroundColor = .clear
        isOpaque = false
        layer.drawsAsynchronously = true
        backdrop.contentMode = .scaleToFill
        backdrop.backgroundColor = UIColor(red: 0.14, green: 0.10, blue: 0.22, alpha: 1)
        startLoop()
    }

    required init?(coder: NSCoder) { fatalError() }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        // Sharp enough for sprites and far fewer pixels to draw than 3x.
        contentScaleFactor = min(2, window?.screen.scale ?? 2)
    }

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
        player = Brawler(x: bounds.width * 0.2, y: bounds.height * 0.68, hp: prof.maxHp, maxHp: prof.maxHp, damage: prof.damage, speed: prof.speed * unit, sprite: prof.id)
        enemies.removeAll()
        fallen.removeAll()
        pickups.removeAll()
        sparks.removeAll()
        rage = 25
        combo = 0
        spawnWave()
        let stage = currentStage % FighterProfile.stageEnemies.count
        for sprite in [prof.id, FighterProfile.roster[FighterProfile.stageBosses[stage]].id] + FighterProfile.stageEnemies[stage] {
            _ = SpriteAtlas.shared.frameCount(sprite, anim: "idle")
        }
        screen = .playing
        delegate?.gameDidToggleBanner(visible: false)
    }

    private func spawnWave() {
        enemies.removeAll()
        let isBossWave = (wave == maxWaves)
        let count = isBossWave ? 2 : min(4, 2 + wave / 3)
        let stage = currentStage % FighterProfile.stageEnemies.count
        let bossSprite = FighterProfile.roster[FighterProfile.stageBosses[stage]].id
        for i in 0..<count {
            let boss = isBossWave && i == 0
            let hp = boss ? (180 + currentStage * 60) : (60 + currentStage * 18 + wave * 6)
            let dmg = boss ? (18 + currentStage * 3) : (8 + currentStage * 2)
            let e = Brawler(
                x: bounds.width * 0.72 + CGFloat(i) * 70,
                y: bounds.height * (0.58 + CGFloat(i % 3) * 0.08),
                hp: hp, maxHp: hp, damage: dmg, speed: (boss ? 205 : 190) * unit,
                sprite: boss ? bossSprite : FighterProfile.stageEnemies[stage][i % 2],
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
            player.x += (player.facingRight ? 1 : -1) * 820 * unit * dt
        } else {
            if player.attackTimer <= 0 {
                player.x += joyDir.x * player.speed * dt
                player.y += joyDir.y * player.speed * 0.62 * dt
            }
            if abs(joyDir.x) > 0.1 { player.facingRight = joyDir.x > 0 }
        }
        player.moving = player.dashTimer > 0 || hypot(joyDir.x, joyDir.y) > 0.1
        for i in (0..<fallen.count).reversed() {
            fallen[i].deadTimer += dt
            if fallen[i].deadTimer > 0.95 { fallen.remove(at: i) }
        }
        player.x = max(48, min(bounds.width - 48, player.x))
        player.y = max(bounds.height * 0.50, min(bounds.height * 0.86, player.y))

        if comboTimer > 0 {
            comboTimer -= dt
            if comboTimer <= 0 { combo = 0 }
        }
        if shockwaveRadius > 0 {
            shockwaveRadius += 720 * max(0.5, unit * 2) * dt
            if shockwaveRadius > bounds.width * 0.8 { shockwaveRadius = 0 }
        }
        if flashAlpha > 0 { flashAlpha = max(0, flashAlpha - dt * 2.4) }

        // Update enemies
        for i in enemies.indices {
            enemies[i].animTime += dt
            enemies[i].moving = false
            if enemies[i].attackTimer > 0 { enemies[i].attackTimer -= dt }
            if enemies[i].hurtTimer > 0 { enemies[i].hurtTimer -= dt; continue }
            let dx = player.x - enemies[i].x
            let dy = player.y - enemies[i].y
            let dist = hypot(dx, dy)
            enemies[i].facingRight = dx >= 0
            if dist > 68 {
                enemies[i].moving = true
                enemies[i].x += (dx / max(1, dist)) * enemies[i].speed * dt
                enemies[i].y += (dy / max(1, dist)) * enemies[i].speed * 0.65 * dt
            } else {
                enemies[i].aiCooldown -= dt
                if enemies[i].aiCooldown <= 0 {
                    enemies[i].aiCooldown = enemies[i].isBoss ? 1.1 : CGFloat.random(in: 1.3...1.9)
                    enemies[i].move = Bool.random() ? "punch" : "kick"
                    enemies[i].moveDuration = 0.36
                    enemies[i].attackTimer = 0.36
                    if player.dashTimer <= 0 {
                        player.hp -= enemies[i].damage
                        player.hurtTimer = 0.22
                        combo = 0
                        if player.hp <= 0 {
                            player.hp = 0
                            screen = .defeat
                            delegate?.gameDidToggleBanner(visible: true)
                            delegate?.gameDidFinishMatch(victory: false)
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
                    SoundEngine.shared.playHeart()
                } else {
                    PlayerProgress.shared.coins += 15
                    SoundEngine.shared.playCoin()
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
                delegate?.gameDidFinishMatch(victory: true)
            }
        }
    }

    private func performAttack(mult: CGFloat, range: CGFloat, isUlti: Bool = false) {
        guard player.attackTimer <= 0, player.hurtTimer <= 0 else { return }
        if isUlti {
            guard rage >= 100 else { return }
            rage = 0
            shockwaveRadius = 30
            flashAlpha = 0.6
            SoundEngine.shared.playUlti()
        } else if mult > 1.1 {
            SoundEngine.shared.playKick()
        } else {
            SoundEngine.shared.playHit()
        }
        player.move = isUlti ? "ulti" : (mult > 1.1 ? "kick" : "punch")
        player.moveDuration = isUlti ? 0.68 : (mult > 1.1 ? 0.40 : 0.32)
        player.attackTimer = player.moveDuration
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
                    fallen.append(dead)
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
        SoundEngine.shared.playDash()
    }

    private var safeL: CGFloat { max(18, safeAreaInsets.left + 8) }
    private var safeR: CGFloat { max(18, safeAreaInsets.right + 8) }
    private var safeT: CGFloat { max(16, safeAreaInsets.top + 6) }
    private var safeB: CGFloat { max(16, safeAreaInsets.bottom + 8) }

    // MARK: - Drawing
    private func animation(of b: Brawler) -> (anim: String, index: Int) {
        // One-shot animations play once over their duration; idle and walk loop.
        func once(_ name: String, _ progress: CGFloat) -> (String, Int) {
            let anim = SpriteAtlas.shared.frameCount(b.sprite, anim: name) > 0 ? name : "kick"
            return (anim, Int(max(0, min(0.999, progress)) * CGFloat(SpriteAtlas.shared.frameCount(b.sprite, anim: anim))))
        }
        if b.hp <= 0 { return once("die", b.deadTimer / 0.6) }
        if b.hurtTimer > 0 { return once("hurt", 1 - b.hurtTimer / 0.25) }
        if b.attackTimer > 0 { return once(b.move, 1 - b.attackTimer / b.moveDuration) }
        let anim = b.moving ? "walk" : "idle"
        let count = max(1, SpriteAtlas.shared.frameCount(b.sprite, anim: anim))
        return (anim, Int(b.animTime * (b.moving ? 12 : 9)) % count)
    }

    override func draw(_ rect: CGRect) {
        guard let ctx = UIGraphicsGetCurrentContext() else { return }
        buttons.removeAll()
        let w = rect.width, h = rect.height

        let arenaFile = FighterProfile.arenas[currentStage % FighterProfile.arenas.count].file
        if backdropName != arenaFile {
            backdropName = arenaFile
            backdrop.image = SpriteAtlas.shared.arenaImage(named: arenaFile)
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
            if screen != .playing {
                buttons.removeAll()
                drawOverlay(ctx, w: w, h: h)
            }
        }

        if toastTimer > 0 && !toastText.isEmpty {
            let box = CGRect(x: w * 0.25, y: h * 0.12, width: w * 0.5, height: 38)
            drawPill(ctx, rect: box, fill: UIColor.black.withAlphaComponent(0.8), title: toastText, fontSize: 15)
        }
    }

    private func drawMenu(_ ctx: CGContext, w: CGFloat, h: CGFloat) {
        drawButton(ctx, rect: CGRect(x: safeL, y: safeT, width: 170, height: 42), color: .systemTeal, title: tr ? "DAVET (+200 K)" : "INVITE (+200 K)") {
            SoundEngine.shared.playClick()
            self.delegate?.gameDidRequestInvite(code: PlayerProgress.shared.inviteCode)
        }
        let dot = PlayerProgress.shared.canClaimDaily() ? " •" : ""
        drawButton(ctx, rect: CGRect(x: safeL + 182, y: safeT, width: 190, height: 42), color: .systemOrange, title: (tr ? "GÜNLÜK & GÖREV" : "DAILY & QUESTS") + dot) {
            SoundEngine.shared.playClick()
            self.screen = .quests
        }

        drawCenteredText(tr ? "SOKAK DÖVÜŞÜ" : "STREET FIGHT", in: CGRect(x: safeL, y: h * 0.18, width: w * 0.54, height: 64), size: 42, color: .systemYellow)
        drawCenteredText(tr ? "Şehir Efsanesi" : "Urban Brawl", in: CGRect(x: safeL, y: h * 0.34, width: w * 0.54, height: 32), size: 20, color: .white)

        let heroId = FighterProfile.roster[PlayerProgress.shared.selectedFighter].id
        let idle = max(1, SpriteAtlas.shared.frameCount(heroId, anim: "idle"))
        let heroSize = h * 0.52
        SpriteAtlas.shared.frame(heroId, anim: "idle", index: Int(CACurrentMediaTime() * 9) % idle)?
            .draw(in: CGRect(x: safeL + w * 0.24 - heroSize / 2, y: h - safeB - heroSize, width: heroSize, height: heroSize))

        let bw = min(280, (w - safeL - safeR) * 0.34)
        let bx = w - safeR - bw
        let bh: CGFloat = 44, gap: CGFloat = 9
        let items: [(String, UIColor, () -> Void)] = [
            (tr ? "OYNA" : "PLAY", .systemGreen, { SoundEngine.shared.playClick(); self.startStage(PlayerProgress.shared.unlockedLevel - 1) }),
            (tr ? "HARİTA" : "MAP", .systemBlue, { SoundEngine.shared.playClick(); self.screen = .map }),
            (tr ? "DÖVÜŞÇÜLER" : "FIGHTERS", .systemPink, { SoundEngine.shared.playClick(); self.screen = .fighters }),
            (tr ? "MAĞAZA" : "SHOP", .systemOrange, { SoundEngine.shared.playClick(); self.screen = .shop }),
            (tr ? "AYARLAR" : "SETTINGS", .systemPurple, { SoundEngine.shared.playClick(); self.screen = .settings })
        ]
        for (idx, it) in items.enumerated() {
            drawButton(ctx, rect: CGRect(x: bx, y: max(safeT + 46, h * 0.15) + CGFloat(idx) * (bh + gap), width: bw, height: bh), color: it.1, title: it.0, action: it.2)
        }
        drawCenteredText("v3.5.0", in: CGRect(x: w - safeR - 72, y: h - safeB - 18, width: 72, height: 20), size: 13, color: UIColor.white.withAlphaComponent(0.75))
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
        drawButton(ctx, rect: CGRect(x: w - safeR - 132, y: safeT, width: 132, height: 38), color: .systemIndigo, title: fighterPage == 0 ? "2/2 →" : "← 1/2") {
            SoundEngine.shared.playClick()
            self.fighterPage = 1 - self.fighterPage
        }
        let startIdx = fighterPage * 8
        let usableW = w - safeL - safeR - 24
        let cw = usableW / 4
        let ch = min(112, (h - safeT - safeB - 125) / 2)
        for j in 0..<8 {
            let idx = startIdx + j
            let prof = FighterProfile.roster[idx]
            let unlocked = PlayerProgress.shared.isFighterUnlocked(idx)
            let selected = PlayerProgress.shared.selectedFighter == idx
            let col: UIColor = selected ? .systemGreen : (unlocked ? .systemBlue : .darkGray)
            let cardRect = CGRect(x: safeL + CGFloat(j % 4) * (cw + 8), y: safeT + 56 + CGFloat(j / 4) * (ch + 12), width: cw, height: ch)
            buttons.append((cardRect, {
                SoundEngine.shared.playClick()
                if unlocked {
                    PlayerProgress.shared.selectedFighter = idx
                } else if PlayerProgress.shared.coins >= prof.price {
                    PlayerProgress.shared.coins -= prof.price
                    PlayerProgress.shared.unlockFighter(idx)
                    PlayerProgress.shared.selectedFighter = idx
                } else {
                    self.showToast(self.tr ? "Yetersiz Altın!" : "Not enough coins!")
                }
            }))
            let path = UIBezierPath(roundedRect: cardRect, cornerRadius: 12)
            col.setFill(); path.fill()
            UIColor.black.withAlphaComponent(0.8).setStroke(); path.lineWidth = 2.5; path.stroke()

            let portSize = min(cardRect.height * 0.54, cardRect.width * 0.42)
            if let img = SpriteAtlas.shared.portrait(prof.id) {
                img.draw(in: CGRect(x: cardRect.midX - portSize / 2, y: cardRect.minY + 6, width: portSize, height: portSize))
            }
            let nameLabel = unlocked ? prof.displayName(tr: tr) : "🔒 \(prof.displayName(tr: tr)) (\(prof.price)K)"
            drawCenteredText(nameLabel, in: CGRect(x: cardRect.minX + 4, y: cardRect.maxY - 38, width: cardRect.width - 8, height: 18), size: 13, color: .white)
            drawCenteredText(prof.displayTitle(tr: tr), in: CGRect(x: cardRect.minX + 4, y: cardRect.maxY - 20, width: cardRect.width - 8, height: 16), size: 10, color: UIColor.white.withAlphaComponent(0.85))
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
        let colW = (w - safeL - safeR - 24) * 0.48
        let leftX = safeL + 4
        let rightX = w - safeR - colW - 4
        let topY = safeT + 66
        drawButton(ctx, rect: CGRect(x: leftX, y: topY, width: colW, height: 50), color: .systemBlue, title: (tr ? "SES EFEKTİ: " : "SFX SOUND: ") + (PlayerProgress.shared.soundEnabled ? "ON" : "OFF")) {
            PlayerProgress.shared.soundEnabled.toggle()
            SoundEngine.shared.playClick()
        }
        drawButton(ctx, rect: CGRect(x: rightX, y: topY, width: colW, height: 50), color: .systemPurple, title: (tr ? "MÜZİK: " : "MUSIC: ") + (PlayerProgress.shared.musicEnabled ? "ON" : "OFF")) {
            PlayerProgress.shared.musicEnabled.toggle()
            SoundEngine.shared.updateMusicState()
            SoundEngine.shared.playClick()
        }
        drawButton(ctx, rect: CGRect(x: leftX, y: topY + 62, width: colW, height: 50), color: .systemTeal, title: tr ? "DİL: TÜRKÇE (TR)" : "LANGUAGE: ENGLISH (EN)") {
            PlayerProgress.shared.isTurkish.toggle()
            SoundEngine.shared.playClick()
        }
        drawButton(ctx, rect: CGRect(x: rightX, y: topY + 62, width: colW, height: 50), color: .systemPink, title: tr ? "UYGULAMAYI DEĞERLENDİR ♥" : "RATE APP ♥") {
            SoundEngine.shared.playClick()
            self.delegate?.gameDidRequestReview()
        }
        if delegate?.isAdPrivacyOptionsRequired() == true {
            drawButton(ctx, rect: CGRect(x: leftX, y: topY + 124, width: colW, height: 46), color: .darkGray, title: tr ? "GİZLİLİK POLİTİKASI" : "PRIVACY POLICY") {
                SoundEngine.shared.playClick()
                self.delegate?.gameDidRequestPrivacyPolicy()
            }
            drawButton(ctx, rect: CGRect(x: rightX, y: topY + 124, width: colW, height: 46), color: .systemGray, title: tr ? "REKLAM GİZLİLİĞİ (GDPR)" : "AD PRIVACY (GDPR)") {
                SoundEngine.shared.playClick()
                self.delegate?.gameDidRequestAdPrivacy()
            }
        } else {
            drawButton(ctx, rect: CGRect(x: w * 0.28, y: topY + 124, width: w * 0.44, height: 46), color: .darkGray, title: tr ? "GİZLİLİK POLİTİKASI" : "PRIVACY POLICY") {
                SoundEngine.shared.playClick()
                self.delegate?.gameDidRequestPrivacyPolicy()
            }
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
        for e in fallen { list.append((e.y, false, e)) }
        list.sort { $0.y < $1.y }

        for item in list {
            let b = item.b
            let size = h * 0.34 * (b.isBoss ? 1.18 : 1)
            let drawRect = CGRect(x: b.x - size / 2, y: b.y - size * 0.9, width: size, height: size)
            UIColor.black.withAlphaComponent(0.4).setFill()
            UIBezierPath(ovalIn: CGRect(x: b.x - size * 0.2, y: b.y - 5, width: size * 0.4, height: 10)).fill()

            var alpha: CGFloat = b.dashTimer > 0 ? 0.6 : 1
            if b.deadTimer > 0.5 { alpha = max(0, 1 - (b.deadTimer - 0.5) / 0.45) }
            ctx.saveGState()
            if !b.facingRight {
                ctx.translateBy(x: b.x * 2, y: 0)
                ctx.scaleBy(x: -1, y: 1)
            }
            let pose = animation(of: b)
            SpriteAtlas.shared.frame(b.sprite, anim: pose.anim, index: pose.index)?
                .draw(in: drawRect, blendMode: .normal, alpha: alpha)
            ctx.restoreGState()

            if !item.isPlayer && b.hp > 0 {
                let hpRatio = max(0, CGFloat(b.hp) / CGFloat(max(1, b.maxHp)))
                let bar = CGRect(x: b.x - 32, y: drawRect.minY + size * 0.06, width: 64, height: 7)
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

        // HUD (Safe Area aware for Dynamic Island / Notch)
        let hpRatio = max(0, CGFloat(player.hp) / CGFloat(max(1, player.maxHp)))
        drawPill(ctx, rect: CGRect(x: safeL, y: safeT, width: 210, height: 26), fill: .darkGray, title: "\(player.hp) / \(player.maxHp)", fontSize: 13)
        UIColor.systemGreen.setFill()
        ctx.fill(CGRect(x: safeL + 2, y: safeT + 2, width: 206 * hpRatio, height: 6))

        drawPill(ctx, rect: CGRect(x: safeL, y: safeT + 30, width: 160, height: 18), fill: .darkGray, title: "RAGE \(Int(rage))%", fontSize: 11)
        drawPill(ctx, rect: CGRect(x: w / 2 - 75, y: safeT, width: 150, height: 30), fill: UIColor.black.withAlphaComponent(0.7), title: "\(tr ? "DALGA" : "WAVE") \(wave)/\(maxWaves)", fontSize: 14)

        if combo >= 2 {
            drawCenteredText("\(combo)x COMBO!", in: CGRect(x: w / 2 - 90, y: safeT + 38, width: 180, height: 32), size: 22, color: .systemYellow)
        }

        drawButton(ctx, rect: CGRect(x: w - safeR - 44, y: safeT, width: 42, height: 42), color: .darkGray, title: "||") {
            SoundEngine.shared.playClick()
            self.screen = .paused
            self.delegate?.gameDidToggleBanner(visible: true)
        }

        // Virtual joystick visual (Safe Area aware)
        let jCenter = CGPoint(x: safeL + 72, y: h - safeB - 72)
        UIColor.white.withAlphaComponent(0.22).setFill()
        UIBezierPath(ovalIn: CGRect(x: jCenter.x - 56, y: jCenter.y - 56, width: 112, height: 112)).fill()
        UIColor.white.withAlphaComponent(0.55).setFill()
        UIBezierPath(ovalIn: CGRect(x: jCenter.x + joyDir.x * 32 - 22, y: jCenter.y + joyDir.y * 32 - 22, width: 44, height: 44)).fill()

        // Action buttons (Safe Area aware)
        let actX = w - safeR - 72
        let actY = h - safeB - 72
        drawCircleButton(ctx, center: CGPoint(x: actX, y: actY), r: 42, color: .systemOrange, title: tr ? "VUR" : "HIT") {
            self.performAttack(mult: 1.0, range: 95)
        }
        drawCircleButton(ctx, center: CGPoint(x: actX - 86, y: actY + 26), r: 33, color: .systemBlue, title: tr ? "TEKME" : "KICK") {
            self.performAttack(mult: 1.35, range: 108)
        }
        drawCircleButton(ctx, center: CGPoint(x: actX - 80, y: actY - 52), r: 31, color: .systemTeal, title: "DASH") {
            self.performDash()
        }
        drawCircleButton(ctx, center: CGPoint(x: actX + 24, y: actY - 92), r: 33, color: rage >= 100 ? .systemRed : .darkGray, title: "ULTI") {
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
        drawButton(ctx, rect: CGRect(x: safeL, y: safeT, width: 110, height: 40), color: .darkGray, title: tr ? "< GERİ" : "< BACK") {
            SoundEngine.shared.playClick()
            self.screen = .menu
        }
        drawCenteredText(title, in: CGRect(x: safeL + 120, y: safeT + 2, width: w - safeL - safeR - 240, height: 38), size: 24, color: .systemYellow)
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
        let c = CGPoint(x: safeL + 72, y: bounds.height - safeB - 72)
        let dx = pt.x - c.x, dy = pt.y - c.y
        let dist = max(1, hypot(dx, dy))
        let mag = min(1, dist / 55)
        joyDir = CGPoint(x: (dx / dist) * mag, y: (dy / dist) * mag)
    }
}
