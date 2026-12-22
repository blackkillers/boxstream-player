import SwiftUI
import AppKit

/// Netflix-style full-bleed Detail Page with ALL Xtream metadata activated
/// (director, country, age/MPAA, video/audio codecs, bitrate, TMDB ID, original title, season overview/cover/rating)
struct MediaDetailOverlayView: View {
    @ObservedObject var vm: AppViewModel

    private func openYouTubeTrailer(title: String, trailerId: String?) {
        let urlStr: String
        if let tid = trailerId, !tid.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            urlStr = tid.lowercased().hasPrefix("http") ? tid : "https://www.youtube.com/watch?v=\(tid)"
        } else {
            let cleanTitle = title.replacingOccurrences(of: "|", with: " ").replacingOccurrences(of: "4K", with: "")
            let q = "\(cleanTitle) official trailer".addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? cleanTitle
            urlStr = "https://www.youtube.com/results?search_query=\(q)"
        }
        if let url = URL(string: urlStr) { NSWorkspace.shared.open(url) }
    }

    var body: some View {
        let t = vm.l10n
        ZStack {
            BSColors.bgBlack.ignoresSafeArea()

            if let bgStr = vm.detailBackdropURL, let url = URL(string: bgStr) {
                GeometryReader { geo in
                    AsyncImage(url: url) { phase in
                        if case .success(let img) = phase {
                            img.resizable()
                                .aspectRatio(contentMode: .fill)
                                .frame(width: geo.size.width, height: geo.size.height)
                                .clipped()
                                .opacity(0.42)
                        }
                    }
                }
                .ignoresSafeArea()
            }

            LinearGradient(colors: [Color.black.opacity(0.35), Color.black.opacity(0.75), BSColors.bgBlack], startPoint: .leading, endPoint: .trailing)
                .ignoresSafeArea()
            LinearGradient(colors: [Color.black.opacity(0.55), Color.clear, BSColors.bgBlack], startPoint: .top, endPoint: .bottom)
                .ignoresSafeArea()

            VStack(spacing: 0) {
                HStack {
                    Button { vm.closeDetail() } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "chevron.left")
                            Text(t.backToCatalog)
                        }
                        .font(.system(size: 13.5, weight: .bold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 16).padding(.vertical, 9)
                        .background(.ultraThinMaterial)
                        .clipShape(Capsule())
                        .overlay(Capsule().stroke(BSColors.borderGlass, lineWidth: 1))
                    }
                    .buttonStyle(.plain)

                    Spacer()

                    HStack(spacing: 8) {
                        BoxStreamLogoView(size: 28)
                        BoxStreamWordmark(fontSize: 18, betaText: t.betaBadge)
                    }
                }
                .padding(.horizontal, 36)
                .padding(.top, 26)

                ScrollView {
                    VStack(alignment: .leading, spacing: 26) {
                        HStack(alignment: .top, spacing: 38) {
                            if let posterStr = vm.detailPosterURL, let pUrl = URL(string: posterStr) {
                                AsyncImage(url: pUrl) { phase in
                                    if case .success(let img) = phase {
                                        img.resizable().aspectRatio(contentMode: .fill)
                                            .frame(width: 240, height: 350)
                                            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                                            .overlay(RoundedRectangle(cornerRadius: 20).stroke(BSColors.gold.opacity(0.45), lineWidth: 1.5))
                                            .shadow(color: .black.opacity(0.75), radius: 28, y: 14)
                                    } else {
                                        RoundedRectangle(cornerRadius: 20).fill(BSColors.bgCard).frame(width: 240, height: 350)
                                    }
                                }
                            }

                            VStack(alignment: .leading, spacing: 12) {
                                Text(vm.detailIsSeries ? "\(t.series.uppercased()) · BOXSTREAM 4K" : "\(t.movies.uppercased()) · BOXSTREAM 4K")
                                    .font(.system(size: 11.5, weight: .bold))
                                    .tracking(1.6)
                                    .foregroundStyle(BSColors.gold)

                                Text(vm.detailTitle)
                                    .font(.system(size: 38, weight: .black, design: .rounded))
                                    .foregroundStyle(.white)
                                    .lineLimit(3)

                                if let orig = vm.detailOriginalTitle, !orig.isEmpty, orig.lowercased() != vm.detailTitle.lowercased() {
                                    Text(orig).font(.subheadline.italic()).foregroundStyle(BSColors.textSecondary)
                                }

                                // Rich Metadata Row (Rating · Year · Age/MPAA · Country · Duration · Genre)
                                HStack(spacing: 10) {
                                    if let r = vm.detailRating, !r.isEmpty, r != "0" {
                                        Text("★ \(r)")
                                            .font(.system(size: 12.5, weight: .bold))
                                            .foregroundStyle(.black)
                                            .padding(.horizontal, 9).padding(.vertical, 4)
                                            .background(BSColors.gold).cornerRadius(6)
                                    }
                                    if let age = vm.detailAgeRating, !age.isEmpty {
                                        Text(age)
                                            .font(.system(size: 11.5, weight: .bold))
                                            .foregroundStyle(.white)
                                            .padding(.horizontal, 8).padding(.vertical, 3)
                                            .overlay(RoundedRectangle(cornerRadius: 5).stroke(Color.white.opacity(0.5), lineWidth: 1))
                                    }
                                    if let y = vm.detailYear, !y.isEmpty {
                                        Text(y).font(.subheadline.bold()).foregroundStyle(.white)
                                    }
                                    if let c = vm.detailCountry, !c.isEmpty {
                                        Text("• \(c)").font(.subheadline).foregroundStyle(BSColors.textSecondary)
                                    }
                                    if let d = vm.detailDuration, !d.isEmpty {
                                        Text("• \(d)").font(.subheadline).foregroundStyle(BSColors.textSecondary)
                                    }
                                    if let g = vm.detailGenre, !g.isEmpty {
                                        Text("• \(g)").font(.subheadline).foregroundStyle(BSColors.textSecondary).lineLimit(1)
                                    }
                                }

                                // Technical Codec & Bitrate Badges (from Xtream video/audio/bitrate)
                                if !vm.detailTechBadges.isEmpty {
                                    HStack(spacing: 8) {
                                        ForEach(vm.detailTechBadges, id: \.self) { badge in
                                            Text(badge)
                                                .font(.system(size: 10.5, weight: .bold, design: .monospaced))
                                                .foregroundStyle(BSColors.gold)
                                                .padding(.horizontal, 9).padding(.vertical, 4)
                                                .background(BSColors.goldSoft)
                                                .cornerRadius(6)
                                        }
                                    }
                                }

                                if vm.isLoadingDetail {
                                    HStack(spacing: 10) {
                                        ProgressView().controlSize(.small).tint(BSColors.gold)
                                        Text("...").font(.caption).foregroundStyle(BSColors.textSecondary)
                                    }
                                } else {
                                    Text(vm.detailPlot.isEmpty ? "4K HDR · Multi-Audio & Subtitles" : vm.detailPlot)
                                        .font(.system(size: 15))
                                        .foregroundStyle(.white.opacity(0.90))
                                        .lineSpacing(5)
                                        .frame(maxWidth: 660, alignment: .leading)

                                    if let dir = vm.detailDirector, !dir.isEmpty {
                                        Text("\(t.isFrench ? "Réalisateur" : "Director") : \(dir)")
                                            .font(.caption.bold())
                                            .foregroundStyle(.white.opacity(0.85))
                                    }
                                    if let cast = vm.detailCast, !cast.isEmpty {
                                        Text("\(t.isFrench ? "Casting" : "Cast") : \(cast)")
                                            .font(.caption)
                                            .foregroundStyle(BSColors.textSecondary)
                                            .lineLimit(2)
                                            .frame(maxWidth: 660, alignment: .leading)
                                    }
                                }

                                HStack(spacing: 14) {
                                    let savedVodProgress: WatchProgressItem? = vm.detailVod.flatMap { vm.watchProgress(for: "vod:\($0.streamId)") }
                                    Button {
                                        if let vod = vm.detailVod {
                                            vm.playVod(vod, resumeMs: savedVodProgress?.positionMs ?? 0)
                                        } else if let firstEp = vm.detailEpisodes.first, let ser = vm.detailSeries {
                                            let epProg = vm.watchProgress(for: "ep:\(firstEp.id)")
                                            vm.playEpisode(firstEp, seriesName: ser.name, resumeMs: epProg?.positionMs ?? 0)
                                        }
                                    } label: {
                                        HStack(spacing: 10) {
                                            Image(systemName: "play.fill").font(.system(size: 16, weight: .black))
                                            if let prog = savedVodProgress {
                                                Text("\(t.resumeAt) \(formatMs(prog.positionMs))")
                                                    .font(.system(size: 15, weight: .bold))
                                            } else {
                                                Text(vm.detailIsSeries ? t.watchEpisode1 : t.watchMovie)
                                                    .font(.system(size: 15, weight: .bold))
                                            }
                                        }
                                        .foregroundStyle(.black)
                                        .padding(.horizontal, 26).padding(.vertical, 13)
                                        .background(BSColors.gold)
                                        .clipShape(Capsule())
                                        .shadow(color: BSColors.gold.opacity(0.45), radius: 14, y: 4)
                                    }
                                    .buttonStyle(.plain)

                                    if savedVodProgress != nil, let vod = vm.detailVod {
                                        Button { vm.playVod(vod, resumeMs: 0) } label: {
                                            HStack(spacing: 6) {
                                                Image(systemName: "arrow.counterclockwise")
                                                Text(t.startOver).font(.system(size: 13.5, weight: .bold))
                                            }
                                            .foregroundStyle(.white)
                                            .padding(.horizontal, 16).padding(.vertical, 13)
                                            .background(BSColors.bgGlassStrong)
                                            .clipShape(Capsule())
                                            .overlay(Capsule().stroke(BSColors.borderGlass, lineWidth: 1))
                                        }
                                        .buttonStyle(.plain)
                                    }

                                    Button {
                                        openYouTubeTrailer(title: vm.detailTitle, trailerId: vm.detailYoutubeTrailer)
                                    } label: {
                                        HStack(spacing: 8) {
                                            Image(systemName: "play.tv.fill").foregroundStyle(BSColors.dangerRed)
                                            Text(t.youtubeTrailer).font(.system(size: 14, weight: .bold)).foregroundStyle(.white)
                                        }
                                        .padding(.horizontal, 20).padding(.vertical, 13)
                                        .background(.ultraThinMaterial)
                                        .background(BSColors.bgGlassStrong)
                                        .clipShape(Capsule())
                                        .overlay(Capsule().stroke(BSColors.borderGlass, lineWidth: 1))
                                    }
                                    .buttonStyle(.plain)

                                    if let favKey = vm.detailFavoriteKey {
                                        let isFav = vm.favorites.contains(favKey)
                                        Button { vm.toggleFavorite(favKey) } label: {
                                            Image(systemName: isFav ? "heart.fill" : "heart")
                                                .foregroundStyle(isFav ? BSColors.gold : .white)
                                                .frame(width: 44, height: 44)
                                                .background(BSColors.bgGlass)
                                                .clipShape(Circle())
                                                .overlay(Circle().stroke(isFav ? BSColors.gold : BSColors.borderGlass, lineWidth: 1))
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }
                                .padding(.top, 8)
                            }
                            Spacer()
                        }
                        .padding(.horizontal, 42)
                        .padding(.top, 22)

                        // Series Seasons (with rich Xtream season overview/date/rating!) & Episodes
                        if vm.detailIsSeries, let ser = vm.detailSeries {
                            VStack(alignment: .leading, spacing: 14) {
                                let seasons = Array(Set(vm.detailEpisodes.map { $0.season })).sorted()
                                HStack(spacing: 10) {
                                    Text(t.isFrench ? "Saisons & Épisodes" : "Seasons & Episodes")
                                        .font(.title3.bold()).foregroundStyle(.white)
                                    ScrollView(.horizontal, showsIndicators: false) {
                                        HStack(spacing: 8) {
                                            ForEach(seasons, id: \.self) { seasonNum in
                                                let sel = vm.selectedDetailSeason == seasonNum
                                                Button { vm.selectedDetailSeason = seasonNum } label: {
                                                    Text("\(t.isFrench ? "Saison" : "Season") \(seasonNum)")
                                                        .font(.system(size: 12.5, weight: sel ? .bold : .medium))
                                                        .foregroundStyle(sel ? .black : .white)
                                                        .padding(.horizontal, 14).padding(.vertical, 6)
                                                        .background(sel ? BSColors.gold : BSColors.bgGlass)
                                                        .clipShape(Capsule())
                                                }
                                                .buttonStyle(.plain)
                                            }
                                        }
                                    }
                                }
                                .padding(.horizontal, 42)

                                if let seasonMeta = vm.detailSeasons.first(where: { $0.seasonNumber == vm.selectedDetailSeason }),
                                   let ov = seasonMeta.overview, !ov.isEmpty {
                                    HStack(spacing: 14) {
                                        if let air = seasonMeta.airDate, !air.isEmpty {
                                            Text(air).font(.caption.bold()).foregroundStyle(BSColors.gold)
                                        }
                                        if let va = seasonMeta.voteAverage, !va.isEmpty, va != "0" {
                                            Text("★ \(va)").font(.caption.bold()).foregroundStyle(BSColors.gold)
                                        }
                                        Text(ov).font(.caption).foregroundStyle(BSColors.textSecondary).lineLimit(2)
                                    }
                                    .padding(.horizontal, 42)
                                }

                                let eps = vm.detailEpisodes.filter { $0.season == vm.selectedDetailSeason }
                                LazyVGrid(columns: [GridItem(.adaptive(minimum: 280, maximum: 360), spacing: 14)], spacing: 14) {
                                    ForEach(eps) { ep in
                                        Button {
                                            vm.playEpisode(ep, seriesName: ser.name)
                                        } label: {
                                            HStack(spacing: 12) {
                                                Text("E\(ep.episodeNum)")
                                                    .font(.system(size: 13, weight: .black))
                                                    .foregroundStyle(.black)
                                                    .frame(width: 42, height: 42)
                                                    .background(BSColors.gold)
                                                    .cornerRadius(10)
                                                VStack(alignment: .leading, spacing: 3) {
                                                    Text(ep.title).font(.system(size: 13.5, weight: .bold)).foregroundStyle(.white).lineLimit(2)
                                                    Text("S\(ep.season) · E\(ep.episodeNum)").font(.caption).foregroundStyle(BSColors.textSecondary)
                                                }
                                                Spacer()
                                                Image(systemName: "play.circle.fill").font(.title2).foregroundStyle(BSColors.gold)
                                            }
                                            .padding(14)
                                            .background(.ultraThinMaterial)
                                            .background(BSColors.bgGlass)
                                            .cornerRadius(14)
                                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(BSColors.borderGlass, lineWidth: 1))
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }
                                .padding(.horizontal, 42)
                                .padding(.bottom, 36)
                            }
                        }
                    }
                }
            }
        }
    }
}
