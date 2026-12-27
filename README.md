<div align="center">

<img src="docs/assets/koi-logo.svg" alt="Koi — Open-Source Android Media Archiver & Offline Video Brain" width="112" height="112" />

# Koi

### Living Zen Pond Media Archiver, Offline Transcript Brain & On-Device FFmpeg Downloader for Android

**Drop a stream. Keep it still.** Save Reels, Carousels, Galleries & 4K YouTube offline, search inside spoken transcripts & jump to exact timestamps, fit clips for Discord/WhatsApp in 1 tap, and watch offline in a private Biometric Pond — zero ads, zero trackers, zero cloud.

[![Website](https://img.shields.io/badge/Website-omkarspace.github.io%2Fkoi-FF5E3A?style=for-the-badge&labelColor=0D0C0B)](https://omkarspace.github.io/koi/)
[![Latest Release](https://img.shields.io/github/v/release/omkarspace/koi?style=for-the-badge&color=FF5E3A&labelColor=0D0C0B)](https://github.com/omkarspace/koi/releases/latest)
[![Android CI](https://img.shields.io/github/actions/workflow/status/omkarspace/koi/ci.yml?style=for-the-badge&label=CI&color=34D399&labelColor=0D0C0B)](https://github.com/omkarspace/koi/actions)
[![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/omkarspace/koi/badge?style=for-the-badge)](https://scorecard.dev/viewer/?uri=github.com/omkarspace/koi)
[![License: MIT](https://img.shields.io/github/license/omkarspace/koi?style=for-the-badge&color=F6F1EA&labelColor=0D0C0B)](LICENSE)
[![Downloads](https://img.shields.io/github/downloads/omkarspace/koi/total?style=for-the-badge&color=FF5E3A&labelColor=0D0C0B)](https://github.com/omkarspace/koi/releases)
[![Android API](https://img.shields.io/badge/Android-10--15%20(API%2029--35)-F6F1EA?style=for-the-badge&labelColor=0D0C0B)](https://github.com/omkarspace/koi/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%2B%20Compose-FF5E3A?style=for-the-badge&labelColor=0D0C0B)](https://kotlinlang.org)

<br /><br />

<a href="https://www.producthunt.com/products/stow-4?embed=true&amp;utm_source=badge-featured&amp;utm_medium=badge&amp;utm_campaign=badge-stow-4" target="_blank" rel="noopener noreferrer"><img alt="Koi - 100% on-device Android downloader for 1,000+ sites | Product Hunt" width="250" height="54" src="https://api.producthunt.com/widgets/embed-image/v1/featured.svg?post_id=1344993&amp;theme=dark&amp;t=1796494530154" /></a>

<br />

[**🌐 Official Website**](https://omkarspace.github.io/koi/) · [**↓ Download Latest APK**](https://github.com/omkarspace/koi/releases/latest) · [Supported Sites](https://omkarspace.github.io/koi/supported-sites/) · [Privacy Audit](https://omkarspace.github.io/koi/privacy/) · [FAQ](https://omkarspace.github.io/koi/faq/)

</div>

---

> **TL;DR — Why Koi?**
> **Koi** (formerly *Stow*) is a free, MIT open-source Android media archiver built with **Kotlin** and **Jetpack Compose**. Featuring an **Obsidian Pond Dark** & **Washi Ceramic Light** spatial interface — complete with a live interactive **Living Zen Pond**, **Yin-Yang Orbit** wake-painted loader, **Leica-inspired Rotary Catch Deck**, **MUBI 3:4 Editorial Poster Vault**, **Spoken Transcript Brain**, **Zero-Chrome Still Cinema**, **Spinning-Disc Podcast Puck**, and a **Ceramic Boarding-Pass Wi-Fi QR Coaster** — Koi pairs on-device **`yt-dlp` Nightly + QuickJS + `FFmpeg` + `Aria2c`** (1,000+ sites, full playlists, Proxy/Tor) with **native multi-slide extractors** (Instagram Carousels & Story Highlights, Reddit Galleries, Bluesky, Imgur & Full-Res Pinterest).

---

## Interface Showcase

<div align="center">
  <a href="https://omkarspace.github.io/koi/">
    <img src="docs/assets/og-card.jpg" alt="Koi — Living Zen Pond Open-Source Android Media Archiver" width="100%" />
  </a>
</div>

<br />

### App Screens

<div align="center">
  <img src="docs/assets/producthunt/02-quality-deck-1270x760.png" alt="Koi Living Zen Pond with Yin-Yang Orbit loader and Washi Light Tactile Rotary Catch Deck" width="100%" />
  <p><em><strong>Living Zen Pond &amp; Tactile Rotary Catch Deck</strong> — Twin equal-size Origami Koi paint your live catch progress in a Yin-Yang orbit, paired with a Leica-inspired rotary format dial and organic M3E Share-Ready FFmpeg presets (Discord &lt;10MB, 5s GIF, Clean Strip) in Obsidian Dark &amp; Washi Ceramic Light.</em></p>
</div>

<br />

<div align="center">
  <img src="docs/assets/producthunt/03-stacks-vault-1270x760.png" alt="Koi MUBI 3:4 Editorial Poster Archive, Zero-Chrome Still Cinema, and Ceramic Boarding-Pass Wi-Fi QR Coaster" width="100%" />
  <p><em><strong>MUBI Poster Archive, Still Cinema &amp; Local Wi-Fi QR Pass</strong> — Expanding 3:4 editorial poster fan, spoken-word transcript search with exact timestamp jump, spinning-disc podcast puck, zero-algorithm Still Cinema, and live-progress 128-bit local Wi-Fi transfer to any PC.</em></p>
</div>

*Designed with an **Obsidian Pond** (`#0D0C0B` / `#191716` / `#FF5E3A` molten coral) & **Washi Ceramic** (`#F6F1EA` / `#EDE5DC`) spatial identity + Material You Dynamic Color using bundled offline editorial serif, **Space Grotesk**, **Plus Jakarta Sans**, and **JetBrains Mono** typography.*

---

## Honest Comparison: Koi vs. Seal vs. YTDLnis

Every great FOSS Android downloader shines at something different. Here is an honest look at where Koi wins — and where established neighbors like **YTDLnis** still lead:

| Capability | **Koi** | **Seal** *(v1.13.1, Oct 2024)* | **YTDLnis** |
| :--- | :---: | :---: | :---: |
| **100% On-Device (`yt-dlp` + `FFmpeg` + QuickJS)** | ✅ Active 2026 | ⚠️ Stale stable | ✅ Active 2026 |
| **Instagram, Reddit, Bluesky, Imgur & Full-Res Pinterest Galleries** | ✅ Native + Slide Picker | ⚠️ Limited | ⚠️ Limited |
| **Offline Video Brain (Spoken Transcript Search + Timestamp Jump)** | ✅ On-Device | ❌ | ❌ |
| **Zero-Algorithm Offline Vertical Swipe Feed** | ✅ Built-In | ❌ | ❌ |
| **1-Tap FFmpeg Share-Ready (Discord <10MB, WhatsApp <16MB, GIF, Strip Meta)** | ✅ Built-In | ❌ | ❌ |
| **Podcast Mini-Player (Resume Position, ±15s, Sleep Timer) + Wi-Fi QR to PC** | ✅ Built-In | ❌ | ❌ |
| **Biometric Media Vault (`FLAG_SECURE`) + Smart `@creator` Tags** | ✅ Built-In | ❌ History list | ❌ History list |
| **Full Playlists, Proxy / Tor (`--proxy`), Clip Trim** | ✅ | ✅ | ✅ |
| **Observe Sources (Auto-Watch Channels), Synced Lyrics, Terminal** | ❌ | ❌ | ✅ Best-in-class |

> *Full 5-way comparison (including NewPipe & Cobalt): [omkarspace.github.io/koi/compare/](https://omkarspace.github.io/koi/compare/)*

---

## Key Features

### Universal On-Device Engine (1,000+ Sites)
- **Embedded `yt-dlp` + `FFmpeg` + `Aria2c`:** Powered by `youtubedl-android`, extracting streams and muxing high-bitrate video + audio directly on your phone.
- **Smart Fallback for Photos & Carousels:** Automatically falls back to Koi's native photo/carousel extractor when a post contains static images (such as Instagram photo carousels).
- **1-Tap Engine Updates:** When a platform changes its API, tap **Update yt-dlp Engine** in **Settings** to pull the latest extractors directly inside the app — no APK reinstall required.

### Format & Quality Picker Bottom Sheet
- Preview the media thumbnail, real title, creator `@handle`, duration, and platform before downloading.
- Switch between **VIDEO** (`1080p`, `720p`, `480p` MP4 with estimated file sizes) and **AUDIO** (`M4A Original` or `MP3 320 kbps`).
- Toggle **Embed Subtitles** and **Embed Cover Art / Metadata** before hitting **Download Now**.

### Dedicated Concurrent Download Queue & Activity Stacks
- Configurable **1–4 concurrent downloads** with live segmented progress bars, **combined multi-download throughput (`MB/s`)**, `ALL · ACTIVE · FAILED · DONE` filter chips, Pause/Resume (`.part` files), and collapsible **Activity Stacks** for multi-slide carousels.
- **Cancel**, **1-tap Retry**, **Wi-Fi Only** & **Charging Only** guards, **Proxy / Orbot Tor (`--proxy`)**, and instant **Open** or **Share** once saved.
- Paste **multiple URLs** (one per line) or full YouTube playlists (no 50-item cap) to batch-queue downloads automatically.

### Full-Bleed Media Vault, Smart Auto-Tagging & Docked Mini-Player
- Clean **2-column `4:5` full-bleed masonry grid** displaying duration badges, real titles, `@creator`, and file size, plus a persistent **Docked Audio Mini-Player** for offline MP3/M4A/FLAC listening.
- **Smart Auto-Tagging** automatically organizes saved items by `@creator` and platform (while always preserving custom `#collection` tags), alongside **All**, **Video**, **Audio**, **Photo**, and **Favorites** filters.
- Search instantly by **title**, **caption**, **`@creator`**, **platform**, or **tag**.
- Long-press for **multi-select bulk Share or Delete** (with Undo snackbar), plus optional **Fingerprint / Face / PIN Vault Lock** (`FLAG_SECURE`).

### Zero-Friction Android Integrations
- **Android Share Sheet + Slide Cherry-Picker:** Share any link from YouTube, Instagram, TikTok, X, or Reddit directly to **Koi** for an animated **Koi Catch** sheet with thumbnail slide cards or the full Rotary Catch Deck (or enable **Instant 1-Tap Share Save** in Settings).
- **Clipboard Auto-Detect & Quick Settings Tile:** Detect copied links on focus or use the Android Quick Settings tile (*"Paste & Save"*).
- **Power-User Controls:** Custom Gallery album subfolder (`Movies/Koi`, `Music/Koi`), custom file naming (`Stow_Title` / `Creator_Title`), **Wi-Fi Only** guard, JSON library metadata backup, and an in-app **Extraction Log**.

---

## Supported Platforms

Koi supports **1,000+ websites** via `yt-dlp` plus native photo/carousel fallback, including:

- **Video & Shorts:** YouTube, YouTube Shorts, Vimeo, Twitch clips, Dailymotion, Bilibili, Loom
- **Social Media:** Instagram (Reels, Posts, Carousels, plus Stories & Highlights with local cookies), TikTok, X (Twitter), Reddit (auto-muxed video + audio), Threads, Facebook, Pinterest, Bluesky
- **Audio & Music:** SoundCloud, Bandcamp, Mixcloud, YouTube Music (extractable as `.m4a` or `.mp3`)

---

## Installation

1. Go to the [**Latest GitHub Release**](https://github.com/omkarspace/koi/releases/latest).
2. Download the APK matching your phone's architecture:
   - **`koi-v4.1.0-arm64-v8a.apk`** — Recommended for almost all modern Android phones (2018+).
   - **`koi-v4.1.0-armeabi-v7a.apk`** — Older 32-bit Android devices.
   - **`koi-v4.1.0-x86_64.apk`** — Android emulators / Chromebooks.
3. Open the downloaded `.apk` and allow *"Install from this source"* if prompted.
4. *(Optional)* Verify APK authenticity before installing:
   ```bash
   # Verify SHA-256 checksum
   sha256sum -c checksums.txt

   # Verify cryptographic GitHub Build Provenance (Sigstore)
   gh attestation verify koi-v4.1.0-arm64-v8a.apk --repo omkarspace/koi
   ```

### Auto-Updates via Obtainium
Track Koi directly from GitHub Releases in [**Obtainium**](https://github.com/ImranR98/Obtainium) by adding `https://github.com/omkarspace/koi` — Obtainium automatically picks your device's ABI APK (`arm64-v8a` / `armeabi-v7a` / `x86_64`).

### ReVanced External Downloader Integration
In **YouTube ReVanced**: go to **Settings → ReVanced → Player → External downloads → Downloader package name** and enter:
```text
io.github.omkarspace.koi
```
Tapping the download button in ReVanced will open Koi's Rotary Catch Deck overlay directly.

> **Requirements:** Android 10 or higher (`minSdk 29`, `targetSdk 35`).

---

## Architecture & Tech Stack

> See **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** for the full folder structure, API layer, error handling, state management, and contributor guide.

```mermaid
flowchart LR
    U[User / Share Sheet / Clipboard] --> UI[Jetpack Compose UI\nHome · Queue · Library · Settings]
    UI --> VM[ViewModels + StateFlow]
    VM --> Q[DownloadQueueManager\n2-Slot Semaphore]
    Q --> YT[YtDlpEngine\nyt-dlp + FFmpeg + Aria2c]
    VM --> FB[Legacy Photo/Carousel\nExtractor Chain]
    YT --> MS[MediaStoreWriter\nMovies / Music / Pictures]
    FB --> MS
    MS --> DB[(Room SQLite v3\nLibrary + Metadata)]
```

- **Language & UI:** Kotlin 2.0, Jetpack Compose (Material 3), bundled offline fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`)
- **Media Engine:** `io.github.junkfood02.youtubedl-android:0.18.1` (`library`, `ffmpeg`, `aria2c`), AndroidX Media3 ExoPlayer
- **Storage & Persistence:** Android Scoped Storage (`MediaStore`), Room Database, Jetpack DataStore Preferences
- **Networking & Images:** OkHttp 4, Kotlinx Serialization, Coil + `coil-video`
- **Security:** AndroidX Biometric (`BiometricPrompt`), ProGuard/R8 shrinking

---

## Building from Source

```bash
# 1. Clone the repository
git clone https://github.com/omkarspace/koi.git
cd koi

# 2. Run unit tests
./gradlew test

# 3. Build split Debug APKs (arm64-v8a, armeabi-v7a, x86_64)
./gradlew assembleDebug
```

Generated APKs will be located in `app/build/outputs/apk/debug/`.

---

## Privacy, Security & Permissions

- **100% Direct by Default (Opt-In Fallbacks Only):** Every link connects directly between your device and the target media host (or your own configured HTTP/SOCKS5/Tor proxy). Optional third-party fallback APIs (`tikwm.com` for TikTok photo slideshows, `api.vxtwitter.com` for X fallback) are **strictly OFF by default** and disclosed in the in-app **Network Audit**.
- **Zero Telemetry & Zero Trackers:** No Firebase Analytics, no Crashlytics, no ad SDKs, no Google Play Services, and Google's encrypted `dependenciesInfo` APK metadata blob is stripped at build time.
- **Zero Logins Required:** Works immediately on install. Optional local `cookies.txt` import stays 100% on-device with 1-tap deletion.
- **Incognito Mode & Hardened Biometric Vault:** Save directly to Gallery without logging history, and lock the Library behind biometrics with `FLAG_SECURE` screen-capture protection and automatic background re-lock.
- **Scoped Storage Only:** Uses Android's official `MediaStore` API — no `MANAGE_EXTERNAL_STORAGE` permission.
- **Verifiable Releases & Security Policy:** Every release is built transparently in GitHub Actions with SHA-256 checksums and Sigstore build provenance attestations. See [SECURITY.md](SECURITY.md) for verification commands and vulnerability disclosure.

| Permission | Why Koi Needs It |
| :--- | :--- |
| `INTERNET` | Download media streams and optional in-app `yt-dlp` updates directly on-device. |
| `ACCESS_NETWORK_STATE` | Enforce your **Wi-Fi Only** preference before starting downloads. |
| `POST_NOTIFICATIONS` | Show live download progress and completion Open/Share actions (Android 13+). |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC` | Keep active downloads alive in the background without Android killing them (with Android 15 `onTimeout()` safety). |

---

## Frequently Asked Questions

<details>
<summary><strong>Is Koi free and open-source?</strong></summary>

Yes. Koi is 100% free, open-source, and ad-free. You can inspect the entire Kotlin/Compose codebase in this repository or build the APK yourself from source.
</details>

<details>
<summary><strong>Which APK file should I download from GitHub Releases?</strong></summary>

Download **`koi-v4.1.0-arm64-v8a.apk`** (the `arm64-v8a` build from the latest release) for virtually any Android phone released in the last 7+ years. Use `armeabi-v7a` only for older 32-bit devices, or `x86_64` for Android emulators.
</details>

<details>
<summary><strong>Why does a link fail to download on a specific site?</strong></summary>

Social platforms frequently update their web endpoints. Open **Settings → Engine & maintenance → Update yt-dlp Engine** to pull the latest `yt-dlp` extractors directly inside Koi without waiting for a new app release. Instagram Stories and Highlights require optional local `cookies.txt` (via **Settings → Use local cookies.txt**); private accounts and login-walled posts without cookies are not supported.
</details>

<details>
<summary><strong>Can Koi download audio-only MP3 or M4A files?</strong></summary>

Yes. After pasting or sharing a link, switch to the **AUDIO** tab in the Format Picker Bottom Sheet and choose either **M4A (Original)** or **MP3 (320 kbps)** with optional embedded cover art. Files are saved to `Music/Koi`.
</details>

<details>
<summary><strong>Does Koi send my pasted URLs to any third-party server?</strong></summary>

No. All extraction and downloading runs locally on your Android device via embedded `yt-dlp` and `FFmpeg`.
</details>

---

## Contributing

Contributions, bug reports, and pull requests are welcome!
1. Fork the repository and create a feature branch (`git checkout -b feat/my-feature`).
2. Run `./gradlew test` to make sure unit tests pass.
3. Open a Pull Request describing your changes.

## Disclaimer

Koi is an independent open-source utility and is not affiliated with, endorsed by, or connected to YouTube, Google, Meta (Instagram/Threads/Facebook), TikTok, X, Reddit, Pinterest, or any other platform. Please respect content creators' intellectual property, copyright laws, and platform terms of service, and only save media you have permission to use.
