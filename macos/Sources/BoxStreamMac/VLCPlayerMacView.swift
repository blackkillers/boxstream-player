import Foundation
import SwiftUI
import AppKit
import MediaPlayer
import VLCKit

struct TrackOption: Identifiable, Hashable {
    let id: Int32
    let name: String
}

/// Embedded LibVLC 3.7.3 engine for macOS with Picture-in-Picture floating window support
/// Decodes 100% of video & audio formats (MPEG-TS, HLS, MKV, H.264, HEVC 4K, AV1, AC3, EAC3, DTS, AAC)
@MainActor
final class VLCPlayerController: NSObject, ObservableObject {
    @Published var isPlaying: Bool = false
    @Published var isBuffering: Bool = true
    @Published var currentTimeMs: Int64 = 0
    @Published var durationMs: Int64 = 0
    @Published var position: Double = 0
    @Published var audioTracks: [TrackOption] = []
    @Published var subtitleTracks: [TrackOption] = []
    @Published var currentAudioIndex: Int32 = -1
    @Published var currentSubIndex: Int32 = -1
    @Published var volume: Double = 100
    @Published var isMuted: Bool = false
    @Published var videoResolution: String = ""
    @Published var statusMessage: String = "Chargement du flux..."
    @Published var osdToast: String = ""
    @Published var isPiPMode: Bool = false
    @Published var aspectMode: String = "FIT"

    var onProgressTick: ((Int64, Int64) -> Void)?
    var onRemoteNext: (() -> Void)?
    var onRemotePrevious: (() -> Void)?

    let player: VLCMediaPlayer
    let videoView: VLCVideoView
    private var pollTimer: Timer?
    private var toastTimer: Timer?
    private var savedWindowFrame: NSRect?
    private var pendingResumeMs: Int64 = 0
    private var activeNowPlayingTitle: String = ""
    private var activeNowPlayingArtist: String = "BoxStream 4K"
    private var tickCount: Int = 0

    override init() {
        let opts: [String] = [
            "--network-caching=1500",
            "--live-caching=1500",
            "--avcodec-hw=any",
            "--drop-late-frames",
            "--skip-frames",
            "--no-stats",
            "--quiet"
        ]
        let lib = VLCLibrary(options: opts)
        self.player = VLCMediaPlayer(library: lib)
        self.videoView = VLCVideoView(frame: NSRect(x: 0, y: 0, width: 1280, height: 720))
        self.videoView.backColor = NSColor.black
        self.videoView.fillScreen = false
        super.init()
        self.player.drawable = self.videoView
        self.player.delegate = self
        setupRemoteMediaCommands()
    }

