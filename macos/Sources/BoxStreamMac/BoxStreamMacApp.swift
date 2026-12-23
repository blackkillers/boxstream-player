import SwiftUI
import AVFoundation
import VideoToolbox
import AppKit
import IOKit.ps
import CryptoKit
import Security

private enum KeychainStore {
    static let service = "com.boxstream.mac"

    static func save(password: String, account: String) {
        guard !account.isEmpty else { return }
        delete(account: account)
        guard !password.isEmpty, let data = password.data(using: .utf8) else { return }
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecValueData as String: data,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlock
        ]
        SecItemAdd(query as CFDictionary, nil)
    }

    static func load(account: String) -> String? {
        guard !account.isEmpty else { return nil }
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        guard status == errSecSuccess, let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    static func delete(account: String) {
        guard !account.isEmpty else { return }
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
    }
}

let CURRENT_MAC_BUILD = 321
let CURRENT_MAC_VERSION = "3.2.1"

// MARK: - BoxStream Adaptive Brand Palette (Crisp Pure White Light Mode + Deep OLED Dark Mode)
private func adaptiveColor(dark: NSColor, light: NSColor) -> Color {
    Color(nsColor: NSColor(name: nil) { appearance in
        appearance.bestMatch(from: [.darkAqua, .aqua]) == .darkAqua ? dark : light
    })
}

enum BSColors {
    static let bgBlack = adaptiveColor(
        dark: NSColor(red: 0.024, green: 0.027, blue: 0.039, alpha: 1.0),       // #06070A OLED
        light: NSColor(red: 1.0, green: 1.0, blue: 1.0, alpha: 1.0)             // #FFFFFF Pure White
    )
    static let bgSurface = adaptiveColor(
        dark: NSColor(red: 0.063, green: 0.075, blue: 0.102, alpha: 1.0),       // #10131A
        light: NSColor(red: 0.976, green: 0.980, blue: 0.988, alpha: 1.0)       // #F9FAFC
    )
    static let bgCard = adaptiveColor(
        dark: NSColor(red: 0.095, green: 0.115, blue: 0.145, alpha: 1.0),
        light: NSColor(red: 0.955, green: 0.962, blue: 0.975, alpha: 1.0)
    )
    static let bgGlass = adaptiveColor(
        dark: NSColor.white.withAlphaComponent(0.08),
        light: NSColor.black.withAlphaComponent(0.05)
    )
    static let bgGlassStrong = adaptiveColor(
        dark: NSColor.white.withAlphaComponent(0.14),
        light: NSColor.black.withAlphaComponent(0.09)
    )
    static let gold = Color(red: 1.0, green: 0.757, blue: 0.027)                // #FFC107
    static let goldText = adaptiveColor(
        dark: NSColor(red: 1.0, green: 0.757, blue: 0.027, alpha: 1.0),         // #FFC107 on dark
        light: NSColor(red: 0.72, green: 0.45, blue: 0.0, alpha: 1.0)           // Deep Gold #B87300 on white
    )
    static let goldSoft = Color(red: 1.0, green: 0.757, blue: 0.027).opacity(0.22)
    static let textPrimary = adaptiveColor(
        dark: NSColor(red: 0.961, green: 0.969, blue: 0.980, alpha: 1.0),       // #F5F7FA
        light: NSColor(red: 0.06, green: 0.09, blue: 0.16, alpha: 1.0)          // #0F172A High-contrast ink
    )
    static let textSecondary = adaptiveColor(
        dark: NSColor(red: 0.65, green: 0.69, blue: 0.74, alpha: 1.0),
        light: NSColor(red: 0.30, green: 0.35, blue: 0.42, alpha: 1.0)          // #4D596B
    )
    static let borderGlass = adaptiveColor(
        dark: NSColor.white.withAlphaComponent(0.16),
        light: NSColor.black.withAlphaComponent(0.12)
    )
    static let successGreen = Color(red: 0.133, green: 0.773, blue: 0.369)
    static let dangerRed = Color(red: 0.937, green: 0.267, blue: 0.267)
    static let warningOrange = Color(red: 0.96, green: 0.62, blue: 0.04)
}

// MARK: - Hardware Codec Detector
struct MacCodecProfile {
    let arch: String
    let hevcHardware: Bool
    let av1Hardware: Bool

    static func detect() -> MacCodecProfile {
        #if arch(arm64)
        let archName = "Apple Silicon (arm64)"
        #else
        let archName = "Intel x86_64"
        #endif
        return MacCodecProfile(
            arch: archName,
            hevcHardware: VTIsHardwareDecodeSupported(kCMVideoCodecType_HEVC),
            av1Hardware: VTIsHardwareDecodeSupported(kCMVideoCodecType_AV1)
        )
    }

    var badgeText: String {
        var parts = ["LibVLC 3.7", "H.264"]
        if hevcHardware { parts.append("HEVC 4K HW") }
        if av1Hardware { parts.append("AV1 HW") }
        parts.append("AC3/DTS/AAC")
        return parts.joined(separator: " · ")
    }
}

// MARK: - Official BoxStream Logo, Wordmark + BETA Badge
struct BoxStreamLogoView: View {
    var size: CGFloat = 44

    private var logoImage: NSImage? {
        if let url = Bundle.main.url(forResource: "logo-boxstream", withExtension: "png"),
           let img = NSImage(contentsOf: url) { return img }
        if let img = NSApp.applicationIconImage, img.size.width >= 32 { return img }
        return nil
    }

    var body: some View {
        if let img = logoImage {
            Image(nsImage: img)
                .resizable().interpolation(.high).aspectRatio(contentMode: .fit)
                .frame(width: size, height: size)
                .clipShape(RoundedRectangle(cornerRadius: size * 0.22, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: size * 0.22, style: .continuous).stroke(BSColors.gold.opacity(0.45), lineWidth: 1))
        } else {
            ZStack {
                RoundedRectangle(cornerRadius: size * 0.22, style: .continuous)
                    .fill(BSColors.bgSurface)
                    .overlay(RoundedRectangle(cornerRadius: size * 0.22, style: .continuous).stroke(BSColors.gold, lineWidth: 1.5))
                Image(systemName: "play.fill").font(.system(size: size * 0.44, weight: .black)).foregroundStyle(BSColors.gold)
            }
            .frame(width: size, height: size)
        }
    }
}

struct BoxStreamWordmark: View {
    var fontSize: CGFloat = 22
    var betaText: String = "BÊTA"

    var body: some View {
        HStack(spacing: 6) {
            HStack(spacing: 0) {
                Text("BOX")
                    .font(.system(size: fontSize, weight: .black, design: .rounded))
                    .foregroundStyle(BSColors.textPrimary)
                Text("STREAM")
                    .font(.system(size: fontSize, weight: .black, design: .rounded))
                    .foregroundStyle(BSColors.goldText)
            }
            .tracking(-0.5)

            Text(betaText)
                .font(.system(size: max(9, fontSize * 0.36), weight: .black))
                .foregroundStyle(.black)
                .padding(.horizontal, 6)
                .padding(.vertical, 2)
                .background(BSColors.gold)
                .clipShape(Capsule())
        }
    }
}

// MARK: - Curated Native & Royalty-Free Photo Home Backgrounds (Pure White Light Mode + OLED Dark Mode + Contrast Veil)
struct HomeBackgroundView: View {
    let style: HomeBackgroundStyle
    let isLight: Bool
    let reduceEffects: Bool
    let fallbackPosterURL: String?
    @Environment(\.colorScheme) private var colorScheme

    private var effectiveLight: Bool { isLight || colorScheme == .light }

    @ViewBuilder
    private func royaltyFreeWallpaper(_ urlStr: String) -> some View {
        (effectiveLight ? Color.white : BSColors.bgBlack)
        if let url = URL(string: urlStr) {
            GeometryReader { geo in
                AsyncImage(url: url) { phase in
                    if case .success(let img) = phase {
                        img.resizable()
                            .aspectRatio(contentMode: .fill)
                            .frame(width: geo.size.width, height: geo.size.height)
                            .clipped()
                            .opacity(effectiveLight ? 0.22 : 0.34)
                    }
                }
            }
        }
        // Guaranteed readability contrast scrim so text & UI are ALWAYS crisp
        LinearGradient(
            colors: effectiveLight
                ? [Color.white.opacity(0.84), Color(red: 0.99, green: 0.98, blue: 0.95).opacity(0.76), Color.white.opacity(0.90)]
                : [Color.black.opacity(0.58), Color(red: 0.024, green: 0.027, blue: 0.039).opacity(0.74), Color.black.opacity(0.88)],
            startPoint: .top, endPoint: .bottom
        )
        RadialGradient(
            colors: [BSColors.gold.opacity(effectiveLight ? 0.14 : 0.16), Color.clear],
            center: .top, startRadius: 20, endRadius: 560
        )
    }

    var body: some View {
        ZStack {
            if reduceEffects {
                (effectiveLight ? Color.white : BSColors.bgBlack)
            } else {
                switch style {
                case .boxstreamGold:
                    LinearGradient(
                        colors: effectiveLight
                            ? [Color.white, Color(red: 0.99, green: 0.985, blue: 0.965), Color(red: 0.97, green: 0.975, blue: 0.99)]
                            : [Color(red: 0.12, green: 0.09, blue: 0.02), BSColors.bgBlack, Color(red: 0.03, green: 0.04, blue: 0.07)],
                        startPoint: .topLeading, endPoint: .bottomTrailing
                    )
                    RadialGradient(colors: [BSColors.gold.opacity(effectiveLight ? 0.16 : 0.20), Color.clear], center: .top, startRadius: 10, endRadius: 560)

                case .auroraCyanViolet:
                    LinearGradient(
                        colors: effectiveLight
                            ? [Color.white, Color(red: 0.95, green: 0.98, blue: 1.0), Color(red: 0.97, green: 0.96, blue: 1.0)]
                            : [Color(red: 0.14, green: 0.05, blue: 0.24), Color(red: 0.03, green: 0.06, blue: 0.14), Color(red: 0.02, green: 0.14, blue: 0.18)],
                        startPoint: .topLeading, endPoint: .bottomTrailing
                    )
                    RadialGradient(colors: [Color(red: 0.0, green: 0.94, blue: 1.0).opacity(effectiveLight ? 0.10 : 0.18), Color.clear], center: .topTrailing, startRadius: 20, endRadius: 520)

                case .midnightCinema:
                    LinearGradient(
                        colors: effectiveLight
                            ? [Color.white, Color(red: 0.95, green: 0.97, blue: 1.0), Color(red: 0.97, green: 0.98, blue: 1.0)]
                            : [Color(red: 0.04, green: 0.07, blue: 0.16), Color(red: 0.02, green: 0.03, blue: 0.07), Color.black],
                        startPoint: .top, endPoint: .bottom
                    )
                    RadialGradient(colors: [Color(red: 0.18, green: 0.36, blue: 0.72).opacity(effectiveLight ? 0.10 : 0.24), Color.clear], center: .top, startRadius: 10, endRadius: 540)

                case .deepOcean:
                    LinearGradient(
                        colors: effectiveLight
                            ? [Color.white, Color(red: 0.95, green: 0.99, blue: 0.98), Color(red: 0.97, green: 0.99, blue: 1.0)]
                            : [Color(red: 0.02, green: 0.15, blue: 0.16), Color(red: 0.02, green: 0.06, blue: 0.09), BSColors.bgBlack],
                        startPoint: .topLeading, endPoint: .bottomTrailing
                    )
                    RadialGradient(colors: [Color(red: 0.06, green: 0.72, blue: 0.58).opacity(effectiveLight ? 0.10 : 0.20), Color.clear], center: .bottomLeading, startRadius: 20, endRadius: 520)

                case .warmAmber:
                    LinearGradient(
                        colors: effectiveLight
                            ? [Color.white, Color(red: 1.0, green: 0.98, blue: 0.94), Color(red: 0.99, green: 0.97, blue: 0.95)]
                            : [Color(red: 0.22, green: 0.10, blue: 0.03), Color(red: 0.09, green: 0.05, blue: 0.03), BSColors.bgBlack],
                        startPoint: .topLeading, endPoint: .bottomTrailing
                    )
                    RadialGradient(colors: [BSColors.gold.opacity(effectiveLight ? 0.16 : 0.22), Color.clear], center: .topLeading, startRadius: 20, endRadius: 540)

                case .goldSilkPhoto:
                    royaltyFreeWallpaper("https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?auto=format&fit=crop&w=1920&q=80")

                case .cinemaLoungePhoto:
                    royaltyFreeWallpaper("https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=1920&q=80")

                case .goldArchitecturePhoto:
                    royaltyFreeWallpaper("https://images.unsplash.com/photo-1557682250-33bd709cbe85?auto=format&fit=crop&w=1920&q=80")

                case .catalogBlur:
                    (effectiveLight ? Color.white : BSColors.bgBlack)
                    if let poster = fallbackPosterURL, let url = URL(string: poster) {
                        GeometryReader { geo in
                            AsyncImage(url: url) { phase in
                                if case .success(let img) = phase {
                                    img.resizable().aspectRatio(contentMode: .fill)
                                        .frame(width: geo.size.width, height: geo.size.height)
                                        .clipped().blur(radius: 40).opacity(effectiveLight ? 0.16 : 0.24)
                                }
                            }
                        }
                    }
                    LinearGradient(
                        colors: effectiveLight
                            ? [Color.white.opacity(0.75), Color.white.opacity(0.92)]
                            : [Color.black.opacity(0.55), Color.black.opacity(0.88)],
                        startPoint: .top, endPoint: .bottom
                    )
                }
            }
        }
        .ignoresSafeArea()
    }
}

// MARK: - App ViewModel
@MainActor
final class AppViewModel: ObservableObject {
    @Published var loginKind: AccountKind = .xtream
    @Published var serverURL: String = ""
    @Published var username: String = ""
    @Published var password: String = ""
    @Published var m3uURL: String = ""
    @Published var profileNameInput: String = ""

    @Published var profiles: [AccountProfile] = []
    @Published var activeProfileId: String? = nil
    @Published var settings: AppSettings = AppSettings()
    @Published var addingAccountModal: Bool = false
    @Published var newProfKind: AccountKind = .xtream
    @Published var newProfName: String = ""
    @Published var newProfServer: String = ""
    @Published var newProfUser: String = ""
    @Published var newProfPass: String = ""
    @Published var newProfM3U: String = ""

    // Account Xtream Metadata (ALL fields activated!)
    @Published var isAuthenticated: Bool = false
    @Published var isLoading: Bool = false
    @Published var errorMessage: String? = nil
    @Published var userStatus: String = "Active"
    @Published var accountExpDate: Date? = nil
    @Published var accountCreatedAt: Date? = nil
    @Published var accountIsTrial: Bool = false
    @Published var accountActiveCons: String = "0"
    @Published var accountMaxCons: String = "1"
    @Published var accountMessage: String = ""
    @Published var serverTimezone: String = "UTC"
    @Published var allowedOutputFormats: [String] = ["ts", "m3u8"]

    // OTA Update State
    @Published var availableOtaUpdate: MacOtaManifest? = nil
    @Published var otaCheckStatusText: String = ""

    // Navigation, Hover Focus, Power-Save & Search
    @Published var selectedTab: NavTab = .home
    @Published var focusedHomeIndex: Int = 0
    @Published var isOnBattery: Bool = false
    @Published var searchQuery: String = "" {
        didSet { scheduleDebouncedSearch() }
    }
    @Published var showSearchBar: Bool = false
    @Published var showSettingsSheet: Bool = false
    @Published var settingsSection: Int = 0
    @Published var showProfilesSheet: Bool = false
    @Published var sortByRecent: Bool = false {
        didSet { scheduleDebouncedSearch() }
    }
    private var keyMonitor: Any? = nil
    private var searchTask: Task<Void, Never>? = nil

