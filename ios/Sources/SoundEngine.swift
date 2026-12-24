import Foundation
import AVFoundation

final class SoundEngine {
    static let shared = SoundEngine()

    private let engine = AVAudioEngine()
    private let sfxNode = AVAudioPlayerNode()
    private let bgmNode = AVAudioPlayerNode()
    private let format: AVAudioFormat
    private var isStarted = false
    private var bgmPlaying = false

    private init() {
        format = AVAudioFormat(standardFormatWithSampleRate: 22050, channels: 1)!
        engine.attach(sfxNode)
        engine.attach(bgmNode)
        engine.connect(sfxNode, to: engine.mainMixerNode, format: format)
        engine.connect(bgmNode, to: engine.mainMixerNode, format: format)
        try? AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default, options: [.mixWithOthers])
    }

    private func ensureStarted() {
        guard !isStarted else { return }
        try? AVAudioSession.sharedInstance().setActive(true)
        try? engine.start()
        isStarted = engine.isRunning
    }

    func playClick() { playTone(freq: 620, endFreq: 760, duration: 0.05, amp: 0.16) }
    func playHit() { playTone(freq: 210, endFreq: 75, duration: 0.09, amp: 0.28) }
    func playKick() { playTone(freq: 165, endFreq: 55, duration: 0.12, amp: 0.34) }
    func playDash() { playTone(freq: 360, endFreq: 840, duration: 0.09, amp: 0.18) }
    func playUlti() { playTone(freq: 480, endFreq: 95, duration: 0.30, amp: 0.36) }
    func playCoin() { playTone(freq: 880, endFreq: 1320, duration: 0.09, amp: 0.20) }
    func playHeart() { playTone(freq: 523, endFreq: 784, duration: 0.16, amp: 0.22) }

    private func playTone(freq: Double, endFreq: Double, duration: Double, amp: Float) {
        guard PlayerProgress.shared.soundEnabled else { return }
        ensureStarted()
        guard isStarted else { return }
        let sampleRate = format.sampleRate
        let count = AVAudioFrameCount(sampleRate * duration)
        guard let buf = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: count) else { return }
        buf.frameLength = count
        guard let ptr = buf.floatChannelData?[0] else { return }

        var phase = 0.0
        for i in 0..<Int(count) {
            let t = Double(i) / Double(count)
            let f = freq + (endFreq - freq) * t
            phase += 2.0 * Double.pi * f / sampleRate
            let env = Float(1.0 - t)
            ptr[i] = Float(sin(phase)) * amp * env
        }
        if !sfxNode.isPlaying { sfxNode.play() }
        sfxNode.scheduleBuffer(buf, at: nil, options: [], completionHandler: nil)
    }

    func updateMusicState() {
        if PlayerProgress.shared.musicEnabled {
            startMusic()
        } else {
            stopMusic()
        }
    }

    func startMusic() {
        guard PlayerProgress.shared.musicEnabled, !bgmPlaying else { return }
        ensureStarted()
        guard isStarted else { return }

        let notes: [Double] = [110, 110, 130.8, 146.8, 110, 110, 164.8, 146.8]
        let stepSec = 0.22
        let sampleRate = format.sampleRate
        let totalFrames = AVAudioFrameCount(sampleRate * stepSec * Double(notes.count))
        guard let buf = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: totalFrames) else { return }
        buf.frameLength = totalFrames
        guard let ptr = buf.floatChannelData?[0] else { return }

        let stepFrames = Int(sampleRate * stepSec)
        for idx in 0..<notes.count {
            let f = notes[idx]
            var phase = 0.0
            for j in 0..<stepFrames {
                let sampleIdx = idx * stepFrames + j
                if sampleIdx >= Int(totalFrames) { break }
                let t = Double(j) / Double(stepFrames)
                phase += 2.0 * Double.pi * f / sampleRate
                let env = Float(min(1.0, t * 12.0) * (1.0 - t * 0.65))
                let wave: Float = sin(phase) >= 0 ? 1.0 : -1.0
                ptr[sampleIdx] = wave * 0.045 * env
            }
        }
        bgmNode.stop()
        bgmNode.scheduleBuffer(buf, at: nil, options: [.loops], completionHandler: nil)
        bgmNode.play()
        bgmPlaying = true
    }

    func stopMusic() {
        guard bgmPlaying else { return }
        bgmNode.stop()
        bgmPlaying = false
    }
}
