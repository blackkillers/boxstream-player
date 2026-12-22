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

/// Complete Personalization, Theme, Backgrounds, Language, Auto-Sync (1-5d), OTA & Player Settings Modal
struct SettingsModalView: View {
    @ObservedObject var vm: AppViewModel

    var body: some View {
        let t = vm.l10n
        ZStack {
            Color.black.opacity(0.80).ignoresSafeArea()
                .onTapGesture {
                    vm.saveSettings()
                    vm.showSettingsSheet = false
                }

            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        HStack(spacing: 8) {
                            Text("\(t.settings) BoxStream macOS")
                                .font(.title2.bold())
                                .foregroundStyle(BSColors.gold)
                            Text("v\(CURRENT_MAC_VERSION) \(t.betaBadge)")
                                .font(.caption2.bold())
                                .foregroundStyle(.black)
                                .padding(.horizontal, 7).padding(.vertical, 2)
                                .background(BSColors.gold).clipShape(Capsule())
                        }
                        Text(t.appearanceTitle)
                            .font(.caption)
                            .foregroundStyle(BSColors.textSecondary)
                    }
                    Spacer()
                    Button(t.close) {
                        vm.saveSettings()
                        vm.showSettingsSheet = false
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(BSColors.gold)
                }

                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        // 1. Appearance, Theme, Backgrounds & Language
                        GroupBox {
                            VStack(alignment: .leading, spacing: 14) {
                                HStack {
                                    Text(t.themeLabel).foregroundStyle(BSColors.textPrimary)
                                    Spacer()
                                    Picker("", selection: $vm.settings.themeMode) {
                                        Text(t.themeSystem).tag(AppThemeMode.system)
                                        Text(t.themeDark).tag(AppThemeMode.dark)
                                        Text(t.themeLight).tag(AppThemeMode.light)
                                    }
                                    .pickerStyle(.segmented)
                                    .frame(width: 310)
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
                                    .pickerStyle(.segmented)
                                    .frame(width: 310)
                                    .onChange(of: vm.settings.appLanguage) { _ in vm.saveSettings() }
                                }

                                HStack {
                                    Text(t.backgroundLabel).foregroundStyle(BSColors.textPrimary)
                                    Spacer()
                                    Picker("", selection: $vm.settings.backgroundStyle) {
                                        ForEach(HomeBackgroundStyle.allCases) { style in
                                            Text(t.bgName(style)).tag(style)
                                        }
                                    }
                                    .frame(width: 280)
                                    .onChange(of: vm.settings.backgroundStyle) { _ in vm.saveSettings() }
                                }

                                Toggle(t.powerSaveLabel, isOn: $vm.settings.powerSaveOnBattery)
                                    .foregroundStyle(BSColors.textPrimary)
                                    .onChange(of: vm.settings.powerSaveOnBattery) { _ in
                                        vm.refreshPowerState()
                                        vm.saveSettings()
                                    }

                                HStack(spacing: 6) {
                                    Image(systemName: vm.isOnBattery ? "battery.75" : "bolt.fill")
                                        .foregroundStyle(vm.isOnBattery ? BSColors.warningOrange : BSColors.successGreen)
                                    Text(vm.isOnBattery ? t.onBatteryText : t.onPowerText)
                                        .font(.caption)
                                        .foregroundStyle(BSColors.textSecondary)
                                }
                            }
                            .padding(8)
                        } label: {
                            Label(t.appearanceTitle, systemImage: "paintbrush.fill").foregroundStyle(BSColors.gold)
                        }

                        // 2. Auto Xtream Server Sync (1-5 days) & OTA Updates
                        GroupBox {
                            VStack(alignment: .leading, spacing: 14) {
                                HStack {
                                    Text(t.syncFreqLabel).foregroundStyle(BSColors.textPrimary)
                                    Spacer()
                                    Picker("", selection: $vm.settings.syncIntervalDays) {
                                        ForEach(1...5, id: \.self) { days in
                                            Text(days == 3 ? "\(t.everyNDays(days)) ★" : t.everyNDays(days)).tag(days)
                                        }
                                    }
                                    .frame(width: 230)
                                    .onChange(of: vm.settings.syncIntervalDays) { _ in vm.saveSettings() }
                                }

                                HStack {
                                    Text("\(t.isFrench ? "Dernière synchronisation" : "Last sync") : \(vm.lastSyncFormatted)")
                                        .font(.caption).foregroundStyle(BSColors.textSecondary)
                                    Spacer()
                                    Button(t.syncNow) {
                                        Task { await vm.loadInitialCatalog() }
                                    }
                                    .buttonStyle(.bordered)
                                }

                                Divider()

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
                            .padding(8)
                        } label: {
                            Label(t.xtreamSyncTitle, systemImage: "arrow.triangle.2.circlepath.circle.fill").foregroundStyle(BSColors.gold)
                        }

                        // 3. Player & Codecs Settings
                        GroupBox {
                            VStack(alignment: .leading, spacing: 12) {
                                HStack {
                                    Text(t.isFrench ? "Format Live TV par défaut" : "Default Live TV Format").foregroundStyle(BSColors.textPrimary)
                                    Spacer()
                                    Picker("", selection: $vm.settings.defaultLiveFormat) {
                                        Text("MPEG-TS (.ts)").tag("ts")
                                        Text("HLS (.m3u8)").tag("m3u8")
                                    }
                                    .frame(width: 220)
                                    .onChange(of: vm.settings.defaultLiveFormat) { _ in vm.saveSettings() }
                                }

                                HStack {
                                    Text(t.isFrench ? "Tampon réseau anti-coupure" : "Network Buffer").foregroundStyle(BSColors.textPrimary)
                                    Spacer()
                                    Picker("", selection: $vm.settings.networkCachingMs) {
                                        Text("800 ms").tag(800)
                                        Text("1500 ms").tag(1500)
                                        Text("3000 ms").tag(3000)
                                    }
                                    .frame(width: 220)
                                    .onChange(of: vm.settings.networkCachingMs) { _ in vm.saveSettings() }
                                }

                                Toggle(t.isFrench ? "Masquer les catégories Adultes (+18)" : "Hide Adult (+18) Categories", isOn: $vm.settings.hideAdultCategories)
                                    .foregroundStyle(BSColors.textPrimary)
                                    .onChange(of: vm.settings.hideAdultCategories) { _ in vm.saveSettings() }

                                Divider()

                                VStack(alignment: .leading, spacing: 8) {
                                    Label(t.parentalTitle, systemImage: "lock.shield.fill")
                                        .font(.caption.bold())
                                        .foregroundStyle(BSColors.gold)
                                    HStack(spacing: 10) {
                                        SecureField(t.isFrench ? "Code PIN 4 chiffres (vide = désactivé)" : "4-digit PIN (empty = off)", text: $vm.parentalPinDraft)
                                            .textFieldStyle(.roundedBorder)
                                            .frame(width: 240)
                                        Button(t.isFrench ? "Enregistrer PIN" : "Save PIN") {
                                            vm.updateActiveProfilePin(vm.parentalPinDraft)
                                        }
                                        .buttonStyle(.borderedProminent)
                                        .tint(BSColors.gold)
                                        if !vm.activeProfilePin.isEmpty {
                                            Text(vm.parentalUnlockedForSession ? "🔓" : "🔒")
                                                .font(.caption)
                                        }
                                    }
                                }
                            }
                            .padding(8)
                        } label: {
                            Label("LibVLC 3.7.3 & Codecs", systemImage: "play.tv.fill").foregroundStyle(BSColors.gold)
                        }

                        // 4. Diagnostics
                        GroupBox {
                            VStack(alignment: .leading, spacing: 5) {
                                Text("\(vm.codecProfile.arch) · \(vm.codecProfile.badgeText)").font(.caption).foregroundStyle(BSColors.successGreen)
                                Text("Timezone: \(vm.serverTimezone) · Index: \(vm.allLiveStreams.count) TV / \(vm.allVodStreams.count) VOD / \(vm.allSeriesItems.count) Series")
                                    .font(.caption).foregroundStyle(BSColors.textSecondary)
                                Divider()
                                ForEach(vm.logs.suffix(10), id: \.self) { line in
                                    Text(line).font(.system(size: 10, design: .monospaced)).foregroundStyle(BSColors.successGreen)
                                }
                            }
                            .padding(8)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        } label: {
                            Label("Diagnostic & Logs", systemImage: "cpu.fill").foregroundStyle(BSColors.gold)
                        }
                    }
                }
            }
            .padding(28)
            .frame(width: 750, height: 630)
            .background(.ultraThinMaterial)
            .background(BSColors.bgSurface.opacity(0.95))
            .cornerRadius(24)
            .overlay(RoundedRectangle(cornerRadius: 24).stroke(BSColors.borderGlass, lineWidth: 1))
        }
    }
}
