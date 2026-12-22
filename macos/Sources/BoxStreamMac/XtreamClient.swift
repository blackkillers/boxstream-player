import Foundation
import AVFoundation

enum XtreamError: LocalizedError {
    case invalidURL
    case httpError(Int)
    case authFailed(String)
    case decodeFailed(String)

    var errorDescription: String? {
        switch self {
        case .invalidURL: return "URL serveur invalide."
        case .httpError(let code): return "Erreur serveur HTTP \(code)."
        case .authFailed(let msg): return "Connexion refusée : \(msg)"
        case .decodeFailed(let msg): return "Réponse invalide : \(msg)"
        }
    }
}

final class XtreamClient {
    let serverURL: String
    let username: String
    let password: String
    private let session: URLSession

    init(serverURL: String, username: String, password: String) {
        var clean = serverURL.trimmingCharacters(in: .whitespacesAndNewlines)
        while clean.hasSuffix("/") { clean.removeLast() }
        if !clean.lowercased().hasPrefix("http://") && !clean.lowercased().hasPrefix("https://") {
            clean = "http://" + clean
        }
        self.serverURL = clean
        self.username = username.trimmingCharacters(in: .whitespacesAndNewlines)
        self.password = password.trimmingCharacters(in: .whitespacesAndNewlines)

        let cfg = URLSessionConfiguration.default
        cfg.timeoutIntervalForRequest = 25
        cfg.timeoutIntervalForResource = 60
        cfg.httpAdditionalHeaders = ["User-Agent": "BoxStreamMac/2.6.0 (macOS; VLCKit)"]
        self.session = URLSession(configuration: cfg)
    }

    private func apiURL(action: String? = nil, extra: [String: String] = [:]) throws -> URL {
        guard var comp = URLComponents(string: "\(serverURL)/player_api.php") else {
            throw XtreamError.invalidURL
        }
        var items = [
            URLQueryItem(name: "username", value: username),
            URLQueryItem(name: "password", value: password)
        ]
        if let action { items.append(URLQueryItem(name: "action", value: action)) }
        for (k, v) in extra { items.append(URLQueryItem(name: k, value: v)) }
        comp.queryItems = items
        guard let url = comp.url else { throw XtreamError.invalidURL }
        return url
    }

    private func fetchJSON<T: Decodable>(_ type: T.Type, action: String? = nil, extra: [String: String] = [:]) async throws -> T {
        let url = try apiURL(action: action, extra: extra)
        let (data, response) = try await session.data(from: url)
        guard let http = response as? HTTPURLResponse else {
            throw XtreamError.httpError(-1)
        }
        guard (200...299).contains(http.statusCode) else {
            throw XtreamError.httpError(http.statusCode)
        }
        do {
            return try JSONDecoder().decode(T.self, from: data)
        } catch {
            throw XtreamError.decodeFailed(error.localizedDescription)
        }
    }

    func authenticate() async throws -> XtreamAuthResponse {
        let res = try await fetchJSON(XtreamAuthResponse.self)
        guard res.userInfo?.auth == 1 else {
            throw XtreamError.authFailed(res.userInfo?.status ?? "Identifiants incorrects")
        }
        return res
    }

    func fetchLiveCategories() async throws -> [XtreamCategory] {
        try await fetchJSON([XtreamCategory].self, action: "get_live_categories")
    }

    func fetchLiveStreams(categoryId: String? = nil) async throws -> [XtreamLiveStream] {
        let extra = categoryId != nil ? ["category_id": categoryId!] : [:]
        return try await fetchJSON([XtreamLiveStream].self, action: "get_live_streams", extra: extra)
    }

    func fetchVodCategories() async throws -> [XtreamCategory] {
        try await fetchJSON([XtreamCategory].self, action: "get_vod_categories")
    }

    func fetchVodStreams(categoryId: String? = nil) async throws -> [XtreamVodStream] {
        let extra = categoryId != nil ? ["category_id": categoryId!] : [:]
        return try await fetchJSON([XtreamVodStream].self, action: "get_vod_streams", extra: extra)
    }

    func fetchVodInfo(vodId: Int) async throws -> XtreamVodInfoResponse {
        try await fetchJSON(XtreamVodInfoResponse.self, action: "get_vod_info", extra: ["vod_id": String(vodId)])
    }

    func fetchSeriesCategories() async throws -> [XtreamCategory] {
        try await fetchJSON([XtreamCategory].self, action: "get_series_categories")
    }

    func fetchSeries(categoryId: String? = nil) async throws -> [XtreamSeriesItem] {
        let extra = categoryId != nil ? ["category_id": categoryId!] : [:]
        return try await fetchJSON([XtreamSeriesItem].self, action: "get_series", extra: extra)
    }

    func fetchSeriesInfo(seriesId: Int) async throws -> XtreamSeriesInfoResponse {
        try await fetchJSON(XtreamSeriesInfoResponse.self, action: "get_series_info", extra: ["series_id": String(seriesId)])
    }

    func fetchEpgTable(streamId: Int) async throws -> [XtreamEpgItem] {
        let res = try await fetchJSON(XtreamEpgResponse.self, action: "get_simple_data_table", extra: ["stream_id": String(streamId)])
        return res.epgListings ?? []
    }

