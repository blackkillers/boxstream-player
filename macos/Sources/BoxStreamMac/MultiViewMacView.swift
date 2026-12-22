import Foundation
import SwiftUI
import AppKit
import VLCKit

/// Independent 2-Screen or 4-Screen Native LibVLC Multi-View Controller
/// Switch audio cleanly by clicking any tile or pressing keys 1–4.
@MainActor
final class MultiViewController: ObservableObject {
    @Published var isActive: Bool = false
    @Published var gridCount: Int = 4                 // 2 or 4
    @Published var activeAudioSlot: Int = 0           // 0..3
    @Published var slotTitles: [String] = ["", "", "", ""]
    @Published var slotStreamIds: [Int?] = [nil, nil, nil, nil]
    @Published var pickingSlot: Int? = nil
    @Published var pickerSearch: String = ""

    let players: [VLCMediaPlayer]
    let videoViews: [VLCVideoView]

    init() {
        var ps: [VLCMediaPlayer] = []
        var vs: [VLCVideoView] = []
        for _ in 0..<4 {
            let lib = VLCLibrary(options: [
                "--network-caching=1500",
                "--live-caching=1500",
                "--avcodec-hw=any",
                "--drop-late-frames",
                "--skip-frames",
                "--no-stats",
                "--quiet"
            ])
            let p = VLCMediaPlayer(library: lib)
            let v = VLCVideoView(frame: NSRect(x: 0, y: 0, width: 640, height: 360))
            v.backColor = NSColor.black
            v.fillScreen = false
            p.drawable = v
            ps.append(p)
            vs.append(v)
        }
        self.players = ps
        self.videoViews = vs
    }

    func play(slot: Int, title: String, streamId: Int?, url: URL, cachingMs: Int = 1500) {
        guard slot >= 0 && slot < 4 else { return }
        let p = players[slot]
        if p.isPlaying { p.stop() }
        let media = VLCMedia(url: url)
        media.addOptions([
            "network-caching": cachingMs,
            "live-caching": cachingMs,
            "http-reconnect": true,
            "http-user-agent": "BoxStreamMac/2.8.0 (MultiView; VLCKit)"
        ])
        p.media = media
        p.drawable = videoViews[slot]
        slotTitles[slot] = title
        slotStreamIds[slot] = streamId
        p.play()
        applyAudioRouting()
    }

    func clearSlot(_ slot: Int) {
        guard slot >= 0 && slot < 4 else { return }
        if players[slot].isPlaying { players[slot].stop() }
        slotTitles[slot] = ""
        slotStreamIds[slot] = nil
    }

    func selectAudio(slot: Int) {
        guard slot >= 0 && slot < gridCount else { return }
        activeAudioSlot = slot
        applyAudioRouting()
    }

    func setGridCount(_ count: Int) {
        gridCount = (count == 2) ? 2 : 4
        if gridCount == 2 {
            clearSlot(2)
            clearSlot(3)
            if activeAudioSlot >= 2 { activeAudioSlot = 0 }
        }
        applyAudioRouting()
    }

    private func applyAudioRouting() {
        for i in 0..<4 {
            players[i].audio?.isMuted = (i != activeAudioSlot)
            players[i].audio?.volume = (i == activeAudioSlot) ? 100 : 0
        }
    }

    func stopAll() {
        for i in 0..<4 {
            if players[i].isPlaying { players[i].stop() }
            slotTitles[i] = ""
            slotStreamIds[i] = nil
        }
        pickingSlot = nil
        pickerSearch = ""
        isActive = false
    }
}

/// Fullscreen 2- or 4-Screen LibVLC Multi-View Overlay
struct MultiViewOverlay: View {
    @ObservedObject var vm: AppViewModel
    @ObservedObject var mv: MultiViewController

