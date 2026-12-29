import AudioToolbox
import AVFoundation
import Foundation

/// Hlasová upozornění průvodce jako v navigaci: krátké cinknutí a věta v češtině (nebo ve jazyce telefonu).
/// Řeč jde i na pozadí (UIBackgroundModes `audio`) a i s vypnutým zvukem zvonku, ztlumí hudbu a podcasty
/// a po domluvení je zase pustí. Všechno se děje v telefonu, nic se neposílá.
@MainActor
final class RideSpeaker: NSObject, AVSpeechSynthesizerDelegate {
    static let enabledKey = "ride_voice_v1"

    /// Výchozí je zapnuto (navigace taky mluví); jde to vypnout v průvodci.
    static var isEnabled: Bool {
        get { UserDefaults.standard.object(forKey: enabledKey) as? Bool ?? true }
        set { UserDefaults.standard.set(newValue, forKey: enabledKey) }
    }

    private let synthesizer = AVSpeechSynthesizer()
    private var pending = 0

    override init() {
        super.init()
        synthesizer.delegate = self
    }

    /// `false`, když je hlas vypnutý (ať se pak ozve aspoň zvuk oznámení).
    @discardableResult
    func speak(_ text: String, evenIfDisabled: Bool = false) -> Bool {
        guard Self.isEnabled || evenIfDisabled else { return false }
        let session = AVAudioSession.sharedInstance()
        do {
            try session.setCategory(.playback, mode: .voicePrompt, options: [.duckOthers, .interruptSpokenAudioAndMixWithOthers])
            try session.setActive(true)
        } catch {
            return false
        }
        AudioServicesPlaySystemSound(1057)
        let utterance = AVSpeechUtterance(string: text)
        let language = Locale.current.language.languageCode?.identifier == "cs" ? "cs-CZ" : "en-US"
        utterance.voice = AVSpeechSynthesisVoice(language: language)
        utterance.preUtteranceDelay = 0.4
        utterance.volume = 1
        pending += 1
        synthesizer.speak(utterance)
        return true
    }

    func stop() {
        synthesizer.stopSpeaking(at: .immediate)
        pending = 0
        release()
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        Task { @MainActor in
            pending = max(pending - 1, 0)
            if pending == 0 { release() }
        }
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didCancel utterance: AVSpeechUtterance) {
        Task { @MainActor in
            pending = max(pending - 1, 0)
            if pending == 0 { release() }
        }
    }

    private func release() {
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
}