    // Pre-indexed O(1) category lookup maps & debounced search results (zero main-thread lag on Ultimate catalogs)
    private var liveByCat: [String: [XtreamLiveStream]] = [:]
    private var vodByCat: [String: [XtreamVodStream]] = [:]
    private var seriesByCat: [String: [XtreamSeriesItem]] = [:]
    private var replayByCat: [String: [XtreamLiveStream]] = [:]

    @Published var searchLiveResults: [XtreamLiveStream] = []
    @Published var searchVodResults: [XtreamVodStream] = []
    @Published var searchSeriesResults: [XtreamSeriesItem] = []

    // Replay 3-column state (Pays/Catégories -> Chaînes -> Date & Programmes)
    @Published var replayCategories: [XtreamCategory] = []
    @Published var selectedReplayCat: String = "ALL"
    @Published var selectedReplayDay: String = ""
    @Published var replayDays: [String] = []

    // Full Account Capability Audit ("Compte Ultime")
    @Published var detectedRegions: [String] = []
    @Published var serverProtocolStr: String = "http"
    @Published var serverPortStr: String = "80"
    @Published var catalogTotalItems: Int = 0
    @Published var cloudSyncStatusText: String = ""

    var reduceBackgroundEffects: Bool {
        (settings.powerSaveOnBattery && isOnBattery) || settings.ultimatePerfMode
    }

    // Categories & lists
    @Published var liveCategories: [XtreamCategory] = []
    @Published var liveStreams: [XtreamLiveStream] = []
    @Published var selectedLiveCat: String = "ALL"

    @Published var vodCategories: [XtreamCategory] = []
    @Published var vodStreams: [XtreamVodStream] = []
    @Published var selectedVodCat: String = "ALL"
    @Published var featuredVod: XtreamVodStream? = nil

    @Published var seriesCategories: [XtreamCategory] = []
    @Published var seriesItems: [XtreamSeriesItem] = []
    @Published var selectedSeriesCat: String = "ALL"
    @Published var featuredSeries: XtreamSeriesItem? = nil

    // Full Global Index & Replay
    @Published var allLiveStreams: [XtreamLiveStream] = []
    @Published var allVodStreams: [XtreamVodStream] = []
    @Published var allSeriesItems: [XtreamSeriesItem] = []
    @Published var replayChannels: [XtreamLiveStream] = []
    @Published var selectedReplayChannel: XtreamLiveStream? = nil
    @Published var replayPrograms: [XtreamEpgItem] = []
    @Published var loadingReplayPrograms: Bool = false

    // Detail Page (ALL Xtream fields)
    @Published var showingDetail: Bool = false
    @Published var isLoadingDetail: Bool = false
    @Published var detailIsSeries: Bool = false
    @Published var detailVod: XtreamVodStream? = nil
    @Published var detailSeries: XtreamSeriesItem? = nil
    @Published var detailTitle: String = ""
    @Published var detailOriginalTitle: String? = nil
    @Published var detailPosterURL: String? = nil
    @Published var detailBackdropURL: String? = nil
    @Published var detailPlot: String = ""
    @Published var detailDirector: String? = nil
    @Published var detailCountry: String? = nil
    @Published var detailAgeRating: String? = nil
    @Published var detailCast: String? = nil
    @Published var detailGenre: String? = nil
    @Published var detailYear: String? = nil
    @Published var detailDuration: String? = nil
    @Published var detailRating: String? = nil
    @Published var detailYoutubeTrailer: String? = nil
    @Published var detailTechBadges: [String] = []
    @Published var detailFavoriteKey: String? = nil
    @Published var detailSeasons: [XtreamSeasonInfo] = []
    @Published var detailEpisodes: [XtreamEpisode] = []
    @Published var selectedDetailSeason: Int = 1

    @Published var favorites: Set<String> = []

    // Embedded VLCKit Player + Multi-View + Watch Progress + Parental PIN + Menu Bar Mini-Zapper
    let vlc = VLCPlayerController()
    let multiView = MultiViewController()
    @Published var watchHistory: [WatchProgressItem] = []
    @Published var activeMediaKey: String? = nil
    @Published var activeStreamURLString: String? = nil
    @Published var activePosterURL: String? = nil
    @Published var activeTitle: String = ""
    @Published var activeSubtitle: String = ""
    @Published var activeEpgLine: String = ""
    @Published var activeFavoriteKey: String? = nil
    @Published var activeIsLive: Bool = false
    @Published var activeLiveStreamId: Int? = nil
    @Published var liveFormatExt: String = "ts"
    @Published var showingPlayer: Bool = false
    @Published var logs: [String] = []

    // Parental PIN per active profile
    @Published var parentalPinDraft: String = ""
    @Published var parentalUnlockedForSession: Bool = false
    @Published var showPinPrompt: Bool = false
    @Published var pinPromptInput: String = ""
    @Published var pinPromptError: String = ""
    private var pendingPinAction: (() -> Void)? = nil

    // macOS Menu Bar Mini-Zapper (NSStatusItem)
    private var statusItem: NSStatusItem? = nil

    let codecProfile = MacCodecProfile.detect()
    private var client: XtreamClient? = nil

    private let credsKey = "BoxStreamMac.savedCreds"
    private let profilesKey = "BoxStreamMac.profiles.v2"
    private let activeProfileKey = "BoxStreamMac.activeProfileId"
    private let settingsKey = "BoxStreamMac.settings.v2"
    private let favsKey = "BoxStreamMac.favorites"
    private let historyKey = "BoxStreamMac.watchHistory.v1"

    var activeProfilePin: String {
        profiles.first(where: { $0.id == activeProfileId })?.parentalPin ?? ""
    }

    var l10n: L10n { L10n(mode: settings.appLanguage) }

    var preferredColorScheme: ColorScheme? {
        switch settings.themeMode {
        case .system: return nil
        case .dark: return .dark
        case .light: return .light
        }
    }

    var accountExpiryDaysRemaining: Int? {
        guard let exp = accountExpDate else { return nil }
        return Calendar.current.dateComponents([.day], from: Date(), to: exp).day
    }

    var accountExpiryShortText: String {
        let t = l10n
        guard let exp = accountExpDate else { return "\(t.expiresOn) : \(t.unlimited)" }
        let f = DateFormatter()
        f.locale = Locale(identifier: t.isFrench ? "fr_FR" : "en_US")
        f.dateStyle = .medium
        let dStr = f.string(from: exp)
        if let days = accountExpiryDaysRemaining {
            return "\(t.expiresOn) \(dStr) (\(max(0, days)) \(t.daysLeft))"
        }
        return "\(t.expiresOn) \(dStr)"
    }

    var accountCreatedFormatted: String? {
        guard let c = accountCreatedAt else { return nil }
        let f = DateFormatter()
        f.locale = Locale(identifier: l10n.isFrench ? "fr_FR" : "en_US")
        f.dateStyle = .medium
        return f.string(from: c)
    }

    var accountConnectionsText: String {
        "\(accountActiveCons) / \(accountMaxCons) \(l10n.screens)"
    }

    var lastSyncFormatted: String {
        guard settings.lastSyncTimestamp > 0 else { return l10n.isFrench ? "Jamais" : "Never" }
        let f = DateFormatter()
        f.locale = Locale(identifier: l10n.isFrench ? "fr_FR" : "en_US")
        f.dateStyle = .short
        f.timeStyle = .short
        return f.string(from: Date(timeIntervalSince1970: settings.lastSyncTimestamp))
    }

    enum NavTab: String, CaseIterable, Identifiable {
        case home, live, movies, series, replay, favorites
        var id: String { rawValue }
        func label(_ t: L10n) -> String {
            switch self {
            case .home: return t.home
            case .live: return t.liveTV
            case .movies: return t.movies
            case .series: return t.series
            case .replay: return t.replay
            case .favorites: return t.favorites
            }
        }
    }

    init() {
        if let sData = UserDefaults.standard.data(forKey: settingsKey),
           let s = try? JSONDecoder().decode(AppSettings.self, from: sData) {
            self.settings = s
            self.liveFormatExt = s.defaultLiveFormat
        }
        var needsKeychainMigrationSave = false
        if let pData = UserDefaults.standard.data(forKey: profilesKey),
           var list = try? JSONDecoder().decode([AccountProfile].self, from: pData) {
            for idx in list.indices {
                if !list[idx].password.isEmpty {
                    // Transparent migration from legacy plaintext UserDefaults to macOS Keychain
                    KeychainStore.save(password: list[idx].password, account: list[idx].id)
                    needsKeychainMigrationSave = true
                } else if let kcPass = KeychainStore.load(account: list[idx].id) {
                    list[idx].password = kcPass
                }
            }
            self.profiles = list
        }
        self.activeProfileId = UserDefaults.standard.string(forKey: activeProfileKey)

        if let data = UserDefaults.standard.data(forKey: credsKey) {
            if profiles.isEmpty,
               let saved = try? JSONDecoder().decode(SavedCredentials.self, from: data) {
                let p = AccountProfile(name: saved.username.isEmpty ? "Principal" : saved.username, kind: .xtream, serverURL: saved.serverURL, username: saved.username, password: saved.password, m3uURL: "")
                self.profiles = [p]
                self.activeProfileId = p.id
                self.serverURL = saved.serverURL
                self.username = saved.username
                self.password = saved.password
                needsKeychainMigrationSave = true
            }
            UserDefaults.standard.removeObject(forKey: credsKey)
        }
        if needsKeychainMigrationSave {
            saveProfiles()
        }
        if let active = profiles.first(where: { $0.id == activeProfileId }) ?? profiles.first {
            self.serverURL = active.serverURL
            self.username = active.username
            self.password = active.password
            self.m3uURL = active.m3uURL
            self.loginKind = active.kind
        }

        if let savedFavs = UserDefaults.standard.array(forKey: favsKey) as? [String] {
            self.favorites = Set(savedFavs)
        }
        if let hData = UserDefaults.standard.data(forKey: historyKey),
           let hist = try? JSONDecoder().decode([WatchProgressItem].self, from: hData) {
            self.watchHistory = hist.sorted { $0.updatedAt > $1.updatedAt }
        }
        self.parentalPinDraft = activeProfilePin

        log("BoxStream macOS v\(CURRENT_MAC_VERSION) BÊTA prêt — \(codecProfile.arch)")
        refreshPowerState()
        setupKeyboardNavigation()
        setupPlayerCallbacks()
        setupMenuBarMiniZapper()

        if settings.autoCheckOTA {
            Task { await checkForOtaUpdates(manual: false) }
        }
    }

    private func setupPlayerCallbacks() {
        vlc.onProgressTick = { [weak self] curMs, durMs in
            self?.recordCurrentWatchProgress(curMs: curMs, durMs: durMs)
        }
        vlc.onRemoteNext = { [weak self] in
            guard let self else { return }
            if self.activeIsLive { self.zapLiveChannel(delta: 1) }
            else { self.vlc.seekDelta(seconds: 15) }
        }
        vlc.onRemotePrevious = { [weak self] in
            guard let self else { return }
            if self.activeIsLive { self.zapLiveChannel(delta: -1) }
            else { self.vlc.seekDelta(seconds: -15) }
        }
    }

    // MARK: - macOS Menu Bar Mini-Zapper (Top 5 Favorites in 1 Click)
    func setupMenuBarMiniZapper() {
        guard statusItem == nil else { rebuildMenuBarMenu(); return }
        let item = NSStatusBar.system.statusItem(withLength: NSStatusItem.squareLength)
        if let btn = item.button {
            btn.image = NSImage(systemSymbolName: "play.tv.fill", accessibilityDescription: "BoxStream")
            btn.image?.isTemplate = true
        }
        self.statusItem = item
        rebuildMenuBarMenu()
    }

