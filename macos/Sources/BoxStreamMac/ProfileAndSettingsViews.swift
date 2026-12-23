import SwiftUI
import AppKit

/// Netflix-style Multi-Account Bubble Switcher (Xtream Codes + M3U)
struct ProfileBubblesModal: View {
    @ObservedObject var vm: AppViewModel

    private let bubbleColors: [Color] = [
        BSColors.gold,
        Color(red: 0.0, green: 0.78, blue: 0.95),
        Color(red: 0.62, green: 0.32, blue: 0.96),
        Color(red: 0.16, green: 0.80, blue: 0.45),
        Color(red: 0.96, green: 0.35, blue: 0.45)
    ]

    var body: some View {
        let t = vm.l10n
        ZStack {
            Color.black.opacity(0.82).ignoresSafeArea()
                .onTapGesture {
                    vm.addingAccountModal = false
                    vm.showProfilesSheet = false
                }

            VStack(spacing: 22) {
                HStack {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(vm.addingAccountModal
                             ? (t.isFrench ? "Ajouter un compte" : "Add Account")
                             : (t.isFrench ? "Qui regarde ? (Multi-Comptes)" : "Who's watching? (Multi-Account)"))
                            .font(.title2.bold())
                            .foregroundStyle(BSColors.textPrimary)
                        Text(t.isFrench
                             ? "Basculez en 1 clic entre vos comptes Xtream Codes et playlists M3U"
                             : "Switch in 1 click between your Xtream Codes accounts and M3U playlists")
                            .font(.caption)
                            .foregroundStyle(BSColors.textSecondary)
                    }
                    Spacer()
                    Button(t.close) {
                        vm.addingAccountModal = false
                        vm.showProfilesSheet = false
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(BSColors.gold)
                }

                if !vm.addingAccountModal {
                    // Active Account Xtream Summary Card
                    if let created = vm.accountCreatedFormatted {
                        HStack(spacing: 14) {
                            Image(systemName: "person.badge.shield.checkmark.fill").foregroundStyle(BSColors.gold)
                            Text("\(t.isFrench ? "Activé le" : "Activated") \(created)  •  \(vm.accountConnectionsText)  •  \(vm.accountExpiryShortText)")
                                .font(.caption.bold())
                                .foregroundStyle(.white.opacity(0.9))
                            Spacer()
                        }
                        .padding(12)
                        .background(BSColors.bgGlass)
                        .cornerRadius(12)
                    }

                    HStack(spacing: 24) {
                        ForEach(Array(vm.profiles.enumerated()), id: \.element.id) { idx, prof in
                            let isActive = vm.activeProfileId == prof.id
                            let col = bubbleColors[idx % bubbleColors.count]
                            VStack(spacing: 10) {
                                Button {
                                    Task { await vm.switchProfile(prof) }
                                } label: {
                                    ZStack {
                                        Circle()
                                            .fill(col.opacity(0.22))
                                            .frame(width: 86, height: 86)
                                            .overlay(Circle().stroke(isActive ? BSColors.gold : col.opacity(0.6), lineWidth: isActive ? 3.5 : 1.5))
                                        Text(String(prof.name.prefix(2)).uppercased())
                                            .font(.system(size: 26, weight: .black, design: .rounded))
                                            .foregroundStyle(col)
                                    }
                                }
                                .buttonStyle(.plain)

                                Text(prof.name)
                                    .font(.system(size: 13.5, weight: isActive ? .bold : .medium))
                                    .foregroundStyle(BSColors.textPrimary)
                                    .lineLimit(1)
                                Text(prof.kind == .xtream ? "Xtream" : "M3U")
                                    .font(.system(size: 10.5, weight: .bold))
                                    .foregroundStyle(isActive ? BSColors.gold : BSColors.textSecondary)

                                if vm.profiles.count > 1 {
                                    Button { vm.deleteProfile(prof) } label: {
                                        Image(systemName: "trash").font(.caption2).foregroundStyle(BSColors.dangerRed.opacity(0.85))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .frame(width: 106)
                        }

                        VStack(spacing: 10) {
                            Button { vm.addingAccountModal = true } label: {
                                ZStack {
                                    Circle()
                                        .fill(BSColors.bgGlass)
                                        .frame(width: 86, height: 86)
                                        .overlay(Circle().stroke(BSColors.borderGlass, style: StrokeStyle(lineWidth: 1.5, dash: [5])))
                                    Image(systemName: "plus").font(.system(size: 30, weight: .bold)).foregroundStyle(BSColors.textPrimary)
                                }
                            }
                            .buttonStyle(.plain)
                            Text(t.isFrench ? "Ajouter" : "Add")
                                .font(.system(size: 13.5, weight: .semibold)).foregroundStyle(BSColors.textSecondary)
                            Text("Xtream / M3U").font(.system(size: 10.5)).foregroundStyle(BSColors.textSecondary)
                        }
                        .frame(width: 106)
                    }
                    .padding(.vertical, 10)

                    Divider()

                    HStack {
                        Spacer()
                        Button(role: .destructive) {
                            vm.showProfilesSheet = false
                            vm.logout()
                        } label: {
                            HStack(spacing: 6) {
                                Image(systemName: "rectangle.portrait.and.arrow.right")
                                Text(t.logout)
                            }
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(BSColors.dangerRed)
                            .padding(.horizontal, 16).padding(.vertical, 8)
                            .background(BSColors.dangerRed.opacity(0.14))
                            .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                } else {
                    VStack(alignment: .leading, spacing: 12) {
                        Picker("", selection: $vm.newProfKind) {
                            Text("Xtream Codes").tag(AccountKind.xtream)
                            Text("M3U / M3U8").tag(AccountKind.m3u)
                        }
                        .pickerStyle(.segmented)

                        TextField(t.isFrench ? "Nom du profil" : "Profile name", text: $vm.newProfName)
                            .textFieldStyle(.roundedBorder)

                        if vm.newProfKind == .xtream {
                            TextField("URL (http://...)", text: $vm.newProfServer).textFieldStyle(.roundedBorder)
                            TextField(t.isFrench ? "Nom d'utilisateur" : "Username", text: $vm.newProfUser).textFieldStyle(.roundedBorder)
                            SecureField(t.isFrench ? "Mot de passe" : "Password", text: $vm.newProfPass).textFieldStyle(.roundedBorder)
                        } else {
                            TextField("URL M3U / M3U8", text: $vm.newProfM3U).textFieldStyle(.roundedBorder)
                        }

                        HStack(spacing: 12) {
                            Button(t.isFrench ? "Annuler" : "Cancel") { vm.addingAccountModal = false }.buttonStyle(.bordered)
                            Spacer()
                            Button(t.isFrench ? "Enregistrer & Connecter" : "Save & Connect") {
                                let prof = AccountProfile(
                                    name: vm.newProfName.isEmpty ? (vm.newProfKind == .xtream ? vm.newProfUser : "Playlist M3U") : vm.newProfName,
                                    kind: vm.newProfKind,
                                    serverURL: vm.newProfServer,
                                    username: vm.newProfUser,
                                    password: vm.newProfPass,
                                    m3uURL: vm.newProfM3U
                                )
                                vm.addingAccountModal = false
                                vm.newProfName = ""; vm.newProfServer = ""; vm.newProfUser = ""; vm.newProfPass = ""; vm.newProfM3U = ""
                                Task { await vm.addAndSwitchProfile(prof) }
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(BSColors.gold)
                            .disabled(vm.newProfKind == .xtream ? (vm.newProfServer.isEmpty || vm.newProfUser.isEmpty || vm.newProfPass.isEmpty) : vm.newProfM3U.isEmpty)
                        }
                        .padding(.top, 8)
                    }
                }
            }
            .padding(30)
            .frame(width: 690)
            .background(.ultraThinMaterial)
            .background(BSColors.bgSurface.opacity(0.95))
            .cornerRadius(26)
            .overlay(RoundedRectangle(cornerRadius: 26).stroke(BSColors.borderGlass, lineWidth: 1))
        }
    }
}

/// Apple TV / tvOS-style 2-Column Split Settings Modal (Appearance, Playback, Ultimate Account Audit, Multi-Server Sync, Parental, OTA)
struct SettingsModalView: View {
    @ObservedObject var vm: AppViewModel

    private func navItems(_ isFr: Bool) -> [(Int, String, String)] {
        [
            (0, isFr ? "Apparence & Fonds" : "Appearance", "paintbrush.fill"),
            (1, isFr ? "Lecture & Codecs" : "Playback & Codecs", "play.tv.fill"),
            (2, isFr ? "Audit Compte Ultime" : "Account Audit", "checkmark.seal.fill"),
            (3, isFr ? "Sync & Multi-Serveurs" : "Sync & Servers", "arrow.triangle.2.circlepath"),
            (4, isFr ? "Contrôle Parental" : "Parental Control", "lock.shield.fill"),
            (5, isFr ? "Mises à jour & Logs" : "Updates & Logs", "sparkles")
        ]
    }

    private func tvCard<Content: View>(title: String, icon: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 8) {
                Image(systemName: icon).foregroundStyle(BSColors.gold)
                Text(title).font(.system(size: 14, weight: .bold)).foregroundStyle(BSColors.textPrimary)
            }
            content()
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(BSColors.bgGlass)
        .cornerRadius(18)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(BSColors.borderGlass, lineWidth: 1))
    }

    private func statTile(label: String, value: String, accent: Color = BSColors.gold) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label).font(.caption2.bold()).foregroundStyle(BSColors.textSecondary)
            Text(value).font(.system(size: 16, weight: .heavy, design: .rounded)).foregroundStyle(accent).lineLimit(1)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(BSColors.bgCard)
        .cornerRadius(12)
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(BSColors.borderGlass, lineWidth: 0.8))
    }

    var body: some View {
        let t = vm.l10n
        let isFr = t.isFrench
        ZStack {
            Color.black.opacity(0.78).ignoresSafeArea()
                .onTapGesture {
                    vm.saveSettings()
                    vm.showSettingsSheet = false
                }

            VStack(spacing: 0) {
                // Header
                HStack(spacing: 12) {
                    BoxStreamLogoView(size: 32)
                    VStack(alignment: .leading, spacing: 2) {
                        HStack(spacing: 8) {
                            Text(isFr ? "Réglages BoxStream" : "BoxStream Settings")
                                .font(.system(size: 20, weight: .heavy, design: .rounded))
                                .foregroundStyle(BSColors.textPrimary)
                            Text("v\(CURRENT_MAC_VERSION) \(t.betaBadge)")
                                .font(.caption2.bold())
                                .foregroundStyle(.black)
                                .padding(.horizontal, 8).padding(.vertical, 3)
                                .background(BSColors.gold).clipShape(Capsule())
                        }
                        Text(isFr ? "Style Apple TV · Optimisé Apple Silicon & Intel" : "Apple TV Style · Optimized for Apple Silicon & Intel")
                            .font(.caption).foregroundStyle(BSColors.textSecondary)
                    }
                    Spacer()
                    Button(t.close) {
                        vm.saveSettings()
                        vm.showSettingsSheet = false
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(BSColors.gold)
                }
                .padding(.horizontal, 26).padding(.vertical, 18)

                Divider()

                // 2-Column Apple TV Split Body
                HStack(spacing: 0) {
                    // Left Sidebar
                    VStack(spacing: 6) {
                        ForEach(navItems(isFr), id: \.0) { idx, label, icon in
                            let active = vm.settingsSection == idx
                            Button { vm.settingsSection = idx } label: {
                                HStack(spacing: 11) {
                                    Image(systemName: icon)
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundStyle(active ? .black : BSColors.gold)
                                        .frame(width: 22)
                                    Text(label)
                                        .font(.system(size: 13.5, weight: active ? .bold : .medium))
                                        .foregroundStyle(active ? .black : BSColors.textPrimary)
                                        .lineLimit(1)
                                    Spacer()
                                }
                                .padding(.horizontal, 14).padding(.vertical, 11)
                                .background(active ? BSColors.gold : Color.clear)
                                .cornerRadius(12)
                            }
                            .buttonStyle(.plain)
                        }
                        Spacer()
                        VStack(alignment: .leading, spacing: 4) {
                            Text(vm.codecProfile.arch).font(.caption2.bold()).foregroundStyle(BSColors.gold)
                            Text("\(vm.catalogTotalItems > 0 ? vm.catalogTotalItems : (vm.liveStreams.count + vm.vodStreams.count + vm.seriesItems.count)) \(isFr ? "médias indexés" : "indexed items")")
                                .font(.caption2).foregroundStyle(BSColors.textSecondary)
                        }
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(BSColors.bgCard)
                        .cornerRadius(12)
                    }
                    .padding(16)
                    .frame(width: 235)
                    .background(BSColors.bgCard.opacity(0.6))

                    Divider()

                    // Right Detail Panel
                    ScrollView {
                        VStack(alignment: .leading, spacing: 16) {
                            if vm.settingsSection == 0 {
                                tvCard(title: isFr ? "Thème & Langue" : "Theme & Language", icon: "sun.max.fill") {
                                    HStack {
                                        Text(t.themeLabel).foregroundStyle(BSColors.textPrimary)
                                        Spacer()
                                        Picker("", selection: $vm.settings.themeMode) {
                                            Text(t.themeSystem).tag(AppThemeMode.system)
                                            Text(t.themeDark).tag(AppThemeMode.dark)
                                            Text(t.themeLight).tag(AppThemeMode.light)
                                        }
                                        .pickerStyle(.segmented).frame(width: 300)
                                        .onChange(of: vm.settings.themeMode) { _ in vm.saveSettings() }
                                    }
                                    HStack {
                                        Text(t.languageLabel).foregroundStyle(BSColors.textPrimary)
                                        Spacer()
                                        Picker("", selection: $vm.settings.appLanguage) {
                                            Text(t.langSystem).tag(AppLanguageMode.system)
                                            Text("Français").tag(AppLanguageMode.fr)
                                            Text("English").tag(AppLanguageMode.en)
                                        }
                                        .pickerStyle(.segmented).frame(width: 300)
                                        .onChange(of: vm.settings.appLanguage) { _ in vm.saveSettings() }
                                    }
                                }

                                tvCard(title: t.backgroundLabel, icon: "photo.on.rectangle.angled") {
                                    Picker("", selection: $vm.settings.backgroundStyle) {
                                        ForEach(HomeBackgroundStyle.allCases) { style in
                                            Text(t.bgName(style)).tag(style)
                                        }
                                    }
                                    .onChange(of: vm.settings.backgroundStyle) { _ in vm.saveSettings() }
                                }

                                tvCard(title: isFr ? "Performances & Batterie" : "Performance & Battery", icon: "bolt.circle.fill") {
                                    Toggle(isFr ? "Mode Performance Ultime (0 micro-lag sur grands catalogues)" : "Ultimate Performance Mode (zero lag on huge catalogs)", isOn: $vm.settings.ultimatePerfMode)
                                        .foregroundStyle(BSColors.textPrimary)
                                        .onChange(of: vm.settings.ultimatePerfMode) { _ in vm.saveSettings() }

                                    Toggle(t.powerSaveLabel, isOn: $vm.settings.powerSaveOnBattery)
                                        .foregroundStyle(BSColors.textPrimary)
                                        .onChange(of: vm.settings.powerSaveOnBattery) { _ in
                                            vm.refreshPowerState(); vm.saveSettings()
                                        }

                                    HStack(spacing: 6) {
                                        Image(systemName: vm.isOnBattery ? "battery.75" : "bolt.fill")
                                            .foregroundStyle(vm.isOnBattery ? BSColors.warningOrange : BSColors.successGreen)
                                        Text(vm.isOnBattery ? t.onBatteryText : t.onPowerText)
                                            .font(.caption).foregroundStyle(BSColors.textSecondary)
                                    }
                                }
                            } else if vm.settingsSection == 1 {
                                tvCard(title: "LibVLC 3.7.3 · 4K HDR & Codecs", icon: "play.tv.fill") {
                                    HStack {
                                        Text(isFr ? "Format Live TV par défaut" : "Default Live TV Format").foregroundStyle(BSColors.textPrimary)
                                        Spacer()
                                        Picker("", selection: $vm.settings.defaultLiveFormat) {
                                            Text("MPEG-TS (.ts)").tag("ts")
                                            Text("HLS (.m3u8)").tag("m3u8")
                                        }
                                        .pickerStyle(.segmented).frame(width: 240)
                                        .onChange(of: vm.settings.defaultLiveFormat) { _ in vm.saveSettings() }
                                    }
                                    HStack {
                                        Text(isFr ? "Tampon réseau anti-coupure" : "Network Buffer").foregroundStyle(BSColors.textPrimary)
                                        Spacer()
                                        Picker("", selection: $vm.settings.networkCachingMs) {
                                            Text("800 ms").tag(800)
                                            Text("1500 ms").tag(1500)
                                            Text("3000 ms").tag(3000)
                                        }
                                        .pickerStyle(.segmented).frame(width: 240)
                                        .onChange(of: vm.settings.networkCachingMs) { _ in vm.saveSettings() }
                                    }
                                    Toggle(isFr ? "Décodage matériel VideoToolbox (HEVC / 4K / AV1)" : "VideoToolbox Hardware Decoding", isOn: $vm.settings.hardwareDecoding)
                                        .foregroundStyle(BSColors.textPrimary)
                                        .onChange(of: vm.settings.hardwareDecoding) { _ in vm.saveSettings() }
                                }
                            } else if vm.settingsSection == 2 {
                                tvCard(title: isFr ? "Vérification complète du compte connecté" : "Connected Account Capability Audit", icon: "checkmark.seal.fill") {
                                    HStack(spacing: 10) {
                                        statTile(label: isFr ? "STATUT" : "STATUS", value: vm.userStatus, accent: BSColors.successGreen)
                                        statTile(label: isFr ? "ÉCRANS" : "SCREENS", value: vm.accountConnectionsText)
                                        statTile(label: isFr ? "EXPIRATION" : "EXPIRY", value: vm.accountExpiryShortText, accent: BSColors.textPrimary)
                                    }
                                    HStack(spacing: 10) {
                                        statTile(label: "TV EN DIRECT", value: "\(vm.allLiveStreams.count)")
                                        statTile(label: isFr ? "FILMS VOD" : "MOVIES", value: "\(vm.allVodStreams.count)")
                                        statTile(label: isFr ? "SÉRIES" : "SERIES", value: "\(vm.allSeriesItems.count)")
                                        statTile(label: "REPLAY", value: "\(vm.replayChannels.count)", accent: BSColors.successGreen)
                                    }
                                    VStack(alignment: .leading, spacing: 6) {
                                        Text("\(isFr ? "Formats serveur autorisés" : "Allowed formats") : \(vm.allowedOutputFormats.isEmpty ? "ts, m3u8" : vm.allowedOutputFormats.joined(separator: ", "))")
                                            .font(.caption).foregroundStyle(BSColors.textSecondary)
                                        Text("\(isFr ? "Serveur & Fuseau" : "Server & Timezone") : \(vm.serverProtocolStr.uppercased()) · Port \(vm.serverPortStr) · \(vm.serverTimezone)")
                                            .font(.caption).foregroundStyle(BSColors.textSecondary)
                                        if let created = vm.accountCreatedFormatted {
                                            Text("\(isFr ? "Activé le" : "Activated on") : \(created)")
                                                .font(.caption).foregroundStyle(BSColors.textSecondary)
                                        }
                                    }
                                }

                                if !vm.detectedRegions.isEmpty {
                                    tvCard(title: isFr ? "Pays & Langues détectés sur ce compte (\(vm.detectedRegions.count))" : "Detected Countries & Languages (\(vm.detectedRegions.count))", icon: "globe") {
                                        Text(vm.detectedRegions.joined(separator: "   •   "))
                                            .font(.system(size: 12.5, weight: .semibold))
                                            .foregroundStyle(BSColors.textPrimary)
                                    }
                                }
                            } else if vm.settingsSection == 3 {
                                tvCard(title: isFr ? "Synchronisation Catalogue Xtream" : "Xtream Catalog Auto-Sync", icon: "arrow.triangle.2.circlepath") {
                                    HStack {
                                        Text(t.syncFreqLabel).foregroundStyle(BSColors.textPrimary)
                                        Spacer()
                                        Picker("", selection: $vm.settings.syncIntervalDays) {
                                            ForEach(1...5, id: \.self) { days in
                                                Text(days == 3 ? "\(t.everyNDays(days)) ★" : t.everyNDays(days)).tag(days)
                                            }
                                        }
                                        .frame(width: 220)
                                        .onChange(of: vm.settings.syncIntervalDays) { _ in vm.saveSettings() }
                                    }
                                    HStack {
                                        Text("\(isFr ? "Dernière synchronisation" : "Last sync") : \(vm.lastSyncFormatted)")
                                            .font(.caption).foregroundStyle(BSColors.textSecondary)
                                        Spacer()
                                        Button(t.syncNow) { Task { await vm.loadInitialCatalog() } }
                                            .buttonStyle(.borderedProminent).tint(BSColors.gold)
                                    }
                                }

                                tvCard(title: isFr ? "Synchro Universelle Multi-Serveurs (Ultime)" : "Universal Multi-Server Sync", icon: "icloud.and.arrow.up.fill") {
                                    Text(isFr
                                         ? "Si votre forfait Ultime bascule sur un autre serveur miroir, indiquez un code personnel identique sur vos appareils pour conserver Favoris et Reprises."
                                         : "If your Ultimate plan switches to another mirror server, set the same personal sync code across devices to keep Favorites and Watch Progress.")
                                        .font(.caption).foregroundStyle(BSColors.textSecondary)
                                    HStack(spacing: 10) {
                                        TextField(isFr ? "Code Synchro Universel (optionnel)" : "Universal Sync Code (optional)", text: $vm.settings.universalSyncCode)
                                            .textFieldStyle(.roundedBorder)
                                        Button(isFr ? "Enregistrer" : "Save") { vm.saveSettings() }
                                            .buttonStyle(.bordered)
                                    }
                                }
                            } else if vm.settingsSection == 4 {
                                tvCard(title: t.parentalTitle, icon: "lock.shield.fill") {
                                    Toggle(isFr ? "Masquer les catégories Adultes (+18)" : "Hide Adult (+18) Categories", isOn: $vm.settings.hideAdultCategories)
                                        .foregroundStyle(BSColors.textPrimary)
                                        .onChange(of: vm.settings.hideAdultCategories) { _ in vm.saveSettings() }
                                    Divider()
                                    HStack(spacing: 10) {
                                        SecureField(isFr ? "Code PIN 4 chiffres (vide = désactivé)" : "4-digit PIN (empty = off)", text: $vm.parentalPinDraft)
                                            .textFieldStyle(.roundedBorder).frame(width: 260)
                                        Button(isFr ? "Enregistrer PIN" : "Save PIN") {
                                            vm.updateActiveProfilePin(vm.parentalPinDraft)
                                        }
                                        .buttonStyle(.borderedProminent).tint(BSColors.gold)
                                        if !vm.activeProfilePin.isEmpty {
                                            Text(vm.parentalUnlockedForSession ? "🔓" : "🔒").font(.caption)
                                        }
                                    }
                                }
                            } else {
                                tvCard(title: isFr ? "Mises à jour OTA BoxStream" : "BoxStream OTA Updates", icon: "sparkles") {
                                    Toggle(t.otaAutoLabel, isOn: $vm.settings.autoCheckOTA)
                                        .foregroundStyle(BSColors.textPrimary)
                                        .onChange(of: vm.settings.autoCheckOTA) { _ in vm.saveSettings() }
                                    HStack {
                                        if let ota = vm.availableOtaUpdate {
                                            Text("v\(ota.version) — \(ota.notes ?? t.updateAvailable)")
                                                .font(.caption.bold()).foregroundStyle(BSColors.gold).lineLimit(2)
                                            Spacer()
                                            Button(t.downloadUpdate) {
                                                if let u = URL(string: ota.downloadUrl) { NSWorkspace.shared.open(u) }
                                            }
                                            .buttonStyle(.borderedProminent).tint(BSColors.gold)
                                        } else {
                                            Text(vm.otaCheckStatusText.isEmpty ? "\(t.upToDate) (v\(CURRENT_MAC_VERSION))" : vm.otaCheckStatusText)
                                                .font(.caption).foregroundStyle(BSColors.successGreen)
                                            Spacer()
                                            Button(t.checkUpdates) {
                                                Task { await vm.checkForOtaUpdates(manual: true) }
                                            }
                                            .buttonStyle(.bordered)
                                        }
                                    }
                                }

                                tvCard(title: "Diagnostic & Logs", icon: "cpu.fill") {
                                    Text("\(vm.codecProfile.arch) · \(vm.codecProfile.badgeText)").font(.caption).foregroundStyle(BSColors.successGreen)
                                    ForEach(vm.logs.suffix(10), id: \.self) { line in
                                        Text(line).font(.system(size: 10.5, design: .monospaced)).foregroundStyle(BSColors.textSecondary)
                                    }
                                }
                            }
                        }
                        .padding(22)
                    }
                }
            }
            .frame(width: 860, height: 610)
            .background(.ultraThinMaterial)
            .background(BSColors.bgSurface.opacity(0.96))
            .cornerRadius(26)
            .overlay(RoundedRectangle(cornerRadius: 26).stroke(BSColors.borderGlass, lineWidth: 1))
        }
    }
}
