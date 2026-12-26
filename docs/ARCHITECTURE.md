# Architecture

Clear Mind Focus is a single-module native Android app built with **Kotlin, Jetpack Compose (Material 3), Coroutines/Flow, and Room DB v3** using straightforward MVVM without heavy DI frameworks.

## Data Flow

```mermaid
flowchart LR
    UI["Compose UI (Focus, Blocks, Insights, Rooms, Profile, Focus Home)"]
    VM["RegainViewModel (StateFlow)"]
    REPO["Repositories (Regain, UsageStats, Social)"]
    DB["Room DB v3 (14 Entities)"]
    ENG["Pure Kotlin Engines (Blocking, Stats, Cognitive, Presets, World, Burnout)"]
    SVC["UsageMonitorService (UsageStatsManager, 2.5s re-check)"]
    VPN["RegainDnsVpnService (Opt-in DNS-only loopback)"]
    TMR["FocusTimerService + FocusAudioEngine + Auto-DND"]
    SEC["PinSecurity (Salted SHA-256) + QrCodeUtil (ZXing)"]

    UI --> VM --> REPO --> DB
    VM --> ENG
    SVC --> ENG
    SVC --> REPO
    VPN --> ENG
    TMR --> REPO
    VM --> SEC
```

## Components

| Layer | Path | Responsibility |
| :--- | :--- | :--- |
| **Database** | `data/db/` | Room v3 (`14` entities), DAOs, explicit `MIGRATION_1_2` & `MIGRATION_2_3`, exported schemas in `app/schemas/`. |
| **Engines** | `data/engine/` | Pure, unit-tested Kotlin logic: `BlockingEngine`, `StatsCalculator`, `CognitiveChallengeEngine`, `RoutinePresets`, `FocusWorldEngine`, `BurnoutGuardEngine`. |
| **Security** | `security/PinSecurity.kt` | 16-byte random salt + SHA-256 hashing + constant-time `MessageDigest.isEqual` for Partner PINs and Physical NFC/QR key hashes. |
| **App Guard** | `service/UsageMonitorService.kt` | Zero-Accessibility foreground monitor polling `UsageStatsManager.queryEvents()` every 700ms and continuously re-checking the active app every 2.5s (enforces Paced Sessions, expired temp breaks, newly started schedules, bedtime, daily caps, Wi-Fi SSID schedules, and call-mode suppression). |
| **Local DNS VPN** | `service/RegainDnsVpnService.kt` | Opt-in DNS-only tunnel (`10.111.222.2/32`). Blocked domains return RFC 1035 `NXDOMAIN`; allowed UDP port-53 lookups forward via `protect()`ed `DatagramSocket` to active network IPv4 DNS servers (fallback `1.1.1.1`). Zero HTTP/HTTPS traffic enters the tunnel. |
| **Focus Timer** | `service/FocusTimerService.kt` | Monotonic `SystemClock.elapsedRealtime()` countdown (Doze-safe), procedural stereo `FocusAudioEngine` (`AudioTrack`), Auto-DND with saved filter restoration, Android 16 progress-centric notifications, Quick Settings Tile sync. |
| **Notifications** | `service/RegainNotificationListenerService.kt` | Optional Notification Shield & Digest Vault exempting calls, alarms, group summaries, secret-visibility notifications, authenticator/banking/UPI apps, and OTP/2FA patterns. |
| **Widgets & Shortcuts** | `widget/`, `res/xml/shortcuts.xml` | 4 AppWidgets (Streak, Stats, Quick Start, Bitmap Heatmap) + 4 launcher app shortcuts + `RegainQuickSettingsTile` + non-exact `AlarmManager` `DigestReceiver`. |
| **Utilities** | `util/` | `ExportImportUtil` (CSV formula neutralization, 2 MB JSON cap), `QrCodeUtil` (offline ZXing encode/decode + `FileProvider`), `ShareCardGenerator` (`Canvas` PNG Weekly Focus Wrap). |
