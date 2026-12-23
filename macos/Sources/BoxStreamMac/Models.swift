import Foundation

// MARK: - Multi-Account Profile (Xtream Codes or M3U)
enum AccountKind: String, Codable, Hashable {
    case xtream
    case m3u
}

struct AccountProfile: Codable, Identifiable, Hashable {
    var id: String = UUID().uuidString
    var name: String
    var kind: AccountKind
    var serverURL: String
    var username: String
    var password: String
    var m3uURL: String
    var avatarColorHex: String = "#FFC107"
    var parentalPin: String = ""

    init(
        id: String = UUID().uuidString,
        name: String,
        kind: AccountKind,
        serverURL: String,
        username: String,
        password: String,
        m3uURL: String,
        avatarColorHex: String = "#FFC107",
        parentalPin: String = ""
    ) {
        self.id = id
        self.name = name
        self.kind = kind
        self.serverURL = serverURL
        self.username = username
        self.password = password
        self.m3uURL = m3uURL
        self.avatarColorHex = avatarColorHex
        self.parentalPin = parentalPin
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? UUID().uuidString
        name = (try? c.decode(String.self, forKey: .name)) ?? "Profil"
        kind = (try? c.decode(AccountKind.self, forKey: .kind)) ?? .xtream
        serverURL = (try? c.decode(String.self, forKey: .serverURL)) ?? ""
        username = (try? c.decode(String.self, forKey: .username)) ?? ""
        password = (try? c.decode(String.self, forKey: .password)) ?? ""
        m3uURL = (try? c.decode(String.self, forKey: .m3uURL)) ?? ""
        avatarColorHex = (try? c.decode(String.self, forKey: .avatarColorHex)) ?? "#FFC107"
        parentalPin = (try? c.decode(String.self, forKey: .parentalPin)) ?? ""
    }
}

// MARK: - Watch Progress / Continue Watching (VOD & Episodes)
struct WatchProgressItem: Codable, Identifiable, Hashable {
    let id: String              // "vod:<streamId>" or "ep:<episodeId>"
    let title: String
    let subtitle: String
    let posterURL: String?
    let streamURL: String
    let positionMs: Int64
    let durationMs: Int64
    let updatedAt: Double

    var fraction: Double {
        guard durationMs > 0 else { return 0 }
        return max(0, min(1, Double(positionMs) / Double(durationMs)))
    }
}

// MARK: - App Preferences (Personalization, Theme, Backgrounds, Language, Sync, OTA, Player)
struct AppSettings: Codable {
    var defaultLiveFormat: String = "ts"          // "ts" or "m3u8"
    var networkCachingMs: Int = 1500              // 800, 1500, 3000
    var hardwareDecoding: Bool = true
    var defaultAspectRatio: String = "FIT"        // FIT, 16:9, FILL
    var subtitleFontScale: Int = 100
    var parentalPin: String = ""
    var hideAdultCategories: Bool = true

    // v2.7.0 Personalization & System
    var themeMode: AppThemeMode = .system
    var backgroundStyle: HomeBackgroundStyle = .boxstreamGold
    var appLanguage: AppLanguageMode = .system
    var syncIntervalDays: Int = 3                 // 1..5 days (default 3)
    var lastSyncTimestamp: Double = 0
    var autoCheckOTA: Bool = true
    var powerSaveOnBattery: Bool = true           // Cuts blur/glow effects on MacBook battery
    var ultimatePerfMode: Bool = false            // Auto-enabled for huge multi-country catalogs (>15k items)
    var universalSyncCode: String = ""            // Optional server-agnostic sync code for multi-server Ultimate accounts