    private var filteredPickerChannels: [XtreamLiveStream] {
        let pool = vm.allLiveStreams.isEmpty ? vm.liveStreams : vm.allLiveStreams
        let q = mv.pickerSearch.trimmingCharacters(in: .whitespacesAndNewlines)
        if q.isEmpty { return Array(pool.prefix(120)) }
        return Array(pool.filter { $0.name.localizedCaseInsensitiveContains(q) }.prefix(120))
    }

    var body: some View {
        let t = vm.l10n
        ZStack {
            BSColors.bgBlack.ignoresSafeArea()

            VStack(spacing: 0) {
                // Top Control Bar
                HStack(spacing: 12) {
                    Button { vm.closeMultiView() } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "chevron.left")
                            Text(t.back)
                        }
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 14).padding(.vertical, 8)
                        .background(.ultraThinMaterial).clipShape(Capsule())
                    }
                    .buttonStyle(.plain)

                    HStack(spacing: 8) {
                        Image(systemName: "rectangle.split.2x2.fill").foregroundStyle(BSColors.gold)
                        Text(t.multiView).font(.headline).foregroundStyle(.white)
                        Text(t.isFrench ? "Touches 1–4 : basculer le son" : "Keys 1–4: switch audio")
                            .font(.caption)
                            .foregroundStyle(BSColors.textSecondary)
                            .padding(.horizontal, 10).padding(.vertical, 4)
                            .background(BSColors.bgGlass).clipShape(Capsule())
                    }

                    Spacer()

                    // 2 vs 4 Screens Segmented Toggle
                    HStack(spacing: 4) {
                        Button { mv.setGridCount(2) } label: {
                            Text(t.isFrench ? "2 Écrans" : "2 Screens")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(mv.gridCount == 2 ? .black : .white)
                                .padding(.horizontal, 12).padding(.vertical, 6)
                                .background(mv.gridCount == 2 ? BSColors.gold : BSColors.bgGlass)
                                .clipShape(Capsule())
                        }.buttonStyle(.plain)

                        Button { mv.setGridCount(4) } label: {
                            Text(t.isFrench ? "4 Écrans" : "4 Screens")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundStyle(mv.gridCount == 4 ? .black : .white)
                                .padding(.horizontal, 12).padding(.vertical, 6)
                                .background(mv.gridCount == 4 ? BSColors.gold : BSColors.bgGlass)
                                .clipShape(Capsule())
                        }.buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 20).padding(.vertical, 12)
                .background(Color.black.opacity(0.88))

