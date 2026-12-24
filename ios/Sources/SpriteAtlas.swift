import UIKit

struct SpriteSheet {
    let image: CGImage
    let frames: [CGRect]
    let totalCount: Int
}

final class SpriteAtlas {
    static let shared = SpriteAtlas()
    private var sheets: [String: SpriteSheet] = [:]
    private var arenas: [String: UIImage] = [:]

    func arenaImage(named: String) -> UIImage? {
        if let cached = arenas[named] { return cached }
        guard let url = Bundle.main.url(forResource: named, withExtension: "webp", subdirectory: "Resources/game/arenas"),
              let data = try? Data(contentsOf: url),
              let img = UIImage(data: data) else { return nil }
        arenas[named] = img
        return img
    }

    func sheet(named: String) -> SpriteSheet? {
        if let cached = sheets[named] { return cached }
        guard let imgUrl = Bundle.main.url(forResource: named, withExtension: "webp", subdirectory: "Resources/game/sprites"),
              let data = try? Data(contentsOf: imgUrl),
              let uiImg = UIImage(data: data),
              let cg = uiImg.cgImage else { return nil }

        var rects: [CGRect] = []
        if let jsonUrl = Bundle.main.url(forResource: named, withExtension: "json", subdirectory: "Resources/game/sprites"),
           let jData = try? Data(contentsOf: jsonUrl),
           let obj = try? JSONSerialization.jsonObject(with: jData) as? [String: Any],
           let fw = obj["frameWidth"] as? Int,
           let fh = obj["frameHeight"] as? Int,
           let cols = obj["cols"] as? Int,
           let count = obj["count"] as? Int, cols > 0 {
            for i in 0..<count {
                let c = i % cols
                let r = i / cols
                rects.append(CGRect(x: c * fw, y: r * fh, width: fw, height: fh))
            }
        }
        if rects.isEmpty {
            rects = [CGRect(x: 0, y: 0, width: cg.width, height: cg.height)]
        }
        let s = SpriteSheet(image: cg, frames: rects, totalCount: rects.count)
        sheets[named] = s
        return s
    }

    func frameImage(sheetName: String, index: Int) -> UIImage? {
        guard let s = sheet(named: sheetName), !s.frames.isEmpty else { return nil }
        let idx = abs(index) % s.frames.count
        guard let cropped = s.image.cropping(to: s.frames[idx]) else { return nil }
        return UIImage(cgImage: cropped)
    }
}
