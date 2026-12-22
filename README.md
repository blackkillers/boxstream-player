# BoxStream Player

**BoxStream Player** est un lecteur multimédia multiplateforme open-source conçu pour lire vos propres sources **Xtream Codes** et playlists **M3U / M3U8** avec une interface unifiée, fluide et sans transit vidéo serveur (lecture 100 % directe côté client).

Site officiel & téléchargements : **[boxstream.stream](https://boxstream.stream)** · Assistant d'installation : **[boxstream.stream/installer](https://boxstream.stream/fr/installer)**

> **Avertissement légal** : BoxStream Player est un lecteur multimédia neutre. Il ne fournit, n'héberge ni ne distribue aucun contenu audiovisuel, chaîne TV ou abonnement. L'utilisateur est seul responsable des sources légales qu'il ajoute.

---

## Plateformes supportées

| Plateforme | Technologie | Moteur vidéo | Répertoire |
|---|---|---|---|
| **Android TV / Google TV / Fire TV / Mobile** | Kotlin · Jetpack Compose | Media3 ExoPlayer (4K HW) + LibVLC (secours logiciel) | [`android-tv/`](android-tv/) |
| **Windows (x64) & Linux (x86_64)** | Rust · Tauri v2 | HLS.js · MPEG-TS · WebView2 / WebKitGTK | [`desktop/`](desktop/) |
| **macOS (Apple Silicon & Intel)** | Swift · SwiftUI | LibVLC 4K natif + VideoToolbox HW | [`macos/`](macos/) |
| **WebPlayer (Navigateurs & Smart TV)** | HTML5 / Next.js | HLS.js · MPEG-TS · HLS natif Safari (0 % transit serveur) | [`web-player/`](web-player/) |

---

## Fonctionnalités principales

- **Interface unifiée multi-OS** : expérience homogène en mode Sombre OLED (`#06070A`) et mode Clair blanc pur (`#FFFFFF`), avec fonds d'écran dégradés ou photo libres de droit et animation vectorielle officielle au démarrage.
- **TV en direct & Guide TV (EPG)** : classement par pays et catégories, programmes *En cours* avec barre de progression temps réel, *À suivre*, reprise au début (**StartOver**) et **rappels de programmes/matchs** (alerte 2 minutes avant le début).
- **Replay (Catch-up 7 jours)** : navigation en 3 colonnes (*Pays & Catégories → Chaînes → Date & Programmes*) avec résolution automatique des affiches et gestion exacte du fuseau horaire serveur.
- **Films & Séries (VOD)** : fiches détaillées (synopsis, casting, réalisateur, durée, note), bande-annonce YouTube, gestion multi-saisons/épisodes et reprise de lecture au timecode exact (*Continuer à regarder*).
- **Multi-Vue 2 / 4 écrans** : suivi simultané de plusieurs flux en direct avec bascule audio instantanée au clic, aux touches `1`–`4` ou aux flèches directionnelles.
- **Télécommande TV & Smartphone** : mappage unifié des touches télécommande (`Retour`, `OK`, `Lecture/Pause`, `±15s`, zapping numérique `0`–`9`, `Dernière chaîne`), appui long sur `OK` (Favoris + Masquer un contenu, réaffichable dans Paramètres) et couplage clavier smartphone par **QR Code**.
- **Synchronisation Cloud sécurisée** : synchronisation des favoris, contenus masqués et positions de reprise entre appareils via empreinte SHA-256 côté client (aucun identifiant en clair stocké).
- **Multi-comptes & Contrôle parental** : gestion de profils Xtream Codes / M3U, masquage automatique des catégories adultes et verrouillage par code PIN.
- **Mises à jour OTA & Confidentialité** : vérification manuelle ou automatique des nouvelles versions, stockage local chiffré (Android Keystore AES-GCM).

---

## Compilation

### Android TV / Android (`android-tv/`)
```bash
cd android-tv
./gradlew assembleDirectRelease
```
Définissez la variable d'environnement `BOXSTREAM_KS_PASS` (ou `boxstream.ks.pass` dans un fichier `local.properties` non versionné) pour signer la release.

### Windows & Linux (`desktop/`)
```bash
cd desktop
docker build -f Dockerfile.build -t boxstream-desktop .
```
Signature Authenticode open-source avec **`osslsigncode`** :
```bash
./scripts/sign-windows-osslsigncode.sh BoxStream-unsigned.exe BoxStream.exe cert.p12 "$CERT_PASS"
```
> *Note Windows SmartScreen* : `osslsigncode` génère une signature PE Authenticode standard. Pour supprimer entièrement l'avertissement Microsoft Defender SmartScreen sur les machines tierces, un certificat émis par une Autorité de Certification reconnue par Microsoft (ex. SignPath Foundation pour projets open-source éligibles ou Azure Trusted Signing) est nécessaire.

### macOS (`macos/`)
```bash
cd macos
swift build -c release
```

---

## Sécurité & Licence

- Analyse automatique des secrets via **GitHub Actions + Gitleaks** ([`.github/workflows/security-ci.yml`](.github/workflows/security-ci.yml)).
- Distribué sous licence **[MIT](LICENSE)**.
