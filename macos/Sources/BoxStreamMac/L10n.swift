import Foundation

enum AppLanguageMode: String, Codable, CaseIterable, Identifiable {
    case system = "system"
    case fr = "fr"
    case en = "en"
    var id: String { rawValue }
}

enum AppThemeMode: String, Codable, CaseIterable, Identifiable {
    case system = "system"
    case dark = "dark"
    case light = "light"
    var id: String { rawValue }
}

enum HomeBackgroundStyle: String, Codable, CaseIterable, Identifiable {
    case boxstreamGold = "boxstreamGold"
    case auroraCyanViolet = "auroraCyanViolet"
    case midnightCinema = "midnightCinema"
    case deepOcean = "deepOcean"
    case warmAmber = "warmAmber"
    case goldSilkPhoto = "goldSilkPhoto"
    case cinemaLoungePhoto = "cinemaLoungePhoto"
    case goldArchitecturePhoto = "goldArchitecturePhoto"
    case catalogBlur = "catalogBlur"
    var id: String { rawValue }
}

struct L10n {
    let isFrench: Bool

    init(mode: AppLanguageMode) {
        switch mode {
        case .fr: self.isFrench = true
        case .en: self.isFrench = false
        case .system:
            let preferred = Locale.preferredLanguages.first?.lowercased() ?? "fr"
            self.isFrench = preferred.hasPrefix("fr")
        }
    }

    var betaBadge: String { isFrench ? "BÊTA" : "BETA" }
    var home: String { isFrench ? "Accueil" : "Home" }
    var liveTV: String { isFrench ? "TV en Direct" : "Live TV" }
    var movies: String { isFrench ? "Films" : "Movies" }
    var series: String { isFrench ? "Séries" : "Series" }
    var replay: String { "Replay" }
    var favorites: String { isFrench ? "Favoris" : "Favorites" }
    var myFavorites: String { isFrench ? "Mes Favoris" : "My Favorites" }
    var syncNow: String { isFrench ? "Synchroniser" : "Sync Now" }
    var settings: String { isFrench ? "Paramètres" : "Settings" }
    var close: String { isFrench ? "Fermer" : "Close" }
    var back: String { isFrench ? "Retour" : "Back" }
    var backToCatalog: String { isFrench ? "Retour au catalogue" : "Back to catalog" }
    var searchPlaceholder: String { isFrench ? "Rechercher partout (toutes catégories)..." : "Search everywhere (all categories)..." }
    var allCategories: String { isFrench ? "Toutes les catégories" : "All categories" }
    var watchMovie: String { isFrench ? "Regarder le film" : "Watch Movie" }
    var watchEpisode1: String { isFrench ? "Regarder S1 E1" : "Watch S1 E1" }
    var youtubeTrailer: String { isFrench ? "Bande-annonce YouTube" : "YouTube Trailer" }
    var audioTrack: String { isFrench ? "Voix / Audio" : "Audio" }
    var subtitles: String { isFrench ? "Sous-titres" : "Subtitles" }
    var disabled: String { isFrench ? "Désactivés" : "Off" }
    var loadSrt: String { isFrench ? "Charger un fichier .srt / .ass..." : "Load .srt / .ass file..." }
    var login: String { isFrench ? "Se connecter" : "Sign In" }
    var connecting: String { isFrench ? "Connexion..." : "Connecting..." }
    var logout: String { isFrench ? "Se déconnecter" : "Sign Out" }
    var expiresOn: String { isFrench ? "Expire le" : "Expires on" }
    var daysLeft: String { isFrench ? "j restants" : "d left" }
    var unlimited: String { isFrench ? "Illimité" : "Unlimited" }
    var trialBadge: String { isFrench ? "Essai 24h" : "24h Trial" }
    var activeSub: String { isFrench ? "Abonnement Actif" : "Active Plan" }
    var screens: String { isFrench ? "écran(s)" : "screen(s)" }
    var updateAvailable: String { isFrench ? "Mise à jour disponible" : "Update Available" }
    var checkUpdates: String { isFrench ? "Vérifier les mises à jour OTA" : "Check for OTA Updates" }
    var upToDate: String { isFrench ? "Votre app est à jour" : "Your app is up to date" }
    var downloadUpdate: String { isFrench ? "Télécharger la MAJ" : "Download Update" }
    var appearanceTitle: String { isFrench ? "Apparence, Langue & Fonds" : "Appearance, Language & Backgrounds" }
    var themeLabel: String { isFrench ? "Thème d'interface" : "Interface Theme" }
    var themeSystem: String { isFrench ? "Comme le système" : "Match System" }
    var themeDark: String { isFrench ? "Sombre (OLED)" : "Dark (OLED)" }
    var themeLight: String { isFrench ? "Clair" : "Light" }
    var languageLabel: String { isFrench ? "Langue de l'interface" : "Interface Language" }
    var langSystem: String { isFrench ? "Système (Auto)" : "System (Auto)" }
    var backgroundLabel: String { isFrench ? "Fond de la page d'accueil" : "Home Background" }
    var xtreamSyncTitle: String { isFrench ? "Synchronisation serveur Xtream & OTA" : "Xtream Server Sync & OTA Updates" }
    var syncFreqLabel: String { isFrench ? "Mise à jour auto du serveur" : "Auto-refresh server catalog" }
    var everyNDays: (Int) -> String { { n in isFrench ? "Auto tous les \(n) jour\(n > 1 ? "s" : "")" : "Auto every \(n) day\(n > 1 ? "s" : "")" } }
    var otaAutoLabel: String { isFrench ? "Vérifier automatiquement les mises à jour BoxStream (OTA)" : "Automatically check for BoxStream updates (OTA)" }
    var channelsLabel: String { isFrench ? "Chaînes" : "Channels" }
    var moviesLabel: String { isFrench ? "Films" : "Movies" }
    var seriesLabel: String { isFrench ? "Séries" : "Series" }
    var countriesLiveTitle: String { isFrench ? "Pays & Catégories TV" : "Countries & TV Categories" }
    var movieCatsTitle: String { isFrench ? "Catégories Films" : "Movie Categories" }
    var seriesCatsTitle: String { isFrench ? "Catégories Séries" : "Series Categories" }
    var recentSort: String { isFrench ? "Derniers ajouts" : "Recently Added" }
    var defaultSort: String { isFrench ? "Ordre serveur" : "Server Order" }
    var powerSaveLabel: String { isFrench ? "Mode Économie d'énergie (couper les effets de fond sur batterie)" : "Power Save Mode (disable background effects on battery)" }
    var onBatteryText: String { isFrench ? "Sur batterie — effets réduits" : "On Battery — effects reduced" }
    var onPowerText: String { isFrench ? "Sur secteur — qualité maximale" : "Plugged in — full visuals" }
    var multiView: String { isFrench ? "Multi-Vue 4K" : "Multi-View 4K" }
    var continueWatching: String { isFrench ? "Continuer à regarder" : "Continue Watching" }
    var resumeAt: String { isFrench ? "Reprendre à" : "Resume at" }
    var startOver: String { isFrench ? "Depuis le début" : "Start Over" }
    var parentalTitle: String { isFrench ? "Contrôle parental par code PIN (Profil actif)" : "Parental Control PIN (Active Profile)" }
    var enterPinTitle: String { isFrench ? "Catégorie protégée — Code PIN requis" : "Protected Category — PIN Required" }
    var wrongPinText: String { isFrench ? "Code PIN incorrect" : "Incorrect PIN" }
    var unlock: String { isFrench ? "Déverrouiller" : "Unlock" }

