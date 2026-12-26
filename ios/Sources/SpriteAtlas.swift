import UIKit

/// Sheets ship with a JSON of named frames: {"frames": {"walk_3": [x, y, w, h]}}.
final class SpriteAtlas {
    static let shared = SpriteAtlas()
    private var sheets: [String: [String: [UIImage]]] = [:]
    private var portraits: [String: UIImage] = [:]
    private var arenas: [String: UIImage] = [:]

    func arenaImage(named: String) -> UIImage? {
        if let cached = arenas[named] { return cached }
        guard let url = Bundle.main.url(forResource: named, withExtension: "webp", subdirectory: "game/arenas"),
              let file = UIImage(contentsOfFile: url.path) else { return nil }
        let img = file.preparingForDisplay() ?? file
        arenas[named] = img
        return img
    }

    private func animations(_ name: String) -> [String: [UIImage]] {
        if let cached = sheets[name] { return cached }
        var result: [String: [UIImage]] = [:]
        if let imageURL = Bundle.main.url(forResource: name, withExtension: "webp", subdirectory: "game/sprites"),
           let file = UIImage(contentsOfFile: imageURL.path),
           let sheet = (file.preparingForDisplay() ?? file).cgImage,
           let jsonURL = Bundle.main.url(forResource: name, withExtension: "json", subdirectory: "game/sprites"),
           let data = try? Data(contentsOf: jsonURL),
           let root = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
           let frames = root["frames"] as? [String: [Int]] {
            var numbered: [String: [(Int, UIImage)]] = [:]
            for (key, r) in frames where r.count == 4 {
                guard let split = key.lastIndex(of: "_"), let number = Int(key[key.index(after: split)...]),
                      let cropped = sheet.cropping(to: CGRect(x: r[0], y: r[1], width: r[2], height: r[3])) else { continue }
                numbered[String(key[..<split]), default: []].append((number, UIImage(cgImage: cropped)))
            }
            result = numbered.mapValues { $0.sorted { $0.0 < $1.0 }.map { $0.1 } }
        }
        sheets[name] = result
        return result
    }

    func frameCount(_ name: String, anim: String) -> Int {
        animations(name)[anim]?.count ?? 0
    }

    /// Falls back to the idle animation; the index is clamped to the last frame.
    func frame(_ name: String, anim: String, index: Int) -> UIImage? {
        let all = animations(name)
        guard let list = all[anim] ?? all["idle"], !list.isEmpty else { return nil }
        return list[max(0, min(list.count - 1, index))]
    }

    /// Head and shoulders of the first idle frame, for the fighter cards.
    func portrait(_ name: String) -> UIImage? {
        if let cached = portraits[name] { return cached }
        guard let full = frame(name, anim: "idle", index: 0)?.cgImage else { return nil }
        let w = CGFloat(full.width), h = CGFloat(full.height)
        guard let head = full.cropping(to: CGRect(x: w * 0.24, y: h * 0.14, width: w * 0.52, height: h * 0.52)) else { return nil }
        let image = UIImage(cgImage: head)
        portraits[name] = image
        return image
    }
}