    func fetchShortEpg(streamId: Int, limit: Int = 2) async throws -> [XtreamEpgItem] {
        let res = try await fetchJSON(XtreamEpgResponse.self, action: "get_short_epg", extra: ["stream_id": String(streamId), "limit": String(limit)])
        return res.epgListings ?? []
    }

    static func checkOtaUpdate() async -> MacOtaManifest? {
        guard let url = URL(string: "https://boxstream.stream/api/macos-update") else { return nil }
        var req = URLRequest(url: url)
        req.timeoutInterval = 8
        req.cachePolicy = .reloadIgnoringLocalAndRemoteCacheData
        guard let (data, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode),
              let manifest = try? JSONDecoder().decode(MacOtaManifest.self, from: data) else {
            return nil
        }
        return manifest
    }

    func liveStreamURL(streamId: Int, ext: String = "ts") -> URL? {
        URL(string: "\(serverURL)/live/\(username)/\(password)/\(streamId).\(ext)")
    }

    func vodStreamURL(streamId: Int, ext: String?) -> URL? {
        let cleanExt = (ext ?? "mp4").trimmingCharacters(in: .whitespacesAndNewlines)
        return URL(string: "\(serverURL)/movie/\(username)/\(password)/\(streamId).\(cleanExt.isEmpty ? "mp4" : cleanExt)")
    }

    func seriesEpisodeURL(episodeId: String, ext: String?) -> URL? {
        let cleanExt = (ext ?? "mp4").trimmingCharacters(in: .whitespacesAndNewlines)
        return URL(string: "\(serverURL)/series/\(username)/\(password)/\(episodeId).\(cleanExt.isEmpty ? "mp4" : cleanExt)")
    }

    func replayStreamURL(streamId: Int, startTimestamp: Int64, durationMinutes: Int) -> URL? {
        let date = Date(timeIntervalSince1970: TimeInterval(startTimestamp))
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd:HH-mm"
        f.timeZone = TimeZone(secondsFromGMT: 0)
        let startStr = f.string(from: date)
        let dur = max(10, durationMinutes)
        return URL(string: "\(serverURL)/timeshift/\(username)/\(password)/\(dur)/\(startStr)/\(streamId).ts")
    }

    func probeStreamReachable(url: URL) async -> (ok: Bool, status: Int, contentType: String) {
        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.setValue("bytes=0-1023", forHTTPHeaderField: "Range")
        req.timeoutInterval = 15
        do {
            let (_, resp) = try await session.data(for: req)
            if let http = resp as? HTTPURLResponse {
                let ct = http.value(forHTTPHeaderField: "Content-Type") ?? ""
                return ((200...399).contains(http.statusCode), http.statusCode, ct)
            }
            return (false, -1, "")
        } catch {
            return (false, -1, error.localizedDescription)
        }
    }

    /// Lightweight M3U playlist loader for M3U multi-account profiles
    static func fetchM3U(urlString: String) async throws -> (categories: [XtreamCategory], streams: [XtreamLiveStream]) {
        guard let url = URL(string: urlString.trimmingCharacters(in: .whitespacesAndNewlines)) else {
            throw XtreamError.invalidURL
        }
        let (data, resp) = try await URLSession.shared.data(from: url)
        if let http = resp as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
            throw XtreamError.httpError(http.statusCode)
        }
        guard let text = String(data: data, encoding: .utf8) ?? String(data: data, encoding: .isoLatin1) else {
            throw XtreamError.decodeFailed("Playlist M3U illisible")
        }

        var catMap: [String: String] = [:]
        var cats: [XtreamCategory] = []
        var streams: [XtreamLiveStream] = []
        var pendingName = ""
        var pendingLogo: String? = nil
        var pendingGroup = "Playlist M3U"
        var idx = 1

        for rawLine in text.components(separatedBy: .newlines) {
            let line = rawLine.trimmingCharacters(in: .whitespacesAndNewlines)
            if line.isEmpty { continue }
            if line.hasPrefix("#EXTINF") {
                if let comma = line.lastIndex(of: ",") {
                    pendingName = String(line[line.index(after: comma)...]).trimmingCharacters(in: .whitespaces)
                }
                if let gRange = line.range(of: "group-title=\""),
                   let end = line[gRange.upperBound...].firstIndex(of: "\"") {
                    let grp = String(line[gRange.upperBound..<end])
                    pendingGroup = grp.isEmpty ? "Playlist M3U" : grp
                } else {
                    pendingGroup = "Playlist M3U"
                }
                if let lRange = line.range(of: "tvg-logo=\""),
                   let end = line[lRange.upperBound...].firstIndex(of: "\"") {
                    pendingLogo = String(line[lRange.upperBound..<end])
                } else {
                    pendingLogo = nil
                }
            } else if !line.hasPrefix("#") && (line.hasPrefix("http://") || line.hasPrefix("https://")) {
                let catId: String
                if let existing = catMap[pendingGroup] {
                    catId = existing
                } else {
                    catId = "m3u_\(cats.count + 1)"
                    catMap[pendingGroup] = catId
                    cats.append(XtreamCategory(categoryId: catId, categoryName: pendingGroup))
                }
                streams.append(XtreamLiveStream(
                    streamId: idx,
                    name: pendingName.isEmpty ? "Flux #\(idx)" : pendingName,
                    streamIcon: pendingLogo,
                    categoryId: catId,
                    directURL: line
                ))
                idx += 1
                pendingName = ""
            }
        }
        return (cats, streams)
    }
}