    func rebuildMenuBarMenu() {
        guard let statusItem else { return }
        let menu = NSMenu()
        let header = NSMenuItem(title: "BoxStream v\(CURRENT_MAC_VERSION) · Mini-Zapper", action: nil, keyEquivalent: "")
        header.isEnabled = false
        menu.addItem(header)
        menu.addItem(.separator())

        let pool = allLiveStreams.isEmpty ? liveStreams : allLiveStreams
        let favChannels = pool.filter { favorites.contains("live:\($0.streamId)") }
        let top5 = Array((favChannels.isEmpty ? pool : favChannels).prefix(5))

        if top5.isEmpty {
            let empty = NSMenuItem(title: l10n.isFrench ? "Connectez-vous pour vos 5 favoris" : "Sign in to load your 5 favorites", action: nil, keyEquivalent: "")
            empty.isEnabled = false
            menu.addItem(empty)
        } else {
            for ch in top5 {
                let mi = NSMenuItem(title: "▶  \(ch.name)", action: #selector(menuBarPlayChannel(_:)), keyEquivalent: "")
                mi.target = self
                mi.tag = ch.streamId
                menu.addItem(mi)
            }
        }

        menu.addItem(.separator())
        let mvItem = NSMenuItem(title: l10n.multiView, action: #selector(menuBarOpenMultiView), keyEquivalent: "m")
        mvItem.target = self
        menu.addItem(mvItem)

        let showItem = NSMenuItem(title: l10n.isFrench ? "Afficher BoxStream" : "Show BoxStream", action: #selector(menuBarActivateApp), keyEquivalent: "")
        showItem.target = self
        menu.addItem(showItem)

        menu.addItem(.separator())
        menu.addItem(NSMenuItem(title: l10n.isFrench ? "Quitter BoxStream" : "Quit BoxStream", action: #selector(NSApplication.terminate(_:)), keyEquivalent: "q"))
        statusItem.menu = menu
    }

    @objc private func menuBarPlayChannel(_ sender: NSMenuItem) {
        NSApp.activate(ignoringOtherApps: true)
        NSApp.windows.first?.makeKeyAndOrderFront(nil)
        let pool = allLiveStreams.isEmpty ? liveStreams : allLiveStreams
        if let ch = pool.first(where: { $0.streamId == sender.tag }) {
            playLive(ch)
        }
    }

    @objc private func menuBarOpenMultiView() {
        NSApp.activate(ignoringOtherApps: true)
        NSApp.windows.first?.makeKeyAndOrderFront(nil)
        if isAuthenticated { openMultiView() }
    }

    @objc private func menuBarActivateApp() {
        NSApp.activate(ignoringOtherApps: true)
        NSApp.windows.first?.makeKeyAndOrderFront(nil)
    }

    // MARK: - Watch Progress / Continue Watching
    func watchProgress(for key: String) -> WatchProgressItem? {
        watchHistory.first(where: { $0.id == key })
    }

    func recordCurrentWatchProgress(curMs: Int64, durMs: Int64) {
        guard !activeIsLive, let key = activeMediaKey, let urlStr = activeStreamURLString, durMs > 15_000 else { return }
        let ratio = Double(curMs) / Double(durMs)
        if ratio >= 0.95 {
            watchHistory.removeAll { $0.id == key }
        } else if curMs >= 5_000 {
            let item = WatchProgressItem(
                id: key,
                title: activeTitle,
                subtitle: activeSubtitle,
                posterURL: activePosterURL,
                streamURL: urlStr,
                positionMs: curMs,
                durationMs: durMs,
                updatedAt: Date().timeIntervalSince1970
            )
            watchHistory.removeAll { $0.id == key }
            watchHistory.insert(item, at: 0)
            if watchHistory.count > 20 { watchHistory = Array(watchHistory.prefix(20)) }
        }
        if let data = try? JSONEncoder().encode(watchHistory) {
            UserDefaults.standard.set(data, forKey: historyKey)
        }
    }

    func resumeWatchHistoryItem(_ item: WatchProgressItem) {
        guard let url = URL(string: item.streamURL) else { return }
        activeIsLive = false
        activeLiveStreamId = nil
        activeMediaKey = item.id
        activeStreamURLString = item.streamURL
        activePosterURL = item.posterURL
        activeFavoriteKey = item.id.hasPrefix("vod:") ? item.id : nil
        activeTitle = item.title
        activeSubtitle = item.subtitle
        activeEpgLine = ""
        showingPlayer = true
        vlc.play(url: url, networkCachingMs: settings.networkCachingMs, resumeMs: item.positionMs, title: item.title, subtitle: item.subtitle)
    }

    // MARK: - Parental Control PIN per Profile
    func updateActiveProfilePin(_ pin: String) {
        let clean = pin.trimmingCharacters(in: .whitespacesAndNewlines)
        parentalPinDraft = clean
        if let idx = profiles.firstIndex(where: { $0.id == activeProfileId }) {
            profiles[idx].parentalPin = clean
            saveProfiles()
        }
        parentalUnlockedForSession = clean.isEmpty
    }

    func isAdultCategoryName(_ name: String) -> Bool {
        let n = name.lowercased()
        return n.contains("adult") || n.contains("xxx") || n.contains("+18") || n.contains("18+") || n.contains("erotic") || n.contains("porn")
    }

    func requestCategoryUnlockIfNeeded(categoryName: String, action: @escaping () -> Void) {
        if !activeProfilePin.isEmpty && !parentalUnlockedForSession && isAdultCategoryName(categoryName) {
            pinPromptInput = ""
            pinPromptError = ""
            pendingPinAction = action
            showPinPrompt = true
        } else {
            action()
        }
    }

    func submitParentalPin() {
        if pinPromptInput == activeProfilePin {
            parentalUnlockedForSession = true
            showPinPrompt = false
            pinPromptError = ""
            let act = pendingPinAction
            pendingPinAction = nil
            act?()
        } else {
            pinPromptError = l10n.wrongPinText
            pinPromptInput = ""
        }
    }

    // MARK: - Multi-View Helpers
    func openMultiView(initialChannel: XtreamLiveStream? = nil) {
        stopPlayback()
        multiView.isActive = true
        if let ch = initialChannel {
            assignChannelToMultiView(slot: 0, channel: ch)
        } else if multiView.slotTitles[0].isEmpty {
            let pool = allLiveStreams.isEmpty ? liveStreams : allLiveStreams
            if let first = pool.first { assignChannelToMultiView(slot: 0, channel: first) }
        }
    }

    func closeMultiView() {
        multiView.stopAll()
    }

    func assignChannelToMultiView(slot: Int, channel: XtreamLiveStream) {
        let url: URL? = channel.directURL.flatMap { URL(string: $0) } ?? client?.liveStreamURL(streamId: channel.streamId, ext: liveFormatExt)
        guard let finalURL = url else { return }
        multiView.play(slot: slot, title: channel.name, streamId: channel.streamId, url: finalURL, cachingMs: settings.networkCachingMs)
    }

    func zapLiveChannel(delta: Int) {
        guard activeIsLive, let currentId = activeLiveStreamId else { return }
        let list = liveStreams.isEmpty ? allLiveStreams : liveStreams
        guard let idx = list.firstIndex(where: { $0.streamId == currentId }) else { return }
        let nextIdx = (idx + delta + list.count) % list.count
        playLive(list[nextIdx])
    }

    func refreshPowerState() {
        guard let blob = IOPSCopyPowerSourcesInfo()?.takeRetainedValue() else {
            isOnBattery = false
            return
        }
        let sourceType = IOPSGetProvidingPowerSourceType(blob)?.takeRetainedValue() as String?
        isOnBattery = (sourceType == kIOPSBatteryPowerValue)
    }

    func setupKeyboardNavigation() {
        guard keyMonitor == nil else { return }
        keyMonitor = NSEvent.addLocalMonitorForEvents(matching: .keyDown) { [weak self] event in
            guard let self else { return event }
            // Do not hijack keys while user is typing in a TextField
            if let responder = NSApp.keyWindow?.firstResponder, responder is NSTextView {
                if event.keyCode == 53 { // Escape exits search/text focus cleanly
                    NSApp.keyWindow?.makeFirstResponder(nil)
                    return nil
                }
                return event
            }
            return self.handleKeyDown(event) ? nil : event
        }
    }

    private func handleKeyDown(_ event: NSEvent) -> Bool {
        guard isAuthenticated else { return false }
        let code = event.keyCode
        let mods = event.modifierFlags.intersection(.deviceIndependentFlagsMask)

        // 0. Global Cmd+K Instant Search
        if mods.contains(.command) && code == 40 { // 'K'
            if showingPlayer { stopPlayback() }
            if multiView.isActive { closeMultiView() }
            if selectedTab == .home { selectedTab = .live }
            showSearchBar = true
            return true
        }

        // 0b. Multi-View active: keys 1–4 switch audio, Esc closes Multi-View
        if multiView.isActive {
            switch code {
            case 53: closeMultiView(); return true
            case 18: multiView.selectAudio(slot: 0); return true // '1'
            case 19: multiView.selectAudio(slot: 1); return true // '2'
            case 20: multiView.selectAudio(slot: 2); return true // '3'
            case 21: multiView.selectAudio(slot: 3); return true // '4'
            default: return false
            }
        }

        // 1. Inside Fullscreen LibVLC Player (Pro shortcuts: F, M, S, A, P, Space, Arrows, Esc)
        if showingPlayer {
            switch code {
            case 53: // Escape
                stopPlayback(); return true
            case 49: // Space
                vlc.togglePlayPause(); return true
            case 3: // 'F' Fullscreen
                vlc.toggleFullscreen(); return true
            case 46: // 'M' Mute
                vlc.toggleMute(); return true
            case 1: // 'S' Next Subtitle track
                vlc.cycleSubtitleTrack(); return true
            case 0: // 'A' Next Audio track
                vlc.cycleAudioTrack(); return true
            case 35: // 'P' Toggle PiP
                vlc.togglePiP(); return true
            case 123: // Left arrow (-15s VOD or Prev channel Live)
                if activeIsLive { zapLiveChannel(delta: -1) } else { vlc.seekDelta(seconds: -15) }
                return true
            case 124: // Right arrow (+15s VOD or Next channel Live)
                if activeIsLive { zapLiveChannel(delta: 1) } else { vlc.seekDelta(seconds: 15) }
                return true
            case 126: // Up arrow (Volume +10%)
                vlc.setVolume(vlc.volume + 10); return true
            case 125: // Down arrow (Volume -10%)
                vlc.setVolume(vlc.volume - 10); return true
            default:
                return false
            }
        }

        // 2. Escape closes open modals / detail view / returns to Home
        if code == 53 {
            if showPinPrompt { showPinPrompt = false; return true }
            if showSettingsSheet { saveSettings(); showSettingsSheet = false; return true }
            if showProfilesSheet { addingAccountModal = false; showProfilesSheet = false; return true }
            if showingDetail { closeDetail(); return true }
            if selectedTab != .home { selectedTab = .home; return true }
            return false
        }

        if showSettingsSheet || showProfilesSheet || showingDetail || showPinPrompt { return false }

        // 3. Home Hub Arrow Navigation (Left/Right + Enter/Space)
        if selectedTab == .home {
            let maxIdx = replayChannels.isEmpty ? 2 : 3
            switch code {
            case 123: // Left
                focusedHomeIndex = max(0, focusedHomeIndex - 1); return true
            case 124: // Right
                focusedHomeIndex = min(maxIdx, focusedHomeIndex + 1); return true
            case 36, 76, 49: // Return / Enter / Space
                switch focusedHomeIndex {
                case 0: selectedTab = .live
                case 1: selectedTab = .movies
                case 2: selectedTab = .series
                default: selectedTab = replayChannels.isEmpty ? .live : .replay
                }
                return true
            default:
                return false
            }
        }

        // 4. Browse Views: Up/Down switches Left Categories, Left/Right switches Top Tabs
        var tabs: [NavTab] = [.live, .movies, .series]
        if !replayChannels.isEmpty { tabs.append(.replay) }
        tabs.append(.favorites)

        if code == 123 || code == 124 { // Left / Right switches tabs
            if let cur = tabs.firstIndex(of: selectedTab) {
                let next = code == 123 ? (cur - 1 + tabs.count) % tabs.count : (cur + 1) % tabs.count
                selectedTab = tabs[next]
                return true
            }
        } else if code == 125 || code == 126 { // Down / Up steps through left categories
            let delta = (code == 125) ? 1 : -1
            switch selectedTab {
            case .live:
                let ids = ["ALL"] + liveCategories.map(\.categoryId)
                let idx = ids.firstIndex(of: selectedLiveCat) ?? 0
                let target = ids[max(0, min(ids.count - 1, idx + delta))]
                Task { await selectLiveCategory(target) }
                return true
            case .movies:
                let ids = ["ALL"] + vodCategories.map(\.categoryId)
                let idx = ids.firstIndex(of: selectedVodCat) ?? 0
                let target = ids[max(0, min(ids.count - 1, idx + delta))]
                Task { await selectVodCategory(target) }
                return true
            case .series:
                let ids = ["ALL"] + seriesCategories.map(\.categoryId)
                let idx = ids.firstIndex(of: selectedSeriesCat) ?? 0
                let target = ids[max(0, min(ids.count - 1, idx + delta))]
                Task { await selectSeriesCategory(target) }
                return true
            default:
                return false
            }
        }
        return false
    }

    func log(_ msg: String) {
        let ts = ISO8601DateFormatter().string(from: Date())
        let line = "[\(ts)] \(msg)"
        logs.append(line)
        if logs.count > 250 { logs.removeFirst(logs.count - 250) }
        print("[BoxStreamMac] \(line)")
    }

    func saveSettings() {
        liveFormatExt = settings.defaultLiveFormat
        if let data = try? JSONEncoder().encode(settings) {
            UserDefaults.standard.set(data, forKey: settingsKey)
        }
    }

    private func saveProfiles() {
        let sanitized: [AccountProfile] = profiles.map { p in
            KeychainStore.save(password: p.password, account: p.id)
            var copy = p
            copy.password = "" // Never persist passwords in UserDefaults
            return copy
        }
        if let data = try? JSONEncoder().encode(sanitized) {
            UserDefaults.standard.set(data, forKey: profilesKey)
        }
        if let aid = activeProfileId { UserDefaults.standard.set(aid, forKey: activeProfileKey) }
    }

    func toggleFavorite(_ key: String) {
        if favorites.contains(key) { favorites.remove(key) } else { favorites.insert(key) }
        UserDefaults.standard.set(Array(favorites), forKey: favsKey)
        rebuildMenuBarMenu()
    }

    func checkForOtaUpdates(manual: Bool) async {
        if manual { otaCheckStatusText = l10n.isFrench ? "Vérification en cours..." : "Checking..." }
        if let manifest = await XtreamClient.checkOtaUpdate() {
            if manifest.build > CURRENT_MAC_BUILD {
                availableOtaUpdate = manifest
                otaCheckStatusText = "\(l10n.updateAvailable) : v\(manifest.version)"
                log("OTA disponible : v\(manifest.version) (build \(manifest.build))")
            } else {
                availableOtaUpdate = nil
                otaCheckStatusText = "\(l10n.upToDate) (v\(CURRENT_MAC_VERSION))"
            }
        } else if manual {
            otaCheckStatusText = "\(l10n.upToDate) (v\(CURRENT_MAC_VERSION))"
        }
    }

    private func filterAndSortCategories(_ cats: [XtreamCategory]) -> [XtreamCategory] {
        let filtered = settings.hideAdultCategories
            ? cats.filter {
                let n = $0.categoryName.lowercased()
                return !n.contains("adult") && !n.contains("xxx") && !n.contains("+18") && !n.contains("18+")
            }
            : cats
        return filtered.sorted { a, b in
            func rank(_ name: String) -> Int {
                let n = name.lowercased()
                if n.contains("récent") || n.contains("recent") || n.contains("nouveaut") || n.contains("2027") || n.contains("2026") { return 0 }
                if n.hasPrefix("fr") || n.contains("france") || n.contains("français") { return 1 }
                if n.hasPrefix("il") || n.contains("israel") { return 2 }
                return 3
            }
            return rank(a.categoryName) < rank(b.categoryName)
        }
    }

    // MARK: - Auth & Multi-Account
    func login() async {
        let prof = AccountProfile(
            name: profileNameInput.trimmingCharacters(in: .whitespaces).isEmpty
                ? (loginKind == .xtream ? username : "Playlist M3U")
                : profileNameInput.trimmingCharacters(in: .whitespaces),
            kind: loginKind,
            serverURL: serverURL,
            username: username,
            password: password,
            m3uURL: m3uURL
        )
        await addAndSwitchProfile(prof)
    }

    func addAndSwitchProfile(_ prof: AccountProfile) async {
        if let idx = profiles.firstIndex(where: { $0.kind == prof.kind && $0.serverURL == prof.serverURL && $0.username == prof.username && $0.m3uURL == prof.m3uURL }) {
            profiles[idx] = prof
        } else {
            profiles.append(prof)
        }
        saveProfiles()
        await switchProfile(prof)
    }

    func deleteProfile(_ prof: AccountProfile) {
        KeychainStore.delete(account: prof.id)
        profiles.removeAll { $0.id == prof.id }
        saveProfiles()
        if activeProfileId == prof.id, let next = profiles.first {
            Task { await switchProfile(next) }
        }
    }

    func switchProfile(_ prof: AccountProfile) async {
        stopPlayback()
        closeDetail()
        showProfilesSheet = false
        errorMessage = nil
        isLoading = true
        defer { isLoading = false }

        activeProfileId = prof.id
        parentalPinDraft = prof.parentalPin
        parentalUnlockedForSession = prof.parentalPin.isEmpty
        serverURL = prof.serverURL
        username = prof.username
        password = prof.password
        m3uURL = prof.m3uURL
        loginKind = prof.kind
        saveProfiles()

        allLiveStreams = []; allVodStreams = []; allSeriesItems = []; replayChannels = []

        if prof.kind == .m3u {
            do {
                let parsed = try await XtreamClient.fetchM3U(urlString: prof.m3uURL)
                self.client = nil
                self.userStatus = "M3U"
                self.accountExpDate = nil
                self.accountCreatedAt = nil
                self.accountIsTrial = false
                self.liveCategories = filterAndSortCategories(parsed.categories)
                self.allLiveStreams = parsed.streams
                self.liveStreams = Array(parsed.streams.prefix(400))
                self.vodCategories = []; self.vodStreams = []; self.seriesCategories = []; self.seriesItems = []
                self.selectedLiveCat = "ALL"
                self.isAuthenticated = true
                self.settings.lastSyncTimestamp = Date().timeIntervalSince1970
                saveSettings()
            } catch {
                self.errorMessage = error.localizedDescription
            }
            return
        }

        let c = XtreamClient(serverURL: prof.serverURL, username: prof.username, password: prof.password)
        do {
            let auth = try await c.authenticate()
            self.client = c
            if let ui = auth.userInfo {
                self.userStatus = ui.status ?? "Active"
                if let expStr = ui.expDate, let expTs = Double(expStr), expTs > 0 {
                    self.accountExpDate = Date(timeIntervalSince1970: expTs)
                } else { self.accountExpDate = nil }
                if let crStr = ui.createdAt, let crTs = Double(crStr), crTs > 0 {
                    self.accountCreatedAt = Date(timeIntervalSince1970: crTs)
                } else { self.accountCreatedAt = nil }
                self.accountIsTrial = (ui.isTrial == "1")
                self.accountActiveCons = ui.activeCons ?? "0"
                self.accountMaxCons = ui.maxConnections ?? "1"
                self.accountMessage = (ui.message ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                if let fmts = ui.allowedOutputFormats, !fmts.isEmpty {
                    self.allowedOutputFormats = fmts
                    if !fmts.contains(self.liveFormatExt) {
                        self.liveFormatExt = fmts.first ?? "ts"
                    }
                }
            }
            if let si = auth.serverInfo {
                self.serverTimezone = si.timezone ?? "UTC"
                self.serverProtocolStr = si.serverProtocol ?? "http"
                self.serverPortStr = si.port ?? "80"
            }
            self.isAuthenticated = true
            self.selectedTab = .home
            await loadInitialCatalog()
        } catch {
            self.errorMessage = error.localizedDescription
            log("ERREUR auth: \(error.localizedDescription)")
        }
    }

    func logout() {
        stopPlayback()
        closeDetail()
        isAuthenticated = false
        client = nil
    }

    func checkAutoSyncIfNeeded() async {
        let intervalSec = Double(max(1, min(5, settings.syncIntervalDays))) * 86400.0
        if Date().timeIntervalSince1970 - settings.lastSyncTimestamp >= intervalSec {
            log("Synchronisation automatique déclenchée (intervalle \(settings.syncIntervalDays)j)")
            await loadInitialCatalog()
        }
    }

    func loadInitialCatalog() async {
        guard let client else { return }
        isLoading = true
        defer { isLoading = false }
        do {
            async let lCats = client.fetchLiveCategories()
            async let vCats = client.fetchVodCategories()
            async let sCats = client.fetchSeriesCategories()

            self.liveCategories = filterAndSortCategories(try await lCats)
            self.vodCategories = filterAndSortCategories(try await vCats)
            self.seriesCategories = filterAndSortCategories(try await sCats)

            self.selectedLiveCat = liveCategories.first?.categoryId ?? "ALL"
            self.selectedVodCat = vodCategories.first?.categoryId ?? "ALL"
            self.selectedSeriesCat = seriesCategories.first?.categoryId ?? "ALL"

            async let lStreams = client.fetchLiveStreams(categoryId: selectedLiveCat == "ALL" ? nil : selectedLiveCat)
            async let vStreams = client.fetchVodStreams(categoryId: selectedVodCat == "ALL" ? nil : selectedVodCat)
            async let sItems = client.fetchSeries(categoryId: selectedSeriesCat == "ALL" ? nil : selectedSeriesCat)

            self.liveStreams = Array((try await lStreams).prefix(400))
            self.vodStreams = Array((try await vStreams).prefix(400))
            self.seriesItems = Array((try await sItems).prefix(400))
            self.featuredVod = vodStreams.first(where: { !($0.streamIcon ?? "").isEmpty }) ?? vodStreams.first
            self.featuredSeries = seriesItems.first(where: { !($0.cover ?? "").isEmpty }) ?? seriesItems.first

            self.settings.lastSyncTimestamp = Date().timeIntervalSince1970
            saveSettings()

            Task { [weak self] in await self?.indexFullCatalogInBackground() }
        } catch {
            errorMessage = error.localizedDescription
            log("ERREUR catalogue: \(error.localizedDescription)")
        }
    }

    private func indexFullCatalogInBackground() async {
        guard let client else { return }
        async let liveTask = client.fetchLiveStreams(categoryId: nil)
        async let vodTask = client.fetchVodStreams(categoryId: nil)
        async let serTask = client.fetchSeries(categoryId: nil)

        let fullLive = (try? await liveTask) ?? []
        let fullVod = (try? await vodTask) ?? []
        let fullSer = (try? await serTask) ?? []

        let liveCatsSnapshot = self.liveCategories

        // Build O(1) category lookup dictionaries + Replay categories + Regions off the main thread
        let built = await Task.detached(priority: .userInitiated) {
            var lMap: [String: [XtreamLiveStream]] = [:]
            var rList: [XtreamLiveStream] = []
            var rMap: [String: [XtreamLiveStream]] = [:]
            for ch in fullLive {
                let cid = ch.categoryId ?? ""
                lMap[cid, default: []].append(ch)
                if ch.tvArchive == 1 {
                    rList.append(ch)
                    rMap[cid, default: []].append(ch)
                }
            }
            var vMap: [String: [XtreamVodStream]] = [:]
            for m in fullVod { vMap[m.categoryId ?? "", default: []].append(m) }
            var sMap: [String: [XtreamSeriesItem]] = [:]
            for s in fullSer { sMap[s.categoryId ?? "", default: []].append(s) }

            let repCats = liveCatsSnapshot.filter { !(rMap[$0.categoryId] ?? []).isEmpty }

            // Detect available countries/languages from category titles
            let regionRules: [(String, [String])] = [
                ("🇫🇷 France", ["fr", "france", "français"]),
                ("🇮🇱 Israël", ["il", "israel", "hebrew", "hébreu"]),
                ("🇬🇧 UK", ["uk", "united kingdom", "england"]),
                ("🇺🇸 USA", ["us", "usa", "united states"]),
                ("🇪🇸 Espagne", ["es", "spain", "españa"]),
                ("🇮🇹 Italie", ["it", "italy", "italia"]),
                ("🇩🇪 Allemagne", ["de", "germany", "deutsch"]),
                ("🇵🇹 Portugal", ["pt", "portugal", "brazil", "br"]),
                ("🌍 Arabe", ["ar", "arab", "bein", "mbc"]),
                ("🇹🇷 Turquie", ["tr", "turkey", "türk"]),
                ("🇧🇪 Belgique", ["be", "belgium", "belgique"]),
                ("🇨🇭 Suisse", ["ch", "swiss", "suisse"]),
                ("🇨🇦 Canada", ["ca", "canada", "québec", "quebec"]),
                ("⚽ Sports", ["sport", "foot", "dazn", "canal+"])
            ]
            var foundRegions: [String] = []
            let allCatNames = liveCatsSnapshot.map { $0.categoryName.lowercased() }
            for (label, tokens) in regionRules {
                if allCatNames.contains(where: { name in tokens.contains(where: { tok in name.contains(tok) }) }) {
                    foundRegions.append(label)
                }
            }
            return (lMap, vMap, sMap, rList, rMap, repCats, foundRegions)
        }.value

        self.allLiveStreams = fullLive
        self.allVodStreams = fullVod
        self.allSeriesItems = fullSer
        self.liveByCat = built.0
        self.vodByCat = built.1
        self.seriesByCat = built.2
        self.replayChannels = built.3
        self.replayByCat = built.4
        self.replayCategories = built.5
        self.detectedRegions = built.6
        self.catalogTotalItems = fullLive.count + fullVod.count + fullSer.count

        // Auto-enable Ultimate Performance Mode for huge catalogs (>15,000 items) to eliminate micro-lags
        if self.catalogTotalItems > 15_000 && !self.settings.ultimatePerfMode {
            self.settings.ultimatePerfMode = true
            self.saveSettings()
            self.log("Mode Performance Ultime activé automatiquement (\(self.catalogTotalItems) médias indexés)")
        }

        if self.selectedReplayChannel == nil, let firstRep = self.replayChannels.first {
            Task { await self.loadReplaySchedule(for: firstRep) }
        }
        self.rebuildMenuBarMenu()
        self.scheduleDebouncedSearch()
    }

    func scheduleDebouncedSearch() {
        searchTask?.cancel()
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        let sortRecent = sortByRecent
        if q.isEmpty {
            searchLiveResults = []
            searchVodResults = []
            searchSeriesResults = []
            return
        }
        let lPool = allLiveStreams.isEmpty ? liveStreams : allLiveStreams
        let vPool = allVodStreams.isEmpty ? vodStreams : allVodStreams
        let sPool = allSeriesItems.isEmpty ? seriesItems : allSeriesItems
        searchTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 160_000_000)
            guard !Task.isCancelled else { return }
            let results = await Task.detached(priority: .userInitiated) {
                let lRes = Array(lPool.filter { $0.name.localizedCaseInsensitiveContains(q) }.prefix(180))
                var vRes = Array(vPool.filter { $0.name.localizedCaseInsensitiveContains(q) }.prefix(180))
                var sRes = Array(sPool.filter { $0.name.localizedCaseInsensitiveContains(q) }.prefix(180))
                if sortRecent {
                    vRes.sort { $0.added > $1.added }
                    sRes.sort { $0.lastModified > $1.lastModified }
                }
                return (lRes, vRes, sRes)
            }.value
            guard !Task.isCancelled else { return }
            self?.searchLiveResults = results.0
            self?.searchVodResults = results.1
            self?.searchSeriesResults = results.2
        }
    }

    var filteredReplayChannels: [XtreamLiveStream] {
        let base = selectedReplayCat == "ALL" ? replayChannels : (replayByCat[selectedReplayCat] ?? [])
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        if q.isEmpty { return Array(base.prefix(250)) }
        return Array(base.filter { $0.name.localizedCaseInsensitiveContains(q) }.prefix(200))
    }

    var replayProgramsForSelectedDay: [XtreamEpgItem] {
        guard !selectedReplayDay.isEmpty else { return Array(replayPrograms.prefix(80)) }
        return replayPrograms.filter { String($0.start.prefix(10)) == selectedReplayDay }
    }

    func selectReplayCategory(_ catId: String) {
        selectedReplayCat = catId
        let chs = filteredReplayChannels
        if let first = chs.first, selectedReplayChannel?.streamId != first.streamId {
            Task { await loadReplaySchedule(for: first) }
        }
    }

    func formatReplayDayLabel(_ dayKey: String) -> String {
        let f = DateFormatter(); f.dateFormat = "yyyy-MM-dd"
        let today = f.string(from: Date())
        let yest = f.string(from: Date().addingTimeInterval(-86400))
        if dayKey == today { return l10n.isFrench ? "Aujourd'hui" : "Today" }
        if dayKey == yest { return l10n.isFrench ? "Hier" : "Yesterday" }
        if let d = f.date(from: dayKey) {
            let out = DateFormatter()
            out.locale = Locale(identifier: l10n.isFrench ? "fr_FR" : "en_US")
            out.dateFormat = "EEE d MMM"
            return out.string(from: d).capitalized
        }
        return dayKey
    }

    func selectLiveCategory(_ catId: String) async {
        let catName = liveCategories.first(where: { $0.categoryId == catId })?.categoryName ?? ""
        requestCategoryUnlockIfNeeded(categoryName: catName) {
            Task { @MainActor in
                self.selectedLiveCat = catId
                if catId == "ALL" {
                    if !self.allLiveStreams.isEmpty { self.liveStreams = Array(self.allLiveStreams.prefix(240)); return }
                    if let client = self.client, let items = try? await client.fetchLiveStreams(categoryId: nil) { self.allLiveStreams = items; self.liveStreams = Array(items.prefix(240)) }
                    return
                }
                if let cached = self.liveByCat[catId] { self.liveStreams = Array(cached.prefix(240)) }
                else if let client = self.client, let items = try? await client.fetchLiveStreams(categoryId: catId) { self.liveStreams = Array(items.prefix(240)) }
            }
        }
    }

    func selectVodCategory(_ catId: String) async {
        let catName = vodCategories.first(where: { $0.categoryId == catId })?.categoryName ?? ""
        requestCategoryUnlockIfNeeded(categoryName: catName) {
            Task { @MainActor in
                self.selectedVodCat = catId
                if catId == "ALL" {
                    if !self.allVodStreams.isEmpty { self.vodStreams = Array(self.allVodStreams.prefix(200)); return }
                    if let client = self.client, let items = try? await client.fetchVodStreams(categoryId: nil) { self.allVodStreams = items; self.vodStreams = Array(items.prefix(200)) }
                    return
                }
                if let cached = self.vodByCat[catId] { self.vodStreams = Array(cached.prefix(200)) }
                else if let client = self.client, let items = try? await client.fetchVodStreams(categoryId: catId) { self.vodStreams = Array(items.prefix(200)) }
            }
        }
    }

    func selectSeriesCategory(_ catId: String) async {
        let catName = seriesCategories.first(where: { $0.categoryId == catId })?.categoryName ?? ""
        requestCategoryUnlockIfNeeded(categoryName: catName) {
            Task { @MainActor in
                self.selectedSeriesCat = catId
                if catId == "ALL" {
                    if !self.allSeriesItems.isEmpty { self.seriesItems = Array(self.allSeriesItems.prefix(200)); return }
                    if let client = self.client, let items = try? await client.fetchSeries(categoryId: nil) { self.allSeriesItems = items; self.seriesItems = Array(items.prefix(200)) }
                    return
                }
                if let cached = self.seriesByCat[catId] { self.seriesItems = Array(cached.prefix(200)) }
                else if let client = self.client, let items = try? await client.fetchSeries(categoryId: catId) { self.seriesItems = Array(items.prefix(200)) }
            }
        }
    }

    // MARK: - Detail Page Loader (ALL Xtream Extra Fields Activated!)
    func openVodDetail(_ vod: XtreamVodStream) {
        detailIsSeries = false; detailVod = vod; detailSeries = nil
        detailTitle = vod.name; detailOriginalTitle = nil
        detailPosterURL = vod.streamIcon; detailBackdropURL = vod.streamIcon
        detailPlot = ""; detailDirector = nil; detailCountry = nil; detailAgeRating = nil
        detailCast = nil; detailGenre = nil; detailYear = nil; detailDuration = nil
        detailRating = vod.rating; detailYoutubeTrailer = nil; detailTechBadges = []
        detailFavoriteKey = "vod:\(vod.streamId)"; detailSeasons = []; detailEpisodes = []
        showingDetail = true; isLoadingDetail = true

        Task {
            defer { isLoadingDetail = false }
            if let client, let res = try? await client.fetchVodInfo(vodId: vod.streamId), let info = res.info {
                if let bp = info.backdropPath?.first, !bp.isEmpty { detailBackdropURL = bp }
                if let img = info.coverBig ?? info.movieImage, !img.isEmpty { detailPosterURL = img }
                detailOriginalTitle = info.oName
                detailPlot = info.plot ?? ""
                detailDirector = info.director
                detailCountry = info.country
                detailAgeRating = (info.age?.isEmpty == false ? info.age : info.mpaaRating)
                detailCast = info.cast
                detailGenre = info.genre
                detailYear = info.releaseDate?.prefix(4).description
                detailDuration = info.duration
                if let r = info.rating, !r.isEmpty { detailRating = r }
                detailYoutubeTrailer = info.youtubeTrailer

                var badges: [String] = []
                if let v = info.video {
                    if let h = v.height, h > 0 { badges.append(h >= 2100 ? "4K UHD" : h >= 1000 ? "1080p FHD" : "720p HD") }
                    if let vc = v.codecName, !vc.isEmpty { badges.append(vc.uppercased()) }
                }
                if let a = info.audio, let ac = a.codecName, !ac.isEmpty {
                    let ch = (a.channels ?? 2) >= 6 ? "5.1" : "2.0"
                    badges.append("\(ac.uppercased()) \(ch)")
                }
                if let br = info.bitrate, br > 0 {
                    badges.append(String(format: "%.1f Mbps", Double(br) / 1000.0))
                }
                if let ext = vod.containerExtension, !ext.isEmpty { badges.append(ext.uppercased()) }
                detailTechBadges = badges
            }
        }
    }

    func openSeriesDetail(_ series: XtreamSeriesItem) {
        detailIsSeries = true; detailVod = nil; detailSeries = series
        detailTitle = series.name; detailOriginalTitle = nil
        detailPosterURL = series.cover; detailBackdropURL = series.cover
        detailPlot = series.plot ?? ""; detailDirector = series.director; detailCountry = nil; detailAgeRating = nil
        detailCast = nil; detailGenre = series.genre
        detailYear = series.releaseDate?.prefix(4).description
        detailDuration = series.episodeRunTime.map { "\($0) min/ep" }
        detailRating = series.rating; detailYoutubeTrailer = series.youtubeTrailer; detailTechBadges = []
        detailFavoriteKey = "series:\(series.seriesId)"; detailSeasons = []; detailEpisodes = []
        selectedDetailSeason = 1; showingDetail = true; isLoadingDetail = true

        Task {
            defer { isLoadingDetail = false }
            if let client, let res = try? await client.fetchSeriesInfo(seriesId: series.seriesId) {
                if let seasons = res.seasons { detailSeasons = seasons }
                if let info = res.info {
                    if let bp = info.backdropPath?.first, !bp.isEmpty { detailBackdropURL = bp }
                    if let p = info.plot, !p.isEmpty { detailPlot = p }
                    detailDirector = info.director ?? detailDirector
                    detailCast = info.cast
                    if let g = info.genre, !g.isEmpty { detailGenre = g }
                    if let rd = info.releaseDate, !rd.isEmpty { detailYear = String(rd.prefix(4)) }
                    if let rt = info.episodeRunTime, !rt.isEmpty { detailDuration = "\(rt) min/ep" }
                    if let r = info.rating, !r.isEmpty { detailRating = r }
                    if let yt = info.youtubeTrailer, !yt.isEmpty { detailYoutubeTrailer = yt }
                }
                if let epMap = res.episodes {
                    let flat = epMap.keys.sorted { (Int($0) ?? 0) < (Int($1) ?? 0) }.flatMap { epMap[$0] ?? [] }
                    detailEpisodes = flat
                    selectedDetailSeason = flat.first?.season ?? 1
                }
            }
        }
    }

    func closeDetail() { showingDetail = false }

    // MARK: - Replay & Playback
    func loadReplaySchedule(for channel: XtreamLiveStream) async {
        selectedReplayChannel = channel; loadingReplayPrograms = true; replayPrograms = []; replayDays = []; selectedReplayDay = ""
        defer { loadingReplayPrograms = false }
        if let client, let items = try? await client.fetchEpgTable(streamId: channel.streamId) {
            let now = Int64(Date().timeIntervalSince1970)
            let filtered = Array(items.filter { $0.hasArchive == 1 || $0.stopTimestamp < now }.reversed())
            replayPrograms = filtered
            let days = Array(Set(filtered.map { String($0.start.prefix(10)) }).filter { !$0.isEmpty }).sorted(by: >)
            replayDays = days
            selectedReplayDay = days.first ?? ""
        }
    }

    func playReplayProgram(_ prog: XtreamEpgItem, channel: XtreamLiveStream) {
        guard let client else { return }
        let durMin = max(15, Int((prog.stopTimestamp - prog.startTimestamp) / 60))
        guard let url = client.replayStreamURL(streamId: channel.streamId, startTimestamp: prog.startTimestamp, durationMinutes: durMin) else { return }
        activeIsLive = false; activeLiveStreamId = nil; activeFavoriteKey = "live:\(channel.streamId)"
        activeTitle = "\(channel.name) — \(prog.title)"; activeSubtitle = "Replay · \(prog.start)"; activeEpgLine = ""
        showingPlayer = true
        vlc.play(url: url, networkCachingMs: settings.networkCachingMs)
    }

    func playLive(_ stream: XtreamLiveStream) {
        let url: URL? = stream.directURL.flatMap { URL(string: $0) } ?? client?.liveStreamURL(streamId: stream.streamId, ext: liveFormatExt)
        guard let finalURL = url else { return }
        activeIsLive = true; activeLiveStreamId = stream.streamId; activeFavoriteKey = "live:\(stream.streamId)"
        activeMediaKey = nil; activeStreamURLString = finalURL.absoluteString; activePosterURL = stream.streamIcon
        activeTitle = stream.num > 0 ? "#\(stream.num) · \(stream.name)" : stream.name
        activeSubtitle = "\(l10n.liveTV) · \(liveFormatExt.uppercased())"
        activeEpgLine = ""
        showingPlayer = true
        vlc.play(url: finalURL, networkCachingMs: settings.networkCachingMs, title: activeTitle, subtitle: activeSubtitle)

        // Load live Short EPG (Now & Next) for Player OSD + macOS Now Playing!
        if let client {
            Task {
                if let epg = try? await client.fetchShortEpg(streamId: stream.streamId, limit: 2), let nowProg = epg.first {
                    let nextStr = epg.count > 1 ? "  •  Suivant : \(epg[1].title)" : ""
                    self.activeEpgLine = "En cours : \(nowProg.title)\(nextStr)"
                    self.vlc.updateNowPlaying(title: self.activeTitle, artist: nowProg.title)
                }
            }
        }
    }

    func toggleLiveFormat() {
        liveFormatExt = (liveFormatExt == "ts") ? "m3u8" : "ts"
        if activeIsLive, let sid = activeLiveStreamId, let client,
           let url = client.liveStreamURL(streamId: sid, ext: liveFormatExt) {
            activeSubtitle = "\(l10n.liveTV) · \(liveFormatExt.uppercased())"
            vlc.play(url: url, networkCachingMs: settings.networkCachingMs, title: activeTitle, subtitle: activeSubtitle)
        }
    }

    func playVod(_ vod: XtreamVodStream, resumeMs: Int64 = 0) {
        guard let client, let url = client.vodStreamURL(streamId: vod.streamId, ext: vod.containerExtension) else { return }
        activeIsLive = false; activeLiveStreamId = nil; activeFavoriteKey = "vod:\(vod.streamId)"
        activeMediaKey = "vod:\(vod.streamId)"; activeStreamURLString = url.absoluteString; activePosterURL = vod.streamIcon
        activeTitle = vod.name; activeSubtitle = "\(l10n.movies) · \((vod.containerExtension ?? "mp4").uppercased())"; activeEpgLine = ""
        showingPlayer = true
        vlc.play(url: url, networkCachingMs: settings.networkCachingMs, resumeMs: resumeMs, title: activeTitle, subtitle: activeSubtitle)
    }

    func playEpisode(_ ep: XtreamEpisode, seriesName: String, resumeMs: Int64 = 0) {
        guard let client, let url = client.seriesEpisodeURL(episodeId: ep.id, ext: ep.containerExtension) else { return }
        activeIsLive = false; activeLiveStreamId = nil; activeFavoriteKey = nil
        activeMediaKey = "ep:\(ep.id)"; activeStreamURLString = url.absoluteString; activePosterURL = detailPosterURL
        activeTitle = "\(seriesName) — S\(ep.season)E\(ep.episodeNum)"; activeSubtitle = ep.title; activeEpgLine = ""
        showingPlayer = true
        vlc.play(url: url, networkCachingMs: settings.networkCachingMs, resumeMs: resumeMs, title: activeTitle, subtitle: activeSubtitle)
    }

    func stopPlayback() {
        recordCurrentWatchProgress(curMs: vlc.currentTimeMs, durMs: vlc.durationMs)
        vlc.stop()
        showingPlayer = false
    }
}

func formatMs(_ ms: Int64) -> String {
    let totalSec = max(0, Int(ms / 1000))
    let h = totalSec / 3600, m = (totalSec % 3600) / 60, s = totalSec % 60
    return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%02d:%02d", m, s)
}

// MARK: - Login View
struct LoginView: View {
    @ObservedObject var vm: AppViewModel

    var body: some View {
        let t = vm.l10n
        ZStack {
            HomeBackgroundView(style: vm.settings.backgroundStyle, isLight: vm.settings.themeMode == .light, reduceEffects: vm.reduceBackgroundEffects, fallbackPosterURL: nil)

            VStack(spacing: 22) {
                HStack(spacing: 14) {
                    BoxStreamLogoView(size: 58)
                    VStack(alignment: .leading, spacing: 2) {
                        BoxStreamWordmark(fontSize: 32, betaText: t.betaBadge)
                        Text("APPLE TV EDITION · LIBVLC 4K ALL-CODECS")
                            .font(.system(size: 10.5, weight: .bold)).tracking(1.3).foregroundStyle(BSColors.textSecondary)
                    }
                }

                Picker("", selection: $vm.loginKind) {
                    Text("Xtream Codes").tag(AccountKind.xtream)
                    Text("M3U / M3U8").tag(AccountKind.m3u)
                }
                .pickerStyle(.segmented)
                .frame(width: 400)

                VStack(alignment: .leading, spacing: 12) {
                    if vm.loginKind == .xtream {
                        TextField("URL (http://...)", text: $vm.serverURL)
                            .textFieldStyle(.plain).padding(11).background(Color.black.opacity(0.45)).cornerRadius(12)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(BSColors.borderGlass, lineWidth: 1))
                        TextField(t.isFrench ? "Nom d'utilisateur" : "Username", text: $vm.username)
                            .textFieldStyle(.plain).padding(11).background(Color.black.opacity(0.45)).cornerRadius(12)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(BSColors.borderGlass, lineWidth: 1))
                        SecureField(t.isFrench ? "Mot de passe" : "Password", text: $vm.password)
                            .textFieldStyle(.plain).padding(11).background(Color.black.opacity(0.45)).cornerRadius(12)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(BSColors.borderGlass, lineWidth: 1))
                    } else {
                        TextField(t.isFrench ? "Nom du profil" : "Profile name", text: $vm.profileNameInput)
                            .textFieldStyle(.plain).padding(11).background(Color.black.opacity(0.45)).cornerRadius(12)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(BSColors.borderGlass, lineWidth: 1))
                        TextField("URL M3U / M3U8", text: $vm.m3uURL)
                            .textFieldStyle(.plain).padding(11).background(Color.black.opacity(0.45)).cornerRadius(12)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(BSColors.borderGlass, lineWidth: 1))
                    }
                }
                .frame(width: 400)

                if let err = vm.errorMessage {
                    Text(err).foregroundStyle(BSColors.dangerRed).font(.footnote)
                }

                Button { Task { await vm.login() } } label: {
                    HStack(spacing: 8) {
                        if vm.isLoading { ProgressView().controlSize(.small) }
                        Text(vm.isLoading ? t.connecting : t.login).font(.system(size: 15, weight: .bold)).foregroundStyle(.black)
                    }
                    .frame(width: 400, height: 46).background(BSColors.gold).cornerRadius(14)
                }
                .buttonStyle(.plain)
                .disabled(vm.isLoading || (vm.loginKind == .xtream ? (vm.serverURL.isEmpty || vm.username.isEmpty || vm.password.isEmpty) : vm.m3uURL.isEmpty))

                Text(vm.codecProfile.badgeText).font(.system(size: 11, weight: .medium)).foregroundStyle(BSColors.textSecondary)
            }
            .padding(44)
            .background(.ultraThinMaterial)
            .background(BSColors.bgSurface.opacity(0.76))
            .cornerRadius(28)
            .overlay(RoundedRectangle(cornerRadius: 28).stroke(BSColors.borderGlass, lineWidth: 1))
            .shadow(color: .black.opacity(0.65), radius: 40, y: 16)
        }
        .frame(minWidth: 1020, minHeight: 680)
    }
}