    init() {}

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        defaultLiveFormat = (try? c.decode(String.self, forKey: .defaultLiveFormat)) ?? "ts"
        networkCachingMs = (try? c.decode(Int.self, forKey: .networkCachingMs)) ?? 1500
        hardwareDecoding = (try? c.decode(Bool.self, forKey: .hardwareDecoding)) ?? true
        defaultAspectRatio = (try? c.decode(String.self, forKey: .defaultAspectRatio)) ?? "FIT"
        subtitleFontScale = (try? c.decode(Int.self, forKey: .subtitleFontScale)) ?? 100
        parentalPin = (try? c.decode(String.self, forKey: .parentalPin)) ?? ""
        hideAdultCategories = (try? c.decode(Bool.self, forKey: .hideAdultCategories)) ?? true
        themeMode = (try? c.decode(AppThemeMode.self, forKey: .themeMode)) ?? .system
        backgroundStyle = (try? c.decode(HomeBackgroundStyle.self, forKey: .backgroundStyle)) ?? .boxstreamGold
        appLanguage = (try? c.decode(AppLanguageMode.self, forKey: .appLanguage)) ?? .system
        syncIntervalDays = (try? c.decode(Int.self, forKey: .syncIntervalDays)) ?? 3
        lastSyncTimestamp = (try? c.decode(Double.self, forKey: .lastSyncTimestamp)) ?? 0
        autoCheckOTA = (try? c.decode(Bool.self, forKey: .autoCheckOTA)) ?? true
        powerSaveOnBattery = (try? c.decode(Bool.self, forKey: .powerSaveOnBattery)) ?? true
        ultimatePerfMode = (try? c.decode(Bool.self, forKey: .ultimatePerfMode)) ?? false
        universalSyncCode = (try? c.decode(String.self, forKey: .universalSyncCode)) ?? ""
    }
}

// MARK: - macOS OTA Update Manifest
struct MacOtaManifest: Decodable {
    let version: String
    let build: Int
    let channel: String?
    let releaseDate: String?
    let downloadUrl: String
    let notes: String?
}

// MARK: - Xtream Auth & Server Info (All Fields Activated)
struct XtreamAuthResponse: Decodable {
    let userInfo: XtreamUserInfo?
    let serverInfo: XtreamServerInfo?

    enum CodingKeys: String, CodingKey {
        case userInfo = "user_info"
        case serverInfo = "server_info"
    }
}

struct XtreamUserInfo: Decodable {
    let username: String?
    let message: String?
    let status: String?
    let auth: Int?
    let expDate: String?
    let createdAt: String?
    let isTrial: String?
    let activeCons: String?
    let maxConnections: String?
    let allowedOutputFormats: [String]?

    enum CodingKeys: String, CodingKey {
        case username, message, status, auth
        case expDate = "exp_date"
        case createdAt = "created_at"
        case isTrial = "is_trial"
        case activeCons = "active_cons"
        case maxConnections = "max_connections"
        case allowedOutputFormats = "allowed_output_formats"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        username = try? c.decode(String.self, forKey: .username)
        message = try? c.decode(String.self, forKey: .message)
        status = try? c.decode(String.self, forKey: .status)
        if let i = try? c.decode(Int.self, forKey: .auth) { auth = i }
        else if let s = try? c.decode(String.self, forKey: .auth) { auth = Int(s) }
        else { auth = nil }

        func strOrInt(_ key: CodingKeys) -> String? {
            if let s = try? c.decode(String.self, forKey: key) { return s }
            if let i = try? c.decode(Int.self, forKey: key) { return String(i) }
            return nil
        }
        expDate = strOrInt(.expDate)
        createdAt = strOrInt(.createdAt)
        isTrial = strOrInt(.isTrial)
        activeCons = strOrInt(.activeCons)
        maxConnections = strOrInt(.maxConnections)
        allowedOutputFormats = try? c.decode([String].self, forKey: .allowedOutputFormats)
    }
}

struct XtreamServerInfo: Decodable {
    let url: String?
    let port: String?
    let httpsPort: String?
    let serverProtocol: String?
    let timezone: String?
    let timeNow: String?

    enum CodingKeys: String, CodingKey {
        case url, port, timezone
        case httpsPort = "https_port"
        case serverProtocol = "server_protocol"
        case timeNow = "time_now"
    }
}

// MARK: - Categories & Live TV
struct XtreamCategory: Decodable, Identifiable, Hashable {
    let categoryId: String
    let categoryName: String
    var id: String { categoryId }

    enum CodingKeys: String, CodingKey {
        case categoryId = "category_id"
        case categoryName = "category_name"
    }
}

struct XtreamLiveStream: Decodable, Identifiable, Hashable {
    let num: Int
    let streamId: Int
    let name: String
    let streamIcon: String?
    let epgChannelId: String?
    let added: Int64
    let categoryId: String?
    let tvArchive: Int
    let tvArchiveDuration: Int
    let directURL: String?
    var id: Int { streamId }

    enum CodingKeys: String, CodingKey {
        case num, name, added
        case streamId = "stream_id"
        case streamIcon = "stream_icon"
        case epgChannelId = "epg_channel_id"
        case categoryId = "category_id"
        case tvArchive = "tv_archive"
        case tvArchiveDuration = "tv_archive_duration"
    }