    func bgName(_ style: HomeBackgroundStyle) -> String {
        switch style {
        case .boxstreamGold: return isFrench ? "Dégradé BoxStream Or & Pur" : "BoxStream Gold & Pure Gradient"
        case .auroraCyanViolet: return isFrench ? "Aurore Cyan & Violet" : "Aurora Cyan & Violet"
        case .midnightCinema: return isFrench ? "Cinéma Minuit (Bleu Nuit)" : "Midnight Cinema (Deep Blue)"
        case .deepOcean: return isFrench ? "Océan Profond (Émeraude)" : "Deep Ocean (Emerald)"
        case .warmAmber: return isFrench ? "Ambre Doré & Cuivre" : "Warm Amber & Copper"
        case .goldSilkPhoto: return isFrench ? "🖼️ Fond Photo : Soie Dorée (Libre de droit)" : "🖼️ Wallpaper: Golden Silk (Royalty-free)"
        case .cinemaLoungePhoto: return isFrench ? "🖼️ Fond Photo : Salle Cinéma 4K (Libre de droit)" : "🖼️ Wallpaper: 4K Cinema Hall (Royalty-free)"
        case .goldArchitecturePhoto: return isFrench ? "🖼️ Fond Photo : Architecture Or & Lumière (Libre de droit)" : "🖼️ Wallpaper: Gold Architecture (Royalty-free)"
        case .catalogBlur: return isFrench ? "Affiche du catalogue floutée" : "Blurred Catalog Poster"
        }
    }
}