// MARK: - Apple TV Home Hub (Custom Backgrounds + Expiration Date + OTA Banner + Replay)
struct AppleTVHomeHubView: View {
    @ObservedObject var vm: AppViewModel

    private var formattedTime: String {
        let f = DateFormatter(); f.dateFormat = "HH:mm"; return f.string(from: Date())
    }

    private var formattedDate: String {
        let f = DateFormatter()
        f.locale = Locale(identifier: vm.l10n.isFrench ? "fr_FR" : "en_US")
        f.dateFormat = "EEEE d MMMM"
        return f.string(from: Date()).capitalized
    }

    var body: some View {
        let t = vm.l10n
        let isExpiringSoon = (vm.accountExpiryDaysRemaining ?? 999) <= 7

        ZStack {
            HomeBackgroundView(
                style: vm.settings.backgroundStyle,
                isLight: vm.settings.themeMode == .light,
                reduceEffects: vm.reduceBackgroundEffects,
                fallbackPosterURL: vm.featuredVod?.streamIcon
            )

            VStack(spacing: 0) {
                // Top Bar — Clean 3-column HStack so expiration pill NEVER overlaps the centered BoxStream logo
                HStack(alignment: .center, spacing: 16) {
                    // Left: Compact Account Status & Expiration Pill
                    HStack(spacing: 7) {
                        Circle()
                            .fill(isExpiringSoon ? BSColors.warningOrange : BSColors.successGreen)
                            .frame(width: 8, height: 8)
                        Text(vm.accountIsTrial ? t.trialBadge : t.activeSub)
                            .font(.system(size: 11, weight: .bold))
                            .foregroundStyle(BSColors.gold)
                            .lineLimit(1)
                        Text("•")
                            .foregroundStyle(BSColors.textSecondary)
                        Text(vm.accountExpiryShortText)
                            .font(.system(size: 11.5, weight: .semibold))
                            .foregroundStyle(isExpiringSoon ? BSColors.warningOrange : BSColors.textPrimary)
                            .lineLimit(1)
                            .truncationMode(.tail)
                    }
                    .padding(.horizontal, 12).padding(.vertical, 7)
                    .background(.ultraThinMaterial)
                    .background(BSColors.bgGlass)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(isExpiringSoon ? BSColors.warningOrange : BSColors.borderGlass, lineWidth: 1))
                    .frame(maxWidth: 310, alignment: .leading)

                    Spacer(minLength: 12)

                    // Center: Official BoxStream Logo (always centered & protected)
                    HStack(spacing: 12) {
                        BoxStreamLogoView(size: 40)
                        BoxStreamWordmark(fontSize: 28, betaText: t.betaBadge)
                    }
                    .layoutPriority(2)

                    Spacer(minLength: 12)

                    // Right: Settings & Multi-Account Profiles
                    HStack(spacing: 12) {
                        Button { vm.showSettingsSheet = true } label: {
                            Image(systemName: "gearshape.fill")
                                .font(.system(size: 16)).foregroundStyle(BSColors.textPrimary)
                                .frame(width: 42, height: 42).background(BSColors.bgGlassStrong).clipShape(Circle())
                                .overlay(Circle().stroke(BSColors.borderGlass, lineWidth: 1))
                        }
                        .buttonStyle(.plain)

                        Button { vm.showProfilesSheet = true } label: {
                            Image(systemName: "person.crop.circle.fill")
                                .font(.system(size: 18)).foregroundStyle(BSColors.gold)
                                .frame(width: 42, height: 42).background(BSColors.bgGlassStrong).clipShape(Circle())
                                .overlay(Circle().stroke(BSColors.gold.opacity(0.55), lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                    .frame(maxWidth: 310, alignment: .trailing)
                }
                .padding(.horizontal, 36)
                .padding(.top, 32)

                // Optional OTA Update Banner or Server Message Banner
                if let ota = vm.availableOtaUpdate {
                    HStack(spacing: 12) {
                        Image(systemName: "sparkles").foregroundStyle(.black)
                        Text("\(t.updateAvailable) : BoxStream v\(ota.version) — \(ota.notes ?? "")")
                            .font(.caption.bold()).foregroundStyle(.black).lineLimit(1)
                        Spacer()
                        Button(t.downloadUpdate) {
                            if let u = URL(string: ota.downloadUrl) { NSWorkspace.shared.open(u) }
                        }
                        .buttonStyle(.borderedProminent).tint(.black)
                    }
                    .padding(.horizontal, 18).padding(.vertical, 9)
                    .background(BSColors.gold)
                    .cornerRadius(14)
                    .padding(.horizontal, 44)
                    .padding(.top, 14)
                } else if !vm.accountMessage.isEmpty {
                    Text(vm.accountMessage)
                        .font(.caption.bold()).foregroundStyle(BSColors.gold)
                        .padding(.horizontal, 16).padding(.vertical, 6)
                        .background(BSColors.bgGlass).clipShape(Capsule())
                        .padding(.top, 12)
                }

                Spacer()

                // Hero Glass Cards (Dynamic hover + arrow-key focus glow!)
                HStack(spacing: 22) {
                    HubGlassCard(
                        title: t.liveTV,
                        countText: "+\(max(vm.allLiveStreams.count, vm.liveStreams.count)) \(t.channelsLabel)",
                        subtitle: "4K & Full HD · LibVLC",
                        icon: "tv",
                        isSelected: vm.focusedHomeIndex == 0
                    ) { vm.selectedTab = .live }
                    .onHover { if $0 { vm.focusedHomeIndex = 0 } }

                    HubGlassCard(
                        title: t.movies,
                        countText: "+\(max(vm.allVodStreams.count, vm.vodStreams.count)) \(t.moviesLabel)",
                        subtitle: "4K HDR · YouTube Trailers",
                        icon: "film",
                        isSelected: vm.focusedHomeIndex == 1
                    ) { vm.selectedTab = .movies }
                    .onHover { if $0 { vm.focusedHomeIndex = 1 } }

                    HubGlassCard(
                        title: t.series,
                        countText: "+\(max(vm.allSeriesItems.count, vm.seriesItems.count)) \(t.seriesLabel)",
                        subtitle: t.isFrench ? "Saisons & Épisodes" : "Seasons & Episodes",
                        icon: "play.rectangle.on.rectangle",
                        isSelected: vm.focusedHomeIndex == 2
                    ) { vm.selectedTab = .series }
                    .onHover { if $0 { vm.focusedHomeIndex = 2 } }

                    if !vm.replayChannels.isEmpty {
                        HubGlassCard(
                            title: t.replay,
                            countText: "\(vm.replayChannels.count) \(t.channelsLabel)",
                            subtitle: "Catch-up 7j",
                            icon: "clock.arrow.circlepath",
                            isSelected: vm.focusedHomeIndex == 3
                        ) { vm.selectedTab = .replay }
                        .onHover { if $0 { vm.focusedHomeIndex = 3 } }
                    }
                }
                .animation(.spring(response: 0.24, dampingFraction: 0.82), value: vm.focusedHomeIndex)
                .padding(.horizontal, 44)

                // Continue Watching Strip (VOD & Episodes with saved timecode)
                if !vm.watchHistory.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 8) {
                            Image(systemName: "play.circle.fill").foregroundStyle(BSColors.gold)
                            Text(t.continueWatching).font(.subheadline.bold()).foregroundStyle(BSColors.textPrimary)
                        }
                        .padding(.horizontal, 48)

                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 14) {
                                ForEach(vm.watchHistory.prefix(6)) { item in
                                    Button { vm.resumeWatchHistoryItem(item) } label: {
                                        VStack(alignment: .leading, spacing: 6) {
                                            HStack {
                                                Text(item.title).font(.caption.bold()).foregroundStyle(BSColors.textPrimary).lineLimit(1)
                                                Spacer()
                                                Text(formatMs(item.positionMs))
                                                    .font(.system(size: 10.5, weight: .bold).monospacedDigit())
                                                    .foregroundStyle(BSColors.gold)
                                            }
                                            GeometryReader { g in
                                                ZStack(alignment: .leading) {
                                                    Capsule().fill(Color.white.opacity(0.18)).frame(height: 4)
                                                    Capsule().fill(BSColors.gold).frame(width: max(8, g.size.width * item.fraction), height: 4)
                                                }
                                            }
                                            .frame(height: 4)
                                        }
                                        .padding(.horizontal, 14).padding(.vertical, 10)
                                        .frame(width: 240)
                                        .background(.ultraThinMaterial)
                                        .background(BSColors.bgGlass)
                                        .cornerRadius(14)
                                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(BSColors.borderGlass, lineWidth: 1))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.horizontal, 48)
                        }
                    }
                    .padding(.top, 18)
                }

                Spacer()

                // Bottom Bar
                HStack(alignment: .center) {
                    HStack(spacing: 14) {
                        Button { vm.openMultiView() } label: {
                            HStack(spacing: 8) {
                                Image(systemName: "rectangle.split.2x2.fill").foregroundStyle(.black)
                                    .frame(width: 34, height: 34).background(BSColors.gold).clipShape(Circle())
                                Text(t.multiView).font(.system(size: 13.5, weight: .bold)).foregroundStyle(BSColors.gold)
                            }
                            .padding(.trailing, 12).padding(.vertical, 2)
                            .background(BSColors.gold.opacity(0.14)).clipShape(Capsule())
                            .overlay(Capsule().stroke(BSColors.gold.opacity(0.45), lineWidth: 1))
                        }
                        .buttonStyle(.plain)

                        Button { vm.selectedTab = .favorites } label: {
                            HStack(spacing: 10) {
                                Image(systemName: "heart.fill").foregroundStyle(BSColors.gold)
                                    .frame(width: 36, height: 36).background(BSColors.bgGlassStrong).clipShape(Circle())
                                Text("\(t.myFavorites) (\(vm.favorites.count))")
                                    .font(.system(size: 14, weight: .semibold)).foregroundStyle(BSColors.textPrimary)
                            }
                        }
                        .buttonStyle(.plain)

                        Button { Task { await vm.loadInitialCatalog() } } label: {
                            HStack(spacing: 8) {
                                Image(systemName: "arrow.clockwise").foregroundStyle(BSColors.textPrimary)
                                    .frame(width: 36, height: 36).background(BSColors.bgGlass).clipShape(Circle())
                                Text(t.syncNow).font(.system(size: 14, weight: .medium)).foregroundStyle(BSColors.textSecondary)
                            }
                        }
                        .buttonStyle(.plain)
                    }

                    Spacer()

                    HStack(spacing: 20) {
                        Text(formattedTime).font(.system(size: 28, weight: .light, design: .rounded)).foregroundStyle(BSColors.textPrimary)
                        Rectangle().fill(Color.white.opacity(0.25)).frame(width: 1, height: 28)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(formattedDate).font(.system(size: 14, weight: .semibold)).foregroundStyle(BSColors.textPrimary)
                            Text("\(vm.accountConnectionsText)  •  Sync \(vm.settings.syncIntervalDays)j  •  LibVLC 4K")
                                .font(.system(size: 11.5)).foregroundStyle(BSColors.gold)
                        }
                    }
                }
                .padding(.horizontal, 48)
                .padding(.bottom, 34)
            }
        }
        .onAppear {
            Task { await vm.checkAutoSyncIfNeeded() }
        }
    }
}