    init(streamId: Int, name: String, streamIcon: String?, categoryId: String?, tvArchive: Int = 0, tvArchiveDuration: Int = 0, directURL: String? = nil) {
        self.num = streamId
        self.streamId = streamId
        self.name = name
        self.streamIcon = streamIcon
        self.epgChannelId = nil
        self.added = 0
        self.categoryId = categoryId
        self.tvArchive = tvArchive
        self.tvArchiveDuration = tvArchiveDuration
        self.directURL = directURL
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        num = (try? c.decode(Int.self, forKey: .num)) ?? Int((try? c.decode(String.self, forKey: .num)) ?? "0") ?? 0
        streamId = (try? c.decode(Int.self, forKey: .streamId)) ?? Int((try? c.decode(String.self, forKey: .streamId)) ?? "0") ?? 0
        name = (try? c.decode(String.self, forKey: .name)) ?? "Chaîne"
        streamIcon = try? c.decode(String.self, forKey: .streamIcon)
        epgChannelId = try? c.decode(String.self, forKey: .epgChannelId)
        added = Int64((try? c.decode(String.self, forKey: .added)) ?? "") ?? (try? c.decode(Int64.self, forKey: .added)) ?? 0
        categoryId = try? c.decode(String.self, forKey: .categoryId)
        tvArchive = (try? c.decode(Int.self, forKey: .tvArchive)) ?? Int((try? c.decode(String.self, forKey: .tvArchive)) ?? "0") ?? 0
        tvArchiveDuration = (try? c.decode(Int.self, forKey: .tvArchiveDuration)) ?? Int((try? c.decode(String.self, forKey: .tvArchiveDuration)) ?? "0") ?? 0
        directURL = nil
    }
}

// MARK: - VOD Movies & Extended Info
struct XtreamVodStream: Decodable, Identifiable, Hashable {
    let streamId: Int
    let name: String
    let streamIcon: String?
    let categoryId: String?
    let containerExtension: String?
    let rating: String?
    let added: Int64
    var id: Int { streamId }

    enum CodingKeys: String, CodingKey {
        case streamId = "stream_id"
        case name, rating, added
        case streamIcon = "stream_icon"
        case categoryId = "category_id"
        case containerExtension = "container_extension"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        streamId = (try? c.decode(Int.self, forKey: .streamId)) ?? Int((try? c.decode(String.self, forKey: .streamId)) ?? "0") ?? 0
        name = (try? c.decode(String.self, forKey: .name)) ?? "Sans titre"
        streamIcon = try? c.decode(String.self, forKey: .streamIcon)
        categoryId = try? c.decode(String.self, forKey: .categoryId)
        containerExtension = try? c.decode(String.self, forKey: .containerExtension)
        added = Int64((try? c.decode(String.self, forKey: .added)) ?? "") ?? (try? c.decode(Int64.self, forKey: .added)) ?? 0
        if let r = try? c.decode(String.self, forKey: .rating) { rating = r }
        else if let d = try? c.decode(Double.self, forKey: .rating) { rating = String(format: "%.1f", d) }
        else { rating = nil }
    }
}

struct XtreamMediaCodecInfo: Decodable {
    let codecName: String?
    let width: Int?
    let height: Int?
    let channels: Int?
    enum CodingKeys: String, CodingKey {
        case codecName = "codec_name"
        case width, height, channels
    }
}

struct XtreamVodInfoResponse: Decodable {
    let info: XtreamVodDetailInfo?
}

struct XtreamVodDetailInfo: Decodable {
    let movieImage: String?
    let coverBig: String?
    let backdropPath: [String]?
    let oName: String?
    let tmdbId: String?
    let plot: String?
    let cast: String?
    let director: String?
    let country: String?
    let age: String?
    let mpaaRating: String?
    let genre: String?
    let releaseDate: String?
    let duration: String?
    let rating: String?
    let youtubeTrailer: String?
    let video: XtreamMediaCodecInfo?
    let audio: XtreamMediaCodecInfo?
    let bitrate: Int?

