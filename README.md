<div align="center">

# Clear Mind Focus

**Privacy-first, offline-first Android focus timer, study companion, and app/DNS blocker.**<br>
Zero Accessibility Service · Zero `QUERY_ALL_PACKAGES` · Zero Analytics · Zero Subscriptions

Created & developed by **[Mrinall Samal](https://github.com/MrinallSamal-byte)**

[![Android CI](https://github.com/MrinallSamal-byte/Clear-Mind-Focus/actions/workflows/android-ci.yml/badge.svg)](https://github.com/MrinallSamal-byte/Clear-Mind-Focus/actions/workflows/android-ci.yml)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-0D5C40?logo=android&logoColor=white)](#build)
[![Kotlin 2.2](https://img.shields.io/badge/Kotlin-2.2-211E1E?logo=kotlin&logoColor=white)](#how-it-works)
[![Room DB v3](https://img.shields.io/badge/Room%20DB-v3-2A2825)](#how-it-works)
[![Privacy: on device](https://img.shields.io/badge/privacy-on%20device-034F46)](#privacy)
[![License: MIT](https://img.shields.io/badge/license-MIT-F0AE39)](LICENSE)

[See it](#see-it-in-action) · [Features](#features) · [Quick start](#quick-start) · [Build](#building-from-source) · [Privacy](#privacy) · [Troubleshooting](#troubleshooting) · [Contributing](#contributing)

<br/>

<img src="docs/screenshots/focus-timer.png" width="250" alt="Focus timer screen with radial chronometer, Focus Score, streak, and quick dock" />&nbsp;&nbsp;
<img src="docs/screenshots/block-shield.png" width="250" alt="Strict lock block shield blocking YouTube without Accessibility Service" />

</div>

## Why Clear Mind Focus

Most screen-time blockers on Google Play and the App Store fall into two traps: **$60–$100/year subscriptions**, or invasive **Accessibility Service** permissions that can read every screen and keystroke.

* **No Accessibility Service.** Blocking runs on `UsageStatsManager` + `SYSTEM_ALERT_WINDOW` — zero screen-text scraping.
* **System-wide domain blocking without a cloud proxy.** Optional local DNS-only `VpnService` (`NXDOMAIN`), zero HTTPS interception.
* **Real behavioral friction, not just harsh walls.** Escalating mindful pauses, math/typing gates, paced sessions, step-walk unlock, and DIY NFC/QR keys.
* **Private by default.** Offline-first Room DB, no accounts, no ads, no analytics, `allowBackup="false"`.

## Contents

- [See it in action](#see-it-in-action)
- [Features](#features)
- [Compared with store blockers](#compared-with-store-blockers)
- [Quick start](#quick-start)
- [Building from source](#building-from-source)
- [Privacy](#privacy)
- [Troubleshooting](#troubleshooting)
- [How it works](#how-it-works)
- [Project status](#project-status)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [Author and license](#author-and-license)

## See it in action

| Focus Chronometer & Quick Dock | Strict Block Shield (Zero Accessibility) |
| :---: | :---: |
| <img src="docs/screenshots/focus-timer.png" width="240" alt="Focus timer" /> | <img src="docs/screenshots/block-shield.png" width="240" alt="YouTube block shield" /> |
| <sub>Radial ring-of-dots timer, Focus Score, streak pill, protection switcher, and frosted dock.</sub> | <sub>Live lock on YouTube via Usage Access + Overlay only — Accessibility completely disabled.</sub> |

## Features

| | |
| --- | --- |
| **Focus timer** | Countdown, customizable Pomodoro, and Stopwatch with laps; Doze-safe `elapsedRealtime()` engine & Android 16 rich ongoing notification |
| **Continuous app guard** | Re-checks the foreground app every 2.5s — catches expired temp breaks, newly started schedules, bedtime, daily caps & **paced sessions** (*allow Xm → rest Ym*) |
| **Local DNS Shield** | Opt-in on-device DNS-only `VpnService` (`10.111.222.2:53` → `NXDOMAIN`) for adult (free), custom, and 5 category filters, plus safe search on Google, Bing and DuckDuckGo while it runs |
| **Friction gates** | Escalating Mindful Pause + optional **Math Puzzle**, **Exact Typing Code**, or **Step-Walk Unlock** (`TYPE_STEP_DETECTOR`) |
| **DIY physical key** | Pair any NTAG215 NFC sticker, household barcode, or printable offline QR code (ZXing) — 2/month emergency failsafe |
| **Anti-impulse controls** | Delayed rule-weakening **Cooldown Queue** (`5m / 15m / 60m`), salted SHA-256 **Accountability Partner PIN**, and Device Admin uninstall guard |
| **Smart routines & context** | 1-tap *Morning Shield*, *Exam Sprint*, *Deep Work Pod* & *Dopamine Detox*; midnight-wrap Bedtime & optional Wi-Fi SSID auto-schedules |
| **Auto-DND & Call guard** | Automatically enables Do Not Disturb during focus (restored on exit) and pauses blocking overlays during phone calls |
| **12 stereo soundscapes** | Real-time procedural `AudioTrack` synthesis (White/Brown/Pink noise, Rain, Waves, Fireplace, Lo-fi, 40Hz/10Hz binaural beats — zero bundled MP3s) |
| **Calm surfaces** | 8 Studio themes (incl. OLED *Minimal Zen* & *Paper Sepia*), **Minimalist Focus Home**, Zen mode, Floating Bubble & Grayscale tint |
| **Urge & focus analytics** | Persisted trigger breakdown (`Habit / Boredom`, `Urgent message`, `Study / Work`, `Walked Away`), peak hour, Focus Score (0–100), heatmaps & 15 milestones |
| **Focus World & Burnout Guard** | Compassionate companion growth (no dying trees) + adaptive goal suggestions after heavy days or missed streaks |
| **Shortcuts, tiles & widgets** | Pull-down **Quick Settings Tile**, 4 launcher shortcuts, Morning Briefing & Weekly Wrap notifications, plus **4 Home Screen Widgets** |
| **Offline sharing & backup** | Weekly Focus Wrap PNG card (`FileProvider`), shareable Ruleset Packs (JSON + QR), formula-safe CSV export & atomic JSON backup/restore |
| **Notification Shield** | Optional Digest Vault that silences distracting pings while exempting calls, alarms, banking/UPI apps & OTP/2FA messages |

## Compared with store blockers

| Capability | Typical Paid Blocker | Clear Mind Focus |
| :--- | :---: | :---: |
| Accessibility Service required | Often **Yes** | **No** (Usage Access + Overlay) |
| Website / adult blocking | Cloud proxy or Accessibility | **Local DNS-only `VpnService`** |
| Paced sessions (*allow 10m → rest 5m*) | Paid tier | **Built-in** |
| Physical NFC / QR / Barcode lock | $59 hardware puck | **DIY** (any tag, barcode, or QR) |
| Urge / trigger analytics & peak hour | Paywalled | **Built-in** (local Room DB) |
| Accounts, ads, analytics, telemetry | Common | **Zero** |

## Quick start

1. Install the app and complete the 5-step onboarding (pick your goal preset, daily balance, and distracting apps).
2. Grant the two core permissions in **Profile → Permissions Center**:
   - **Usage Access** — screen-time stats & zero-Accessibility foreground app blocking.
   - **Display Over Other Apps** — Block Shield overlay, floating timer bubble & grayscale dim tint.
3. Optional upgrades whenever you want them:
   - **Blocks → Websites → Local DNS Shield:** approve Android's local VPN dialog for domain/adult blocking.
   - **Blocks → Shield:** turn on Cognitive Friction, Step-Walk Unlock, DIY NFC/QR Physical Key, Delayed Cooldown, Auto-DND, or Partner PIN.
   - Add the **Regain Focus** Quick Settings tile and any of the 4 Home Screen widgets.

## Building from source

Requires **Android SDK API 36** (`minSdk = 26`, `targetSdk = 36`). Gradle auto-provisions **JDK 17** via the Foojay toolchain resolver.

```bash
git clone https://github.com/MrinallSamal-byte/Clear-Mind-Focus.git
cd Clear-Mind-Focus
./gradlew testDebugUnitTest assembleDebug lintDebug --no-daemon
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Lint report: `app/build/reports/lint-results-debug.html`

<details>
<summary><b>Install over ADB (USB or Wireless Debugging)</b></summary>

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
</details>

## Privacy

All focus history, urge logs, schedules, rules, and muted notification digests stay on your phone with `allowBackup="false"`, `usesCleartextTraffic="false"`, zero accounts, and zero telemetry. `INTERNET` is declared **strictly** so the opt-in Local DNS Shield VPN can forward allowed UDP port-53 lookups (`10.111.222.2/32` only; zero HTTP traffic, zero TLS interception).

Full permission matrix and threat model: [docs/PRIVACY.md](docs/PRIVACY.md) · [SECURITY.md](SECURITY.md).

## Troubleshooting

<details>
<summary><b>App blocking stops in the background</b></summary>

OEM battery managers (Vivo, Xiaomi, Samsung, Oppo) kill background services aggressively. Open **Profile → Unrestricted Battery** and set the app to *Don't optimize / Allow background*.
</details>

<details>
<summary><b>Local DNS Shield disconnects another VPN</b></summary>

Android allows only one active `VpnService` at a time. Disable your other VPN while using Local DNS Shield, or rely on full-app browser caps instead.
</details>

<details>
<summary><b>Wi-Fi SSID stays blank</b></summary>

Android requires **Fine Location** permission to expose the connected Wi-Fi SSID to apps. Grant it in **Profile → Permissions Center**.
</details>

<details>
<summary><b>Step-Walk Unlock does not count steps</b></summary>

Grant **Physical Activity** permission in Profile and confirm your phone has a hardware `TYPE_STEP_DETECTOR` sensor.
</details>

<details>
<summary><b>Where is the Accessibility permission?</b></summary>

Removed by design. Full-app blocking uses Usage Access + Overlay, and domain blocking uses the opt-in Local DNS VPN. Because Accessibility is intentionally absent, the app cannot see inside other apps: it blocks whole apps and whole domains, not single feeds such as Reels or Shorts, single YouTube videos, or single pages in a browser.
</details>

<details>
<summary><b>Gradle fails with "no javac" on Linux</b></summary>

Your default `JAVA_HOME` is a JRE without `javac`. Install a JDK or leave the Foojay toolchain resolver enabled in `settings.gradle.kts`.
</details>

## How it works

Single-module Kotlin + Jetpack Compose app (Material 3 BOM `2026.03.00`, Room `2.7.2` + KSP2, `kotlinx.serialization-json` `1.9.0`, ZXing Core `3.5.3`) with pure unit-tested engines and zero DI framework overhead. Full diagram and module layout: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Project status

Active development (`v2.1.0`). Continuous Integration runs unit tests, `assembleDebug`, and `lintDebug` on every push and pull request. Core zero-Accessibility Usage Access app blocking and the Focus UI were verified live on a physical Android device (**Vivo I2302**, Wireless ADB); the newer `v2.1.0` opt-in hardware/OS integrations (**Local DNS VPN forwarding on cellular/Wi-Fi, physical NFC tag tap, camera QR/barcode capture, Step-Walk sensor, Wi-Fi SSID triggers, and Auto-DND restoration**) should still be tested across additional devices and Android versions.

## Roadmap

- [ ] Rename `applicationId` from `com.regain.clone` to a dedicated public package ID before F-Droid / Play Store release
- [ ] Optional encrypted cloud sync adapter implementing `SocialSyncBackend`
- [ ] Live CameraX QR/barcode scanner preview
- [ ] Material You dynamic color palette option

## Contributing

Bug reports and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) and [CHANGELOG.md](CHANGELOG.md), then run:

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug --no-daemon
```

[Report a bug or request a feature](https://github.com/MrinallSamal-byte/Clear-Mind-Focus/issues).

## Author and license

Created by **[Mrinall Samal](https://github.com/MrinallSamal-byte)** ([samalmrinall9@gmail.com](mailto:samalmrinall9@gmail.com)).  
[MIT License](LICENSE) © 2026 Mrinall Samal. See [ThirdPartyNotices.md](ThirdPartyNotices.md).