struct HubGlassCard: View {
    let title: String
    let countText: String
    let subtitle: String
    let icon: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            ZStack(alignment: .top) {
                if isSelected {
                    Capsule().fill(BSColors.gold).frame(width: 100, height: 8).offset(y: -4)
                        .shadow(color: BSColors.gold.opacity(0.85), radius: 14, y: 2)
                }
                VStack(alignment: .leading, spacing: 0) {
                    Text(title).font(.system(size: 24, weight: .bold, design: .rounded)).foregroundStyle(BSColors.textPrimary)
                    Spacer()
                    HStack(alignment: .bottom) {
                        VStack(alignment: .leading, spacing: 5) {
                            Text(countText).font(.system(size: 15, weight: .semibold)).foregroundStyle(.white.opacity(0.92))
                            Text(subtitle).font(.system(size: 11.5)).foregroundStyle(BSColors.textSecondary).lineLimit(2)
                        }
                        Spacer()
                        Image(systemName: icon).font(.system(size: 46, weight: .light))
                            .foregroundStyle(isSelected ? BSColors.gold : Color.white.opacity(0.88))
                    }
                }
                .padding(24).frame(maxWidth: .infinity).frame(height: 220)
                .background(
                    LinearGradient(
                        colors: isSelected
                            ? [Color(red: 0.16, green: 0.24, blue: 0.28).opacity(0.84), Color(red: 0.08, green: 0.12, blue: 0.15).opacity(0.92)]
                            : [Color.white.opacity(0.10), Color.white.opacity(0.04)],
                        startPoint: .topLeading, endPoint: .bottomTrailing
                    )
                )
                .background(.ultraThinMaterial)
                .cornerRadius(24)
                .overlay(RoundedRectangle(cornerRadius: 24).stroke(isSelected ? BSColors.gold.opacity(0.65) : BSColors.borderGlass, lineWidth: isSelected ? 2 : 1))
                .shadow(color: isSelected ? BSColors.gold.opacity(0.22) : .black.opacity(0.45), radius: isSelected ? 28 : 20, y: 12)
            }
            .scaleEffect(isSelected ? 1.04 : 1.0)
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Top Bar & Left Country Sidebar
struct AppleTVTopBar: View {
    @ObservedObject var vm: AppViewModel