    enum CodingKeys: String, CodingKey {
        case movieImage = "movie_image"
        case coverBig = "cover_big"
        case backdropPath = "backdrop_path"
        case oName = "o_name"
        case tmdbId = "tmdb_id"
        case plot, cast, director, country, age, genre, duration, rating, video, audio, bitrate
        case mpaaRating = "mpaa_rating"
        case releaseDate = "releasedate"
        case youtubeTrailer = "youtube_trailer"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        movieImage = try? c.decode(String.self, forKey: .movieImage)
        coverBig = try? c.decode(String.self, forKey: .coverBig)
        oName = try? c.decode(String.self, forKey: .oName)
        if let t = try? c.decode(String.self, forKey: .tmdbId) { tmdbId = t }
        else if let ti = try? c.decode(Int.self, forKey: .tmdbId) { tmdbId = String(ti) }
        else { tmdbId = nil }
        if let arr = try? c.decode([String].self, forKey: .backdropPath) { backdropPath = arr }
        else if let s = try? c.decode(String.self, forKey: .backdropPath), !s.isEmpty { backdropPath = [s] }
        else { backdropPath = nil }
        plot = try? c.decode(String.self, forKey: .plot)
        cast = try? c.decode(String.self, forKey: .cast)
        director = try? c.decode(String.self, forKey: .director)
        country = try? c.decode(String.self, forKey: .country)
        age = try? c.decode(String.self, forKey: .age)
        mpaaRating = try? c.decode(String.self, forKey: .mpaaRating)
        genre = try? c.decode(String.self, forKey: .genre)
        releaseDate = try? c.decode(String.self, forKey: .releaseDate)
        duration = try? c.decode(String.self, forKey: .duration)
        youtubeTrailer = try? c.decode(String.self, forKey: .youtubeTrailer)
        video = try? c.decode(XtreamMediaCodecInfo.self, forKey: .video)
        audio = try? c.decode(XtreamMediaCodecInfo.self, forKey: .audio)
        bitrate = (try? c.decode(Int.self, forKey: .bitrate)) ?? Int((try? c.decode(String.self, forKey: .bitrate)) ?? "")
        if let r = try? c.decode(String.self, forKey: .rating) { rating = r }
        else if let d = try? c.decode(Double.self, forKey: .rating) { rating = String(format: "%.1f", d) }
        else { rating = nil }
    }
}

// MARK: - Series, Seasons & Episodes
struct XtreamSeriesItem: Decodable, Identifiable, Hashable {
    let seriesId: Int
    let name: String
    let cover: String?
    let categoryId: String?
    let rating: String?
    let plot: String?
    let director: String?
    let genre: String?
    let releaseDate: String?
    let lastModified: Int64
    let episodeRunTime: String?
    let youtubeTrailer: String?
    var id: Int { seriesId }

    enum CodingKeys: String, CodingKey {
        case seriesId = "series_id"
        case name, cover, rating, plot, director, genre
        case categoryId = "category_id"
        case releaseDate = "releaseDate"
        case lastModified = "last_modified"
        case episodeRunTime = "episode_run_time"
        case youtubeTrailer = "youtube_trailer"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        seriesId = (try? c.decode(Int.self, forKey: .seriesId)) ?? Int((try? c.decode(String.self, forKey: .seriesId)) ?? "0") ?? 0
        name = (try? c.decode(String.self, forKey: .name)) ?? "Sans titre"
        cover = try? c.decode(String.self, forKey: .cover)
        categoryId = try? c.decode(String.self, forKey: .categoryId)
        plot = try? c.decode(String.self, forKey: .plot)
        director = try? c.decode(String.self, forKey: .director)
        genre = try? c.decode(String.self, forKey: .genre)
        releaseDate = try? c.decode(String.self, forKey: .releaseDate)
        lastModified = Int64((try? c.decode(String.self, forKey: .lastModified)) ?? "") ?? (try? c.decode(Int64.self, forKey: .lastModified)) ?? 0
        episodeRunTime = try? c.decode(String.self, forKey: .episodeRunTime)
        youtubeTrailer = try? c.decode(String.self, forKey: .youtubeTrailer)
        if let r = try? c.decode(String.self, forKey: .rating) { rating = r }
        else if let d = try? c.decode(Double.self, forKey: .rating) { rating = String(format: "%.1f", d) }
        else { rating = nil }
    }
}

struct XtreamSeasonInfo: Decodable, Identifiable, Hashable {
    let seasonNumber: Int
    let name: String?
    let overview: String?
    let airDate: String?
    let episodeCount: Int?
    let coverBig: String?
    let voteAverage: String?
    var id: Int { seasonNumber }