    private func setupRemoteMediaCommands() {
        let cc = MPRemoteCommandCenter.shared()
        cc.playCommand.isEnabled = true
        cc.playCommand.addTarget { [weak self] _ in
            Task { @MainActor in
                guard let self else { return }
                if !self.player.isPlaying { self.togglePlayPause() }
            }
            return .success
        }
        cc.pauseCommand.isEnabled = true
        cc.pauseCommand.addTarget { [weak self] _ in
            Task { @MainActor in
                guard let self else { return }
                if self.player.isPlaying { self.togglePlayPause() }
            }
            return .success
        }
        cc.togglePlayPauseCommand.isEnabled = true
        cc.togglePlayPauseCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.togglePlayPause() }
            return .success
        }
        cc.nextTrackCommand.isEnabled = true
        cc.nextTrackCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.onRemoteNext?() }
            return .success
        }
        cc.previousTrackCommand.isEnabled = true
        cc.previousTrackCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.onRemotePrevious?() }
            return .success
        }
        cc.changePlaybackPositionCommand.isEnabled = true
        cc.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let posEvent = event as? MPChangePlaybackPositionCommandEvent else { return .commandFailed }
            Task { @MainActor in
                guard let self, self.durationMs > 0 else { return }
                let frac = (posEvent.positionTime * 1000.0) / Double(self.durationMs)
                self.seek(fraction: frac)
            }
            return .success
        }
    }

    func updateNowPlaying(title: String, artist: String) {
        activeNowPlayingTitle = title
        activeNowPlayingArtist = artist
        pushNowPlayingInfo()
    }

    private func pushNowPlayingInfo() {
        guard !activeNowPlayingTitle.isEmpty else { return }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: activeNowPlayingTitle,
            MPMediaItemPropertyArtist: activeNowPlayingArtist,
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? 1.0 : 0.0
        ]
        if durationMs > 0 {
            info[MPMediaItemPropertyPlaybackDuration] = Double(durationMs) / 1000.0
            info[MPNowPlayingInfoPropertyElapsedPlaybackTime] = Double(currentTimeMs) / 1000.0
        }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
        MPNowPlayingInfoCenter.default().playbackState = isPlaying ? .playing : .paused
    }

    func showToast(_ message: String) {
        osdToast = message
        toastTimer?.invalidate()
        toastTimer = Timer.scheduledTimer(withTimeInterval: 2.0, repeats: false) { [weak self] _ in
            Task { @MainActor in self?.osdToast = "" }
        }
    }

    func play(url: URL, networkCachingMs: Int = 1500, resumeMs: Int64 = 0, title: String = "", subtitle: String = "BoxStream 4K") {
        stop(exitPiP: false)
        isBuffering = true
        statusMessage = "Connexion au flux (LibVLC 4K)..."
        videoResolution = ""
        audioTracks = []
        subtitleTracks = []
        pendingResumeMs = max(0, resumeMs)
        tickCount = 0

        let media = VLCMedia(url: url)
        media.addOptions([
            "network-caching": networkCachingMs,
            "live-caching": networkCachingMs,
            "http-reconnect": true,
            "http-user-agent": "BoxStreamMac/2.8.0 (macOS; VLCKit)"
        ])
        player.media = media
        player.drawable = videoView
        player.audio?.isMuted = isMuted
        player.audio?.volume = Int32(volume)
        player.play()
        if !title.isEmpty { updateNowPlaying(title: title, artist: subtitle) }
        startPolling()
    }

    func togglePlayPause() {
        if player.isPlaying {
            player.pause()
            isPlaying = false
        } else {
            player.play()
            isPlaying = true
        }
    }

    func seek(fraction: Double) {
        let clamped = max(0.0, min(1.0, fraction))
        player.position = Float(clamped)
        position = clamped
    }

    func seekDelta(seconds: Int32) {
        if seconds > 0 {
            player.jumpForward(seconds)
        } else {
            player.jumpBackward(-seconds)
        }
    }

    func selectAudio(index: Int32) {
        player.currentAudioTrackIndex = index
        currentAudioIndex = index
    }

    func selectSubtitle(index: Int32) {
        player.currentVideoSubTitleIndex = index
        currentSubIndex = index
    }

    func loadExternalSubtitleFile() {
        let panel = NSOpenPanel()
        panel.allowedContentTypes = []
        panel.allowsMultipleSelection = false
        panel.canChooseDirectories = false
        panel.title = "Choisir un fichier de sous-titres (.srt, .ass, .vtt)"
        if panel.runModal() == .OK, let url = panel.url {
            player.addPlaybackSlave(url, type: .subtitle, enforce: true)
        }
    }

    func cycleAspectRatio() {
        switch aspectMode {
        case "FIT":
            aspectMode = "16:9"
            player.videoAspectRatio = UnsafeMutablePointer(mutating: ("16:9" as NSString).utf8String)
            videoView.fillScreen = false
        case "16:9":
            aspectMode = "FILL"
            player.videoAspectRatio = nil
            videoView.fillScreen = true
        default:
            aspectMode = "FIT"
            player.videoAspectRatio = nil
            videoView.fillScreen = false
        }
    }

    func toggleMute() {
        isMuted.toggle()
        player.audio?.isMuted = isMuted
        showToast(isMuted ? "🔇 Son coupé" : "🔊 Volume \(Int(volume))%")
    }

    func toggleFullscreen() {
        (NSApp.keyWindow ?? NSApp.windows.first)?.toggleFullScreen(nil)
    }

    func cycleAudioTrack() {
        let valid = audioTracks.filter { $0.id >= 0 }
        guard !valid.isEmpty else { showToast("Audio : piste unique"); return }
        let idx = valid.firstIndex(where: { $0.id == currentAudioIndex }) ?? -1
        let next = valid[(idx + 1) % valid.count]
        selectAudio(index: next.id)
        showToast("🔊 Audio : \(next.name)")
    }

    func cycleSubtitleTrack() {
        let valid = subtitleTracks.filter { $0.id >= 0 }
        guard !valid.isEmpty else { showToast("Sous-titres : aucune piste"); return }
        if currentSubIndex == -1 {
            selectSubtitle(index: valid[0].id)
            showToast("💬 Sous-titres : \(valid[0].name)")
        } else if let idx = valid.firstIndex(where: { $0.id == currentSubIndex }) {
            if idx + 1 < valid.count {
                let next = valid[idx + 1]
                selectSubtitle(index: next.id)
                showToast("💬 Sous-titres : \(next.name)")
            } else {
                selectSubtitle(index: -1)
                showToast("💬 Sous-titres : Désactivés")
            }
        } else {
            selectSubtitle(index: valid[0].id)
            showToast("💬 Sous-titres : \(valid[0].name)")
        }
    }

    func setVolume(_ val: Double) {
        volume = max(0, min(200, val))
        if isMuted && volume > 0 { isMuted = false; player.audio?.isMuted = false }
        player.audio?.volume = Int32(volume)
    }

    /// Floating Always-On-Top Picture-in-Picture window for watching a match in the corner of macOS
    func togglePiP() {
        guard let window = NSApp.keyWindow ?? NSApp.windows.first else { return }
        if !isPiPMode {
            savedWindowFrame = window.frame
            isPiPMode = true
            window.level = .floating
            window.collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary]
            window.isMovableByWindowBackground = true
            let screenFrame = window.screen?.visibleFrame ?? NSScreen.main?.visibleFrame ?? NSRect(x: 0, y: 0, width: 1440, height: 900)
            let pipW: CGFloat = 460
            let pipH: CGFloat = 260
            let pipRect = NSRect(
                x: screenFrame.maxX - pipW - 24,
                y: screenFrame.minY + 24,
                width: pipW,
                height: pipH
            )
            window.minSize = NSSize(width: 320, height: 180)
            window.setFrame(pipRect, display: true, animate: true)
        } else {
            exitPiPMode()
        }
    }

    func exitPiPMode() {
        guard isPiPMode else { return }
        isPiPMode = false
        guard let window = NSApp.keyWindow ?? NSApp.windows.first else { return }
        window.level = .normal
        window.collectionBehavior = []
        window.isMovableByWindowBackground = false
        window.minSize = NSSize(width: 1120, height: 700)
        if let restored = savedWindowFrame {
            window.setFrame(restored, display: true, animate: true)
        }
    }

    func stop(exitPiP: Bool = true) {
        pollTimer?.invalidate()
        pollTimer = nil
        if player.isPlaying {
            player.stop()
        }
        if exitPiP { exitPiPMode() }
        isPlaying = false
        isBuffering = false
        currentTimeMs = 0
        durationMs = 0
        position = 0
        pendingResumeMs = 0
        activeNowPlayingTitle = ""
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
        MPNowPlayingInfoCenter.default().playbackState = .stopped
    }

    private func startPolling() {
        pollTimer?.invalidate()
        pollTimer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
            Task { @MainActor in
                self?.refreshState()
            }
        }
    }

    private func refreshState() {
        isPlaying = player.isPlaying
        let cur = Int64(player.time.intValue)
        let dur = Int64(player.media?.length.intValue ?? 0)
        if cur >= 0 { currentTimeMs = cur }
        if dur > 0 {
            durationMs = dur
            position = Double(cur) / Double(dur)
            if pendingResumeMs > 3000 && player.isPlaying {
                let target = min(Double(pendingResumeMs) / Double(dur), 0.96)
                player.position = Float(target)
                pendingResumeMs = 0
                showToast("▶ Reprise à \(Int(target * Double(dur) / 60000)) min")
            }
            tickCount += 1
            if tickCount % 10 == 0 && cur > 5000 {
                onProgressTick?(cur, dur)
            }
        }
        pushNowPlayingInfo()

        let sz = player.videoSize
        if sz.width > 0 && sz.height > 0 {
            let w = Int(sz.width), h = Int(sz.height)
            let tag = h >= 2100 ? "4K" : h >= 1000 ? "FHD" : h >= 700 ? "HD" : "SD"
            videoResolution = "\(tag) \(w)×\(h)"
            isBuffering = false
            statusMessage = ""
        }

        if let names = player.audioTrackNames as? [String],
           let indexes = player.audioTrackIndexes as? [NSNumber] {
            let list = zip(indexes, names).map { TrackOption(id: $0.0.int32Value, name: $0.1) }
            if list != audioTracks { audioTracks = list }
            currentAudioIndex = player.currentAudioTrackIndex
        }

        if let sNames = player.videoSubTitlesNames as? [String],
           let sIndexes = player.videoSubTitlesIndexes as? [NSNumber] {
            let list = zip(sIndexes, sNames).map { TrackOption(id: $0.0.int32Value, name: $0.1) }
            if list != subtitleTracks { subtitleTracks = list }
            currentSubIndex = player.currentVideoSubTitleIndex
        }
    }
}

extension VLCPlayerController: VLCMediaPlayerDelegate {
    nonisolated func mediaPlayerStateChanged(_ aNotification: Notification) {
        Task { @MainActor in
            switch player.state {
            case .playing:
                isPlaying = true
                isBuffering = false
                statusMessage = ""
            case .buffering, .opening:
                isBuffering = true
            case .paused:
                isPlaying = false
            case .error:
                isBuffering = false
                isPlaying = false
                statusMessage = "Erreur de lecture du flux — essayez TS ↔ HLS."
            case .ended, .stopped:
                isPlaying = false
                isBuffering = false
            default:
                break
            }
        }
    }
}

struct VLCVideoRepresentable: NSViewRepresentable {
    let videoView: VLCVideoView

    func makeNSView(context: Context) -> VLCVideoView {
        videoView.autoresizingMask = [.width, .height]
        return videoView
    }

    func updateNSView(_ nsView: VLCVideoView, context: Context) {}
}