    private var visibleTabs: [AppViewModel.NavTab] {
        var list: [AppViewModel.NavTab] = [.live, .movies, .series]
        if !vm.replayChannels.isEmpty { list.append(.replay) }
        list.append(.favorites)
        return list
    }

    var body: some View {
        let t = vm.l10n
        HStack(spacing: 14) {
            HStack(spacing: 10) {
                Button { vm.selectedTab = .home } label: {
                    Image(systemName: "house.fill").font(.system(size: 14, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                        .frame(width: 34, height: 34).background(BSColors.bgGlassStrong).clipShape(Circle())
                }.buttonStyle(.plain)

                HStack(spacing: 7) {
                    BoxStreamLogoView(size: 26)
                    BoxStreamWordmark(fontSize: 15, betaText: t.betaBadge)
                }.padding(.trailing, 4)

                HStack(spacing: 3) {
                    ForEach(visibleTabs) { tab in
                        let sel = vm.selectedTab == tab
                        Button { vm.selectedTab = tab } label: {
                            Text(tab.label(t))
                                .font(.system(size: 13, weight: sel ? .bold : .medium))
                                .foregroundStyle(sel ? .black : .white.opacity(0.86))
                                .padding(.horizontal, 13).padding(.vertical, 7)
                                .background(sel ? BSColors.gold : Color.clear).clipShape(Capsule())
                        }.buttonStyle(.plain)
                    }
                }
                .padding(4).background(Color.black.opacity(0.35)).clipShape(Capsule())
            }
            .padding(.horizontal, 10).padding(.vertical, 7)
            .background(.ultraThinMaterial).background(Color.white.opacity(0.06)).clipShape(Capsule())
            .overlay(Capsule().stroke(BSColors.borderGlass, lineWidth: 1))

            Spacer()

            if vm.selectedTab == .movies || vm.selectedTab == .series {
                Button { vm.sortByRecent.toggle() } label: {
                    HStack(spacing: 5) {
                        Image(systemName: "sparkles").foregroundStyle(vm.sortByRecent ? .black : BSColors.gold)
                        Text(vm.sortByRecent ? t.recentSort : t.defaultSort)
                            .font(.system(size: 12, weight: .bold))
                            .foregroundStyle(vm.sortByRecent ? .black : .white)
                    }
                    .padding(.horizontal, 12).padding(.vertical, 8)
                    .background(vm.sortByRecent ? BSColors.gold : BSColors.bgGlassStrong)
                    .clipShape(Capsule())
                }
                .buttonStyle(.plain)
            }

            if vm.showSearchBar {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass").foregroundStyle(BSColors.gold)
                    TextField(t.searchPlaceholder, text: $vm.searchQuery)
                        .textFieldStyle(.plain).foregroundStyle(BSColors.textPrimary).frame(width: 230)
                    if !vm.searchQuery.isEmpty {
                        Button { vm.searchQuery = "" } label: {
                            Image(systemName: "xmark.circle.fill").foregroundStyle(BSColors.textSecondary)
                        }.buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 14).padding(.vertical, 9)
                .background(.ultraThinMaterial).clipShape(Capsule())
                .overlay(Capsule().stroke(BSColors.gold.opacity(0.6), lineWidth: 1))
            }

            HStack(spacing: 10) {
                Button {
                    vm.showSearchBar.toggle()
                    if !vm.showSearchBar { vm.searchQuery = "" }
                } label: {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(vm.showSearchBar ? .black : .white)
                        .frame(width: 40, height: 40)
                        .background(vm.showSearchBar ? BSColors.gold : BSColors.bgGlassStrong).clipShape(Circle())
                        .overlay(Circle().stroke(BSColors.borderGlass, lineWidth: 1))
                }.buttonStyle(.plain)

                Button { vm.showSettingsSheet = true } label: {
                    Image(systemName: "gearshape.fill").font(.system(size: 15)).foregroundStyle(BSColors.textPrimary)
                        .frame(width: 40, height: 40).background(BSColors.bgGlassStrong).clipShape(Circle())
                        .overlay(Circle().stroke(BSColors.borderGlass, lineWidth: 1))
                }.buttonStyle(.plain)

                Button { vm.showProfilesSheet = true } label: {
                    Image(systemName: "person.crop.circle.fill").font(.system(size: 17)).foregroundStyle(BSColors.gold)
                        .frame(width: 40, height: 40).background(BSColors.bgGlassStrong).clipShape(Circle())
                        .overlay(Circle().stroke(BSColors.gold.opacity(0.5), lineWidth: 1))
                }.buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 26).padding(.top, 20).padding(.bottom, 10)
    }
}

struct LeftCategorySidebar: View {
    let title: String
    let allLabel: String
    let categories: [XtreamCategory]
    let selectedId: String
    let onSelect: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title.uppercased())
                .font(.system(size: 10.5, weight: .bold)).tracking(1.2).foregroundStyle(BSColors.gold)
                .padding(.horizontal, 14).padding(.top, 12)
            ScrollView {
                LazyVStack(spacing: 4) {
                    categoryRow(id: "ALL", label: "🌍  \(allLabel)")
                    ForEach(categories) { cat in
                        categoryRow(id: cat.categoryId, label: "\(countryFlag(for: cat.categoryName))  \(cat.categoryName)")
                    }
                }
                .padding(.horizontal, 10).padding(.bottom, 20)
            }
        }
        .frame(width: 248)
        .background(.ultraThinMaterial).background(Color.black.opacity(0.42)).cornerRadius(18)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(BSColors.borderGlass, lineWidth: 1))
        .padding(.leading, 24).padding(.bottom, 18)
    }

    private func categoryRow(id: String, label: String) -> some View {
        let isSel = selectedId == id
        return Button { onSelect(id) } label: {
            HStack {
                Text(label).font(.system(size: 12.5, weight: isSel ? .bold : .medium))
                    .foregroundStyle(isSel ? .black : .white.opacity(0.88)).lineLimit(1)
                Spacer()
            }
            .padding(.horizontal, 12).padding(.vertical, 9)
            .background(isSel ? BSColors.gold : Color.clear).cornerRadius(10)
        }
        .buttonStyle(.plain)
    }
}

struct CinemaPosterCard: View {
    let title: String
    let imageURL: String?
    let rating: String?
    let badge: String?
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VStack(alignment: .leading, spacing: 7) {
                ZStack {
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .fill(BSColors.bgCard).aspectRatio(2/3, contentMode: .fit)
                        .overlay {
                            if let str = imageURL, let url = URL(string: str) {
                                GeometryReader { geo in
                                    AsyncImage(url: url) { phase in
                                        switch phase {
                                        case .success(let image):
                                            image.resizable().aspectRatio(contentMode: .fill)
                                                .frame(width: geo.size.width, height: geo.size.height).clipped()
                                        default:
                                            Image(systemName: "film").font(.title).foregroundStyle(BSColors.textSecondary.opacity(0.45))
                                                .frame(width: geo.size.width, height: geo.size.height)
                                        }
                                    }
                                }
                            } else {
                                Image(systemName: "film").font(.title).foregroundStyle(BSColors.textSecondary.opacity(0.45))
                            }
                        }
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(BSColors.borderGlass, lineWidth: 1))

                    VStack {
                        HStack {
                            if let b = badge {
                                Text(b).font(.system(size: 9.5, weight: .bold)).foregroundStyle(.black)
                                    .padding(.horizontal, 7).padding(.vertical, 3).background(BSColors.gold).cornerRadius(5)
                            }
                            Spacer()
                            if let r = rating, !r.isEmpty, r != "0" {
                                Text("★ \(r)").font(.system(size: 9.5, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                    .padding(.horizontal, 6).padding(.vertical, 3).background(Color.black.opacity(0.75)).cornerRadius(5)
                            }
                        }
                        Spacer()
                    }.padding(8)
                }
                Text(title).font(.system(size: 12.5, weight: .semibold)).foregroundStyle(BSColors.textPrimary).lineLimit(1)
            }
        }
        .buttonStyle(.plain)
    }
}