                // Video Grid (2x1 or 2x2)
                if mv.gridCount == 2 {
                    HStack(spacing: 8) {
                        tileView(slot: 0)
                        tileView(slot: 1)
                    }
                    .padding(8)
                } else {
                    VStack(spacing: 8) {
                        HStack(spacing: 8) {
                            tileView(slot: 0)
                            tileView(slot: 1)
                        }
                        HStack(spacing: 8) {
                            tileView(slot: 2)
                            tileView(slot: 3)
                        }
                    }
                    .padding(8)
                }
            }

            // Channel Picker Modal for selected slot
            if let slot = mv.pickingSlot {
                ZStack {
                    Color.black.opacity(0.78).ignoresSafeArea()
                        .onTapGesture { mv.pickingSlot = nil }

                    VStack(spacing: 14) {
                        HStack {
                            Text("\(t.isFrench ? "Choisir une chaîne — Écran" : "Pick channel — Screen") \(slot + 1)")
                                .font(.title3.bold()).foregroundStyle(BSColors.gold)
                            Spacer()
                            Button(t.close) { mv.pickingSlot = nil }
                                .buttonStyle(.borderedProminent).tint(BSColors.gold)
                        }

                        TextField(t.searchPlaceholder, text: $mv.pickerSearch)
                            .textFieldStyle(.roundedBorder)

                        ScrollView {
                            LazyVStack(spacing: 6) {
                                ForEach(filteredPickerChannels) { ch in
                                    Button {
                                        vm.assignChannelToMultiView(slot: slot, channel: ch)
                                        mv.pickingSlot = nil
                                        mv.pickerSearch = ""
                                    } label: {
                                        HStack(spacing: 10) {
                                            Image(systemName: "tv").foregroundStyle(BSColors.gold)
                                            Text(ch.name).font(.system(size: 13.5, weight: .semibold)).foregroundStyle(.white)
                                            Spacer()
                                            Image(systemName: "play.circle.fill").foregroundStyle(BSColors.gold)
                                        }
                                        .padding(.horizontal, 12).padding(.vertical, 9)
                                        .background(BSColors.bgGlass)
                                        .cornerRadius(10)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                    .padding(24)
                    .frame(width: 560, height: 540)
                    .background(.ultraThinMaterial)
                    .background(BSColors.bgSurface.opacity(0.95))
                    .cornerRadius(22)
                    .overlay(RoundedRectangle(cornerRadius: 22).stroke(BSColors.borderGlass, lineWidth: 1))
                }
            }
        }
    }

    @ViewBuilder
    private func tileView(slot: Int) -> some View {
        let isAudio = (mv.activeAudioSlot == slot)
        let title = mv.slotTitles[slot]
        let hasStream = !title.isEmpty

        ZStack {
            Color.black
            if hasStream {
                VLCVideoRepresentable(videoView: mv.videoViews[slot])
            } else {
                VStack(spacing: 10) {
                    Image(systemName: "plus.circle.fill")
                        .font(.system(size: 38))
                        .foregroundStyle(BSColors.gold.opacity(0.85))
                    Text(vm.l10n.isFrench ? "Ajouter une chaîne (Écran \(slot + 1))" : "Add channel (Screen \(slot + 1))")
                        .font(.subheadline.bold())
                        .foregroundStyle(BSColors.textSecondary)
                }
            }

            // Tap layer to focus audio or open picker
            Color.clear
                .contentShape(Rectangle())
                .onTapGesture {
                    if hasStream { mv.selectAudio(slot: slot) }
                    else { mv.pickingSlot = slot }
                }

            // Tile Top Overlay
            VStack {
                HStack(spacing: 8) {
                    Text("\(slot + 1)")
                        .font(.system(size: 11, weight: .black))
                        .foregroundStyle(isAudio ? .black : .white)
                        .frame(width: 22, height: 22)
                        .background(isAudio ? BSColors.gold : Color.black.opacity(0.7))
                        .clipShape(Circle())

                    if hasStream {
                        Text(title)
                            .font(.caption.bold()).foregroundStyle(.white).lineLimit(1)
                    }

                    Spacer()

                    if hasStream && isAudio {
                        HStack(spacing: 4) {
                            Image(systemName: "speaker.wave.2.fill")
                            Text("AUDIO")
                        }
                        .font(.system(size: 10, weight: .black))
                        .foregroundStyle(.black)
                        .padding(.horizontal, 8).padding(.vertical, 3)
                        .background(BSColors.gold).clipShape(Capsule())
                    }

                    Button { mv.pickingSlot = slot } label: {
                        Image(systemName: hasStream ? "arrow.triangle.2.circlepath" : "plus")
                            .font(.caption.bold()).foregroundStyle(.white)
                            .padding(6).background(Color.black.opacity(0.65)).clipShape(Circle())
                    }.buttonStyle(.plain)

                    if hasStream {
                        Button { mv.clearSlot(slot) } label: {
                            Image(systemName: "xmark")
                                .font(.caption.bold()).foregroundStyle(.white)
                                .padding(6).background(BSColors.dangerRed.opacity(0.8)).clipShape(Circle())
                        }.buttonStyle(.plain)
                    }
                }
                .padding(10)
                .background(LinearGradient(colors: [Color.black.opacity(0.75), Color.clear], startPoint: .top, endPoint: .bottom))
                Spacer()
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(isAudio ? BSColors.gold : BSColors.borderGlass, lineWidth: isAudio ? 2.5 : 1)
        )
    }
}