    enum CodingKeys: String, CodingKey {
        case seasonNumber = "season_number"
        case name, overview
        case airDate = "air_date"
        case episodeCount = "episode_count"
        case coverBig = "cover_big"
        case voteAverage = "vote_average"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        seasonNumber = (try? c.decode(Int.self, forKey: .seasonNumber)) ?? Int((try? c.decode(String.self, forKey: .seasonNumber)) ?? "1") ?? 1
        name = try? c.decode(String.self, forKey: .name)
        overview = try? c.decode(String.self, forKey: .overview)
        airDate = try? c.decode(String.self, forKey: .airDate)
        episodeCount = (try? c.decode(Int.self, forKey: .episodeCount)) ?? Int((try? c.decode(String.self, forKey: .episodeCount)) ?? "")
        coverBig = try? c.decode(String.self, forKey: .coverBig)
        if let s = try? c.decode(String.self, forKey: .voteAverage) { voteAverage = s }
        else if let d = try? c.decode(Double.self, forKey: .voteAverage) { voteAverage = String(format: "%.1f", d) }
        else { voteAverage = nil }
    }
}

struct XtreamEpisode: Decodable, Identifiable, Hashable {
    let id: String
    let title: String
    let containerExtension: String?
    let episodeNum: Int
    let season: Int

    enum CodingKeys: String, CodingKey {
        case id, title
        case containerExtension = "container_extension"
        case episodeNum = "episode_num"
        case season
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        if let s = try? c.decode(String.self, forKey: .id) { id = s }
        else if let i = try? c.decode(Int.self, forKey: .id) { id = String(i) }
        else { id = UUID().uuidString }
        title = (try? c.decode(String.self, forKey: .title)) ?? "Épisode"
        containerExtension = try? c.decode(String.self, forKey: .containerExtension)
        episodeNum = (try? c.decode(Int.self, forKey: .episodeNum)) ?? Int((try? c.decode(String.self, forKey: .episodeNum)) ?? "1") ?? 1
        season = (try? c.decode(Int.self, forKey: .season)) ?? Int((try? c.decode(String.self, forKey: .season)) ?? "1") ?? 1
    }
}

struct XtreamSeriesInfoDetail: Decodable {
    let name: String?
    let cover: String?
    let plot: String?
    let cast: String?
    let director: String?
    let genre: String?
    let releaseDate: String?
    let episodeRunTime: String?
    let rating: String?
    let youtubeTrailer: String?
    let backdropPath: [String]?

    enum CodingKeys: String, CodingKey {
        case name, cover, plot, cast, director, genre, rating
        case releaseDate = "releaseDate"
        case episodeRunTime = "episode_run_time"
        case youtubeTrailer = "youtube_trailer"
        case backdropPath = "backdrop_path"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        name = try? c.decode(String.self, forKey: .name)
        cover = try? c.decode(String.self, forKey: .cover)
        plot = try? c.decode(String.self, forKey: .plot)
        cast = try? c.decode(String.self, forKey: .cast)
        director = try? c.decode(String.self, forKey: .director)
        genre = try? c.decode(String.self, forKey: .genre)
        releaseDate = try? c.decode(String.self, forKey: .releaseDate)
        episodeRunTime = try? c.decode(String.self, forKey: .episodeRunTime)
        youtubeTrailer = try? c.decode(String.self, forKey: .youtubeTrailer)
        if let arr = try? c.decode([String].self, forKey: .backdropPath) { backdropPath = arr }
        else if let s = try? c.decode(String.self, forKey: .backdropPath), !s.isEmpty { backdropPath = [s] }
        else { backdropPath = nil }
        if let r = try? c.decode(String.self, forKey: .rating) { rating = r }
        else if let d = try? c.decode(Double.self, forKey: .rating) { rating = String(format: "%.1f", d) }
        else { rating = nil }
    }
}

struct XtreamSeriesInfoResponse: Decodable {
    let seasons: [XtreamSeasonInfo]?
    let info: XtreamSeriesInfoDetail?
    let episodes: [String: [XtreamEpisode]]?
}

// MARK: - EPG & Replay
struct XtreamEpgResponse: Decodable {
    let epgListings: [XtreamEpgItem]?
    enum CodingKeys: String, CodingKey {
        case epgListings = "epg_listings"
    }
}

struct XtreamEpgItem: Decodable, Identifiable, Hashable {
    let id: String
    let title: String
    let start: String
    let end: String
    let startTimestamp: Int64
    let stopTimestamp: Int64
    let hasArchive: Int