struct LiveGlassCard: View {
    let channel: XtreamLiveStream
    let isFavorite: Bool
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 10, style: .continuous).fill(Color.black.opacity(0.55)).frame(width: 50, height: 50)
                    if let str = channel.streamIcon, let url = URL(string: str) {
                        AsyncImage(url: url) { phase in
                            if case .success(let image) = phase { image.resizable().aspectRatio(contentMode: .fit).padding(4) }
                            else { Image(systemName: "tv").foregroundStyle(BSColors.gold) }
                        }.frame(width: 44, height: 44)
                    } else { Image(systemName: "tv").foregroundStyle(BSColors.gold) }
                }

                VStack(alignment: .leading, spacing: 3) {
                    Text(channel.num > 0 ? "#\(channel.num) \(channel.name)" : channel.name)
                        .font(.system(size: 13.5, weight: .bold)).foregroundStyle(BSColors.textPrimary).lineLimit(2)
                    HStack(spacing: 6) {
                        Circle().fill(BSColors.dangerRed).frame(width: 6, height: 6)
                        Text("DIRECT").font(.system(size: 9.5, weight: .bold)).foregroundStyle(BSColors.textSecondary)
                        if channel.tvArchive == 1 {
                            Text(channel.tvArchiveDuration > 0 ? "REPLAY \(channel.tvArchiveDuration)J" : "REPLAY")
                                .font(.system(size: 9, weight: .bold)).foregroundStyle(BSColors.gold)
                        }
                        if isFavorite { Image(systemName: "heart.fill").font(.system(size: 10)).foregroundStyle(BSColors.gold) }
                    }
                }
                Spacer()
                Image(systemName: "play.circle.fill").font(.system(size: 22)).foregroundStyle(BSColors.gold)
            }
            .padding(12)
            .background(.ultraThinMaterial).background(BSColors.bgGlass).cornerRadius(14)
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(BSColors.borderGlass, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Browse View
struct AppleTVBrowseView: View {
    @ObservedObject var vm: AppViewModel
    private let posterCols = [GridItem(.adaptive(minimum: 148, maximum: 185), spacing: 16)]
    private let liveCols = [GridItem(.adaptive(minimum: 255, maximum: 340), spacing: 12)]

    private var isSearchingGlobally: Bool { !vm.searchQuery.trimmingCharacters(in: .whitespaces).isEmpty }

    private var displayedLive: [XtreamLiveStream] {
        isSearchingGlobally ? vm.searchLiveResults : vm.liveStreams
    }

    private var displayedVod: [XtreamVodStream] {
        if isSearchingGlobally { return vm.searchVodResults }
        return vm.sortByRecent ? vm.vodStreams.sorted { $0.added > $1.added } : vm.vodStreams
    }

    private var displayedSeries: [XtreamSeriesItem] {
        if isSearchingGlobally { return vm.searchSeriesResults }
        return vm.sortByRecent ? vm.seriesItems.sorted { $0.lastModified > $1.lastModified } : vm.seriesItems
    }

    var body: some View {
        let t = vm.l10n
        ZStack {
            HomeBackgroundView(style: vm.settings.backgroundStyle, isLight: vm.settings.themeMode == .light, reduceEffects: vm.reduceBackgroundEffects, fallbackPosterURL: nil)

            VStack(spacing: 0) {
                AppleTVTopBar(vm: vm)

                if isSearchingGlobally {
                    HStack(spacing: 8) {
                        Image(systemName: "globe").foregroundStyle(BSColors.gold)
                        Text("« \(vm.searchQuery) » — \(displayedLive.count) TV · \(displayedVod.count) \(t.moviesLabel) · \(displayedSeries.count) \(t.seriesLabel)")
                            .font(.caption.bold()).foregroundStyle(BSColors.textPrimary)
                        Spacer()
                    }
                    .padding(.horizontal, 28).padding(.vertical, 8).background(BSColors.goldSoft)
                }

                switch vm.selectedTab {
                case .live:
                    HStack(spacing: 18) {
                        LeftCategorySidebar(title: t.countriesLiveTitle, allLabel: t.allCategories, categories: vm.liveCategories, selectedId: vm.selectedLiveCat) { catId in
                            Task { await vm.selectLiveCategory(catId) }
                        }
                        ScrollView {
                            LazyVGrid(columns: liveCols, spacing: 12) {
                                ForEach(displayedLive) { ch in
                                    LiveGlassCard(channel: ch, isFavorite: vm.favorites.contains("live:\(ch.streamId)")) { vm.playLive(ch) }
                                }
                            }.padding(.trailing, 26).padding(.bottom, 24)
                        }
                    }

                case .movies:
                    HStack(spacing: 18) {
                        LeftCategorySidebar(title: t.movieCatsTitle, allLabel: t.allCategories, categories: vm.vodCategories, selectedId: vm.selectedVodCat) { catId in
                            Task { await vm.selectVodCategory(catId) }
                        }
                        ScrollView {
                            LazyVGrid(columns: posterCols, spacing: 18) {
                                ForEach(displayedVod) { m in
                                    CinemaPosterCard(title: m.name, imageURL: m.streamIcon, rating: m.rating, badge: nil) { vm.openVodDetail(m) }
                                }
                            }.padding(.trailing, 26).padding(.bottom, 24)
                        }
                    }

                case .series:
                    HStack(spacing: 18) {
                        LeftCategorySidebar(title: t.seriesCatsTitle, allLabel: t.allCategories, categories: vm.seriesCategories, selectedId: vm.selectedSeriesCat) { catId in
                            Task { await vm.selectSeriesCategory(catId) }
                        }
                        ScrollView {
                            LazyVGrid(columns: posterCols, spacing: 18) {
                                ForEach(displayedSeries) { s in
                                    CinemaPosterCard(title: s.name, imageURL: s.cover, rating: s.rating, badge: t.series) { vm.openSeriesDetail(s) }
                                }
                            }.padding(.trailing, 26).padding(.bottom, 24)
                        }
                    }

                case .replay:
                    // 3-Column Vertical Replay Layout (Exact Android TV v3.2.1: Pays & Catégories -> Chaînes -> Date & Programmes)
                    HStack(spacing: 14) {
                        // Col 1: Pays & Catégories Replay
                        LeftCategorySidebar(
                            title: t.isFrench ? "PAYS & CATÉGORIES" : "COUNTRIES & CATEGORIES",
                            allLabel: "\(t.allCategories) (\(vm.replayChannels.count))",
                            categories: vm.replayCategories,
                            selectedId: vm.selectedReplayCat
                        ) { catId in
                            vm.selectReplayCategory(catId)
                        }

                        // Col 2: Chaînes Replay de la catégorie
                        VStack(alignment: .leading, spacing: 8) {
                            Text("\(t.isFrench ? "CHAÎNES REPLAY" : "REPLAY CHANNELS") (\(vm.filteredReplayChannels.count))")
                                .font(.system(size: 10.5, weight: .bold)).tracking(1.2)
                                .foregroundStyle(BSColors.gold)
                                .padding(.horizontal, 14).padding(.top, 12)
                            ScrollView {
                                LazyVStack(spacing: 5) {
                                    ForEach(vm.filteredReplayChannels) { ch in
                                        let sel = vm.selectedReplayChannel?.streamId == ch.streamId
                                        Button { Task { await vm.loadReplaySchedule(for: ch) } } label: {
                                            HStack(spacing: 8) {
                                                Text(ch.name)
                                                    .font(.system(size: 12.5, weight: sel ? .bold : .medium))
                                                    .foregroundStyle(sel ? .black : BSColors.textPrimary)
                                                    .lineLimit(1)
                                                Spacer()
                                            }
                                            .padding(.horizontal, 12).padding(.vertical, 9)
                                            .background(sel ? BSColors.gold : Color.clear)
                                            .cornerRadius(10)
                                        }.buttonStyle(.plain)
                                    }
                                }.padding(.horizontal, 8).padding(.bottom, 12)
                            }
                        }
                        .frame(width: 240)
                        .background(.ultraThinMaterial)
                        .background(BSColors.bgGlass)
                        .cornerRadius(18)
                        .overlay(RoundedRectangle(cornerRadius: 18).stroke(BSColors.borderGlass, lineWidth: 1))
                        .padding(.bottom, 18)

                        // Col 3: Date selector + Programmes Replay
                        VStack(alignment: .leading, spacing: 12) {
                            if let ch = vm.selectedReplayChannel {
                                HStack(spacing: 12) {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(ch.name).font(.title3.bold()).foregroundStyle(BSColors.textPrimary)
                                        Text(t.isFrench ? "Choisissez une date puis un programme à revoir" : "Pick a date and a program to replay")
                                            .font(.caption).foregroundStyle(BSColors.textSecondary)
                                    }
                                    Spacer()
                                }

                                if !vm.replayDays.isEmpty {
                                    ScrollView(.horizontal, showsIndicators: false) {
                                        HStack(spacing: 8) {
                                            ForEach(vm.replayDays, id: \.self) { day in
                                                let active = vm.selectedReplayDay == day
                                                Button { vm.selectedReplayDay = day } label: {
                                                    Text("📅 \(vm.formatReplayDayLabel(day))")
                                                        .font(.system(size: 12, weight: .bold))
                                                        .foregroundStyle(active ? .black : BSColors.textPrimary)
                                                        .padding(.horizontal, 12).padding(.vertical, 7)
                                                        .background(active ? BSColors.gold : BSColors.bgGlass)
                                                        .clipShape(Capsule())
                                                        .overlay(Capsule().stroke(active ? BSColors.gold : BSColors.borderGlass, lineWidth: 1))
                                                }.buttonStyle(.plain)
                                            }
                                        }
                                    }
                                }

                                if vm.loadingReplayPrograms {
                                    Spacer()
                                    HStack { Spacer(); ProgressView().tint(BSColors.gold); Spacer() }
                                    Spacer()
                                } else {
                                    ScrollView {
                                        LazyVGrid(columns: liveCols, spacing: 12) {
                                            ForEach(vm.replayProgramsForSelectedDay) { prog in
                                                Button { vm.playReplayProgram(prog, channel: ch) } label: {
                                                    HStack(spacing: 12) {
                                                        Image(systemName: "clock.arrow.circlepath")
                                                            .font(.title3).foregroundStyle(BSColors.gold)
                                                        VStack(alignment: .leading, spacing: 4) {
                                                            Text(prog.title)
                                                                .font(.system(size: 13, weight: .bold))
                                                                .foregroundStyle(BSColors.textPrimary)
                                                                .lineLimit(2)
                                                            Text("\(prog.start.suffix(8).prefix(5)) → \(prog.end.suffix(8).prefix(5))")
                                                                .font(.caption2.bold()).foregroundStyle(BSColors.gold)
                                                        }
                                                        Spacer()
                                                        Image(systemName: "play.circle.fill").font(.title3).foregroundStyle(BSColors.gold)
                                                    }
                                                    .padding(14)
                                                    .background(BSColors.bgGlass)
                                                    .cornerRadius(14)
                                                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(BSColors.borderGlass, lineWidth: 1))
                                                }.buttonStyle(.plain)
                                            }
                                        }.padding(.bottom, 24)
                                    }
                                }
                            } else {
                                Text(t.isFrench ? "Sélectionnez une chaîne Replay." : "Select a Replay channel.")
                                    .foregroundStyle(BSColors.textSecondary)
                                Spacer()
                            }
                        }
                        .padding(.trailing, 24)
                    }

                case .favorites:
                    let livePool = vm.allLiveStreams.isEmpty ? vm.liveStreams : vm.allLiveStreams
                    let vodPool = vm.allVodStreams.isEmpty ? vm.vodStreams : vm.allVodStreams
                    let serPool = vm.allSeriesItems.isEmpty ? vm.seriesItems : vm.allSeriesItems
                    let favLive = livePool.filter { vm.favorites.contains("live:\($0.streamId)") }
                    let favVod = vodPool.filter { vm.favorites.contains("vod:\($0.streamId)") }
                    let favSer = serPool.filter { vm.favorites.contains("series:\($0.seriesId)") }

                    ScrollView {
                        VStack(alignment: .leading, spacing: 24) {
                            if !favLive.isEmpty {
                                Text(t.liveTV).font(.title3.bold()).foregroundStyle(BSColors.textPrimary).padding(.horizontal, 28)
                                LazyVGrid(columns: liveCols, spacing: 12) {
                                    ForEach(favLive) { ch in LiveGlassCard(channel: ch, isFavorite: true) { vm.playLive(ch) } }
                                }.padding(.horizontal, 28)
                            }
                            if !favVod.isEmpty {
                                Text(t.movies).font(.title3.bold()).foregroundStyle(BSColors.textPrimary).padding(.horizontal, 28)
                                LazyVGrid(columns: posterCols, spacing: 18) {
                                    ForEach(favVod) { m in CinemaPosterCard(title: m.name, imageURL: m.streamIcon, rating: m.rating, badge: nil) { vm.openVodDetail(m) } }
                                }.padding(.horizontal, 28)
                            }
                            if !favSer.isEmpty {
                                Text(t.series).font(.title3.bold()).foregroundStyle(BSColors.textPrimary).padding(.horizontal, 28)
                                LazyVGrid(columns: posterCols, spacing: 18) {
                                    ForEach(favSer) { s in CinemaPosterCard(title: s.name, imageURL: s.cover, rating: s.rating, badge: t.series) { vm.openSeriesDetail(s) } }
                                }.padding(.horizontal, 28)
                            }
                        }.padding(.bottom, 32)
                    }

                case .home: EmptyView()
                }
            }
        }
    }
}

// MARK: - Fullscreen LibVLC Player with PiP + Live EPG + Audio/Subtitles
struct VLCFullscreenPlayerOverlay: View {
    @ObservedObject var vm: AppViewModel
    @ObservedObject var vlc: VLCPlayerController