    enum CodingKeys: String, CodingKey {
        case id, title, start, end
        case startTimestamp = "start_timestamp"
        case stopTimestamp = "stop_timestamp"
        case hasArchive = "has_archive"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? UUID().uuidString
        let rawTitle = (try? c.decode(String.self, forKey: .title)) ?? "Programme"
        if let data = Data(base64Encoded: rawTitle), let decoded = String(data: data, encoding: .utf8), !decoded.isEmpty {
            title = decoded
        } else {
            title = rawTitle
        }
        start = (try? c.decode(String.self, forKey: .start)) ?? ""
        end = (try? c.decode(String.self, forKey: .end)) ?? ""
        startTimestamp = Int64((try? c.decode(String.self, forKey: .startTimestamp)) ?? "") ?? (try? c.decode(Int64.self, forKey: .startTimestamp)) ?? 0
        stopTimestamp = Int64((try? c.decode(String.self, forKey: .stopTimestamp)) ?? "") ?? (try? c.decode(Int64.self, forKey: .stopTimestamp)) ?? 0
        hasArchive = (try? c.decode(Int.self, forKey: .hasArchive)) ?? Int((try? c.decode(String.self, forKey: .hasArchive)) ?? "0") ?? 0
    }
}

struct SavedCredentials: Codable {
    var serverURL: String
    var username: String
    var password: String
}

func countryFlag(for categoryName: String) -> String {
    let u = categoryName.uppercased()
    if u.hasPrefix("FR") || u.contains("FRANCE") || u.contains("FRANÇAIS") || u.contains("FRANCAIS") { return "🇫🇷" }
    if u.hasPrefix("IL") || u.contains("ISRAEL") || u.contains("HEBREW") || u.contains("עברית") { return "🇮🇱" }
    if u.hasPrefix("US") || u.contains("USA") || u.contains("UNITED STATES") { return "🇺🇸" }
    if u.hasPrefix("UK") || u.contains("UNITED KINGDOM") || u.contains("BRITISH") { return "🇬🇧" }
    if u.hasPrefix("ES") || u.contains("SPAIN") || u.contains("ESPAGNE") || u.contains("LATIN") { return "🇪🇸" }
    if u.hasPrefix("IT") || u.contains("ITALY") || u.contains("ITALIE") { return "🇮🇹" }
    if u.hasPrefix("DE") || u.contains("GERMAN") || u.contains("ALLEMAGNE") { return "🇩🇪" }
    if u.hasPrefix("BE") || u.contains("BELG") { return "🇧🇪" }
    if u.hasPrefix("CH") || u.contains("SWISS") || u.contains("SUISSE") { return "🇨🇭" }
    if u.hasPrefix("CA") || u.contains("CANADA") || u.contains("QUEBEC") { return "🇨🇦" }
    if u.hasPrefix("PT") || u.contains("PORTUGAL") { return "🇵🇹" }
    if u.hasPrefix("BR") || u.contains("BRAZIL") || u.contains("BRASIL") { return "🇧🇷" }
    if u.hasPrefix("MA") || u.contains("MAROC") || u.contains("MOROCCO") { return "🇲🇦" }
    if u.hasPrefix("TN") || u.contains("TUNIS") { return "🇹🇳" }
    if u.hasPrefix("DZ") || u.contains("ALGER") { return "🇩🇿" }
    if u.hasPrefix("AR") || u.contains("ARAB") || u.contains("MBC") { return "🇸🇦" }
    if u.hasPrefix("TR") || u.contains("TURK") { return "🇹🇷" }
    if u.hasPrefix("NL") || u.contains("NETHERLANDS") { return "🇳🇱" }
    if u.hasPrefix("RU") || u.contains("RUSSIA") { return "🇷🇺" }
    if u.contains("SPORT") || u.contains("FIFA") || u.contains("FOOT") || u.contains("PPV") { return "⚽️" }
    if u.contains("CINÉ") || u.contains("CINE") || u.contains("FILM") || u.contains("MOVIE") || u.contains("4K") { return "🎬" }
    if u.contains("KID") || u.contains("ENFANT") || u.contains("DISNEY") || u.contains("ANIM") { return "🧸" }
    if u.contains("RÉCENT") || u.contains("RECENT") || u.contains("NOUVEAU") || u.contains("2026") || u.contains("2027") { return "✨" }
    return "🌍"
}