    var body: some View {
        let t = vm.l10n
        ZStack {
            Color.black.ignoresSafeArea()
            VLCVideoRepresentable(videoView: vlc.videoView).ignoresSafeArea()

            if vlc.isBuffering {
                VStack(spacing: 12) {
                    ProgressView().scaleEffect(1.3).tint(BSColors.gold)
                    if !vlc.statusMessage.isEmpty {
                        Text(vlc.statusMessage).font(.subheadline.bold()).foregroundStyle(BSColors.textPrimary)
                            .padding(.horizontal, 16).padding(.vertical, 8).background(Color.black.opacity(0.75)).clipShape(Capsule())
                    }
                }
            }

            if !vlc.osdToast.isEmpty {
                VStack {
                    Spacer().frame(height: 82)
                    Text(vlc.osdToast)
                        .font(.system(size: 13.5, weight: .bold))
                        .foregroundStyle(.black)
                        .padding(.horizontal, 16).padding(.vertical, 8)
                        .background(BSColors.gold)
                        .clipShape(Capsule())
                        .shadow(color: .black.opacity(0.45), radius: 12)
                    Spacer()
                }
                .allowsHitTesting(false)
            }

            if vlc.isPiPMode {
                VStack {
                    HStack {
                        Text(vm.activeTitle).font(.caption.bold()).foregroundStyle(BSColors.textPrimary).lineLimit(1)
                        Spacer()
                        Button { vlc.togglePlayPause() } label: {
                            Image(systemName: vlc.isPlaying ? "pause.fill" : "play.fill").font(.caption.bold()).foregroundStyle(.black)
                                .padding(6).background(BSColors.gold).clipShape(Circle())
                        }.buttonStyle(.plain)
                        Button { vlc.togglePiP() } label: {
                            Image(systemName: "pip.exit").font(.caption.bold()).foregroundStyle(BSColors.textPrimary)
                                .padding(6).background(Color.black.opacity(0.65)).clipShape(Circle())
                        }.buttonStyle(.plain)
                        Button { vm.stopPlayback() } label: {
                            Image(systemName: "xmark").font(.caption.bold()).foregroundStyle(BSColors.textPrimary)
                                .padding(6).background(BSColors.dangerRed.opacity(0.85)).clipShape(Circle())
                        }.buttonStyle(.plain)
                    }
                    .padding(10)
                    .background(LinearGradient(colors: [Color.black.opacity(0.8), Color.clear], startPoint: .top, endPoint: .bottom))
                    Spacer()
                }
            } else {
                VStack {
                    HStack(spacing: 10) {
                        Button { vm.stopPlayback() } label: {
                            HStack(spacing: 6) { Image(systemName: "chevron.left"); Text(t.back) }
                                .font(.system(size: 13, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                .padding(.horizontal, 14).padding(.vertical, 8).background(.ultraThinMaterial).clipShape(Capsule())
                        }.buttonStyle(.plain)

                        VStack(alignment: .leading, spacing: 2) {
                            Text(vm.activeTitle).font(.headline).foregroundStyle(BSColors.textPrimary).lineLimit(1)
                            Text(vm.activeEpgLine.isEmpty ? vm.activeSubtitle : vm.activeEpgLine)
                                .font(.caption).foregroundStyle(BSColors.gold).lineLimit(1)
                        }

                        Spacer()

                        if !vlc.videoResolution.isEmpty {
                            Text(vlc.videoResolution).font(.system(size: 11, weight: .black)).foregroundStyle(.black)
                                .padding(.horizontal, 9).padding(.vertical, 4).background(BSColors.gold).cornerRadius(6)
                        }

                        if vm.activeIsLive {
                            Button { vm.toggleLiveFormat() } label: {
                                Text(vm.liveFormatExt == "ts" ? "TS → HLS" : "HLS → TS")
                                    .font(.system(size: 12, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                    .padding(.horizontal, 11).padding(.vertical, 7).background(.ultraThinMaterial).clipShape(Capsule())
                            }.buttonStyle(.plain)
                        }

                        Menu {
                            if vlc.audioTracks.isEmpty { Text("Default Audio") }
                            else {
                                ForEach(vlc.audioTracks) { track in
                                    Button { vlc.selectAudio(index: track.id) } label: {
                                        Text(track.id == vlc.currentAudioIndex ? "✓ \(track.name)" : track.name)
                                    }
                                }
                            }
                        } label: {
                            HStack(spacing: 5) { Image(systemName: "speaker.wave.2.fill").foregroundStyle(BSColors.gold); Text(t.audioTrack) }
                                .font(.system(size: 12, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                .padding(.horizontal, 11).padding(.vertical, 7).background(.ultraThinMaterial).clipShape(Capsule())
                        }.menuStyle(.borderlessButton).fixedSize()

                        Menu {
                            Button { vlc.selectSubtitle(index: -1) } label: { Text(vlc.currentSubIndex == -1 ? "✓ \(t.disabled)" : t.disabled) }
                            if !vlc.subtitleTracks.isEmpty {
                                Divider()
                                ForEach(vlc.subtitleTracks) { track in
                                    Button { vlc.selectSubtitle(index: track.id) } label: {
                                        Text(track.id == vlc.currentSubIndex ? "✓ \(track.name)" : track.name)
                                    }
                                }
                            }
                            Divider()
                            Button(t.loadSrt) { vlc.loadExternalSubtitleFile() }
                        } label: {
                            HStack(spacing: 5) { Image(systemName: "captions.bubble.fill").foregroundStyle(BSColors.gold); Text(t.subtitles) }
                                .font(.system(size: 12, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                .padding(.horizontal, 11).padding(.vertical, 7).background(.ultraThinMaterial).clipShape(Capsule())
                        }.menuStyle(.borderlessButton).fixedSize()

                        Button { vlc.cycleAspectRatio() } label: {
                            Text(vlc.aspectMode).font(.system(size: 11.5, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                .padding(.horizontal, 10).padding(.vertical, 7).background(.ultraThinMaterial).clipShape(Capsule())
                        }.buttonStyle(.plain)

                        Button { vlc.togglePiP() } label: {
                            HStack(spacing: 5) { Image(systemName: "pip.enter").foregroundStyle(BSColors.gold); Text("PiP") }
                                .font(.system(size: 12, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                .padding(.horizontal, 11).padding(.vertical, 7).background(.ultraThinMaterial).clipShape(Capsule())
                        }.buttonStyle(.plain)

                        if vm.activeIsLive {
                            Button {
                                let pool = vm.allLiveStreams.isEmpty ? vm.liveStreams : vm.allLiveStreams
                                let ch = pool.first(where: { $0.streamId == vm.activeLiveStreamId })
                                vm.openMultiView(initialChannel: ch)
                            } label: {
                                HStack(spacing: 5) { Image(systemName: "rectangle.split.2x2.fill").foregroundStyle(BSColors.gold); Text("2×2") }
                                    .font(.system(size: 12, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                    .padding(.horizontal, 11).padding(.vertical, 7).background(.ultraThinMaterial).clipShape(Capsule())
                            }.buttonStyle(.plain)
                        }

                        if let favKey = vm.activeFavoriteKey {
                            let isFav = vm.favorites.contains(favKey)
                            Button { vm.toggleFavorite(favKey) } label: {
                                Image(systemName: isFav ? "heart.fill" : "heart").font(.system(size: 15, weight: .bold))
                                    .foregroundStyle(isFav ? BSColors.gold : .white)
                                    .frame(width: 36, height: 36).background(.ultraThinMaterial).clipShape(Circle())
                            }.buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 22).padding(.vertical, 14)
                    .background(LinearGradient(colors: [Color.black.opacity(0.85), Color.clear], startPoint: .top, endPoint: .bottom))

                    Spacer()

                    VStack(spacing: 10) {
                        if !vm.activeIsLive && vlc.durationMs > 0 {
                            HStack(spacing: 12) {
                                Text(formatMs(vlc.currentTimeMs)).font(.caption.monospacedDigit()).foregroundStyle(BSColors.textPrimary)
                                Slider(value: Binding(get: { vlc.position }, set: { vlc.seek(fraction: $0) }), in: 0...1).tint(BSColors.gold)
                                Text(formatMs(vlc.durationMs)).font(.caption.monospacedDigit()).foregroundStyle(BSColors.textSecondary)
                            }
                        }

                        HStack(spacing: 16) {
                            if !vm.activeIsLive {
                                Button { vlc.seekDelta(seconds: -15) } label: { Image(systemName: "gobackward.15").font(.title3).foregroundStyle(BSColors.textPrimary) }.buttonStyle(.plain)
                            }
                            Button { vlc.togglePlayPause() } label: {
                                Image(systemName: vlc.isPlaying ? "pause.fill" : "play.fill").font(.system(size: 20, weight: .black))
                                    .foregroundStyle(.black).frame(width: 48, height: 48).background(BSColors.gold).clipShape(Circle())
                            }.buttonStyle(.plain)
                            if !vm.activeIsLive {
                                Button { vlc.seekDelta(seconds: 15) } label: { Image(systemName: "goforward.15").font(.title3).foregroundStyle(BSColors.textPrimary) }.buttonStyle(.plain)
                            }
                            if vm.activeIsLive {
                                HStack(spacing: 6) {
                                    Circle().fill(BSColors.dangerRed).frame(width: 8, height: 8)
                                    Text("LIVE · LibVLC 4K").font(.caption.bold()).foregroundStyle(BSColors.textPrimary)
                                }.padding(.horizontal, 12).padding(.vertical, 6).background(Color.white.opacity(0.10)).clipShape(Capsule())
                            }
                            Spacer()
                            HStack(spacing: 8) {
                                Image(systemName: "speaker.wave.2.fill").foregroundStyle(BSColors.gold)
                                Slider(value: Binding(get: { vlc.volume }, set: { vlc.setVolume($0) }), in: 0...200).tint(BSColors.gold).frame(width: 120)
                                Text("\(Int(vlc.volume))%").font(.caption2.monospacedDigit()).foregroundStyle(BSColors.textPrimary)
                            }
                        }
                    }
                    .padding(.horizontal, 28).padding(.vertical, 16)
                    .background(LinearGradient(colors: [Color.clear, Color.black.opacity(0.90)], startPoint: .top, endPoint: .bottom))
                }
            }
        }
    }
}

// MARK: - Main Shell & Entrypoint
struct MainShellView: View {
    @ObservedObject var vm: AppViewModel

    var body: some View {
        ZStack {
            if vm.selectedTab == .home { AppleTVHomeHubView(vm: vm) }
            else { AppleTVBrowseView(vm: vm) }

            if vm.showingDetail { MediaDetailOverlayView(vm: vm).transition(.opacity) }
            if vm.showProfilesSheet { ProfileBubblesModal(vm: vm).transition(.opacity) }
            if vm.showSettingsSheet { SettingsModalView(vm: vm).transition(.opacity) }
            if vm.showPinPrompt {
                ZStack {
                    Color.black.opacity(0.82).ignoresSafeArea().onTapGesture { vm.showPinPrompt = false }
                    VStack(spacing: 16) {
                        Image(systemName: "lock.shield.fill").font(.system(size: 36)).foregroundStyle(BSColors.gold)
                        Text(vm.l10n.enterPinTitle).font(.headline).foregroundStyle(BSColors.textPrimary)
                        SecureField("PIN", text: $vm.pinPromptInput)
                            .textFieldStyle(.roundedBorder)
                            .frame(width: 220)
                            .onSubmit { vm.submitParentalPin() }
                        if !vm.pinPromptError.isEmpty {
                            Text(vm.pinPromptError).font(.caption).foregroundStyle(BSColors.dangerRed)
                        }
                        HStack(spacing: 12) {
                            Button(vm.l10n.close) { vm.showPinPrompt = false }.buttonStyle(.bordered)
                            Button(vm.l10n.unlock) { vm.submitParentalPin() }.buttonStyle(.borderedProminent).tint(BSColors.gold)
                        }
                    }
                    .padding(28)
                    .background(.ultraThinMaterial).background(BSColors.bgSurface.opacity(0.95))
                    .cornerRadius(22).overlay(RoundedRectangle(cornerRadius: 22).stroke(BSColors.gold.opacity(0.5), lineWidth: 1))
                }
                .transition(.opacity)
            }
            if vm.multiView.isActive { MultiViewOverlay(vm: vm, mv: vm.multiView).transition(.opacity) }
            if vm.showingPlayer { VLCFullscreenPlayerOverlay(vm: vm, vlc: vm.vlc).transition(.opacity) }
        }
        .frame(minWidth: vm.vlc.isPiPMode ? 320 : 1140, minHeight: vm.vlc.isPiPMode ? 180 : 720)
    }
}

final class SplashAnimState: ObservableObject {
    @Published var logoScale: CGFloat = 0.80
    @Published var logoOpacity: Double = 0.0
    @Published var glowOpacity: Double = 0.0
    @Published var wordmarkOpacity: Double = 0.0
    @Published var screenOpacity: Double = 1.0
    @Published var visible: Bool = true
}

struct BootSplashMacView: View {
    @ObservedObject var anim: SplashAnimState
    let onFinish: () -> Void

    var body: some View {
        ZStack {
            Color(red: 0.024, green: 0.027, blue: 0.039).ignoresSafeArea()
            RadialGradient(
                colors: [BSColors.gold.opacity(0.28 * anim.glowOpacity), Color.clear],
                center: .center, startRadius: 10, endRadius: 260
            )
            .ignoresSafeArea()

            VStack(spacing: 18) {
                BoxStreamLogoView(size: 132)
                    .scaleEffect(anim.logoScale)
                    .opacity(anim.logoOpacity)
                HStack(spacing: 0) {
                    Text("BOX").font(.system(size: 32, weight: .black, design: .rounded)).foregroundStyle(.white)
                    Text("STREAM").font(.system(size: 32, weight: .black, design: .rounded)).foregroundStyle(BSColors.gold)
                }
                .tracking(1)
                .opacity(anim.wordmarkOpacity)
            }
        }
        .opacity(anim.screenOpacity)
        .onTapGesture { onFinish() }
        .onAppear {
            withAnimation(.spring(response: 0.58, dampingFraction: 0.72)) {
                anim.logoScale = 1.0
                anim.logoOpacity = 1.0
            }
            withAnimation(.easeOut(duration: 0.65).delay(0.35)) {
                anim.glowOpacity = 1.0
            }
            withAnimation(.easeOut(duration: 0.45).delay(0.65)) {
                anim.wordmarkOpacity = 1.0
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.85) {
                withAnimation(.easeOut(duration: 0.30)) { anim.screenOpacity = 0.0 }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.32) { onFinish() }
            }
        }
    }
}

struct RootView: View {
    @StateObject private var vm = AppViewModel()
    @StateObject private var splash = SplashAnimState()
    var body: some View {
        ZStack {
            Group {
                if vm.isAuthenticated { MainShellView(vm: vm) }
                else { LoginView(vm: vm) }
            }
            if splash.visible {
                BootSplashMacView(anim: splash) { splash.visible = false }
                    .transition(.opacity)
            }
        }
        .preferredColorScheme(vm.preferredColorScheme)
    }
}

@main
struct BoxStreamMacMain {
    static func main() {
        if CommandLine.arguments.contains("--e2e-test") {
            Task.detached {
                let exitCode = await runHeadlessE2E()
                fflush(stdout)
                exit(exitCode)
            }
            dispatchMain()
        } else {
            BoxStreamMacApp.main()
        }
    }

    static func runHeadlessE2E() async -> Int32 {
        setbuf(stdout, nil)
        let profile = MacCodecProfile.detect()
        print("[E2E macOS v\(CURRENT_MAC_VERSION) BETA] Engine: \(profile.arch) | \(profile.badgeText)")
        let env = ProcessInfo.processInfo.environment
        guard let url = env["BS_TEST_URL"], let user = env["BS_TEST_USER"], let pass = env["BS_TEST_PASS"] else { return 2 }
        let client = XtreamClient(serverURL: url, username: user, password: pass)
        do {
            let auth = try await client.authenticate()
            print("[E2E macOS] 1/6 OK Auth: status=\(auth.userInfo?.status ?? "?") exp=\(auth.userInfo?.expDate ?? "?") cons=\(auth.userInfo?.activeCons ?? "0")/\(auth.userInfo?.maxConnections ?? "1")")
            let liveCats = try await client.fetchLiveCategories()
            let liveStreams = try await client.fetchLiveStreams(categoryId: liveCats.first?.categoryId)
            print("[E2E macOS] 2/6 OK Live: \(liveCats.count) cats, \(liveStreams.count) channels")
            guard !liveStreams.isEmpty else { return 3 }

            let vodCats = try await client.fetchVodCategories()
            let vodStreams = try await client.fetchVodStreams(categoryId: vodCats.first?.categoryId)
            print("[E2E macOS] 3/6 OK VOD: \(vodCats.count) cats, \(vodStreams.count) movies")

            let seriesCats = try await client.fetchSeriesCategories()
            let seriesItems = try await client.fetchSeries(categoryId: seriesCats.first?.categoryId)
            print("[E2E macOS] 4/6 OK Series: \(seriesCats.count) cats, \(seriesItems.count) series")

            if let firstLive = liveStreams.first, let liveUrl = client.liveStreamURL(streamId: firstLive.streamId, ext: "ts") {
                let probe = await client.probeStreamReachable(url: liveUrl)
                print("[E2E macOS] 5/6 Live TS probe: ok=\(probe.ok) http=\(probe.status) ct=\(probe.contentType)")
                guard probe.ok else { return 4 }
            }

            if let firstVod = vodStreams.first(where: { ($0.containerExtension ?? "").lowercased() == "mp4" }) ?? vodStreams.first,
               let vodUrl = client.vodStreamURL(streamId: firstVod.streamId, ext: firstVod.containerExtension) {
                let probe = await client.probeStreamReachable(url: vodUrl)
                print("[E2E macOS] 6/6 VOD probe: ok=\(probe.ok) http=\(probe.status) ct=\(probe.contentType)")
                guard probe.ok else { return 5 }
            }

            print("[E2E macOS v\(CURRENT_MAC_VERSION) BETA] ALL 6/6 CHECKS PASSED!")
            return 0
        } catch {
            print("[E2E macOS] FAILED: \(error.localizedDescription)")
            return 1
        }
    }
}

struct BoxStreamMacApp: App {
    var body: some Scene {
        WindowGroup("BoxStream Player BÊTA") {
            RootView()
        }
        .windowStyle(.hiddenTitleBar)
    }
}
