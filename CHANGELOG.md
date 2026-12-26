# Changelog

All notable changes to **Clear Mind Focus** are documented in this file.

## [2.1.0] - 2026-12-27

### Added
- **Continuous Session Pacing & Re-Lock**: `UsageMonitorService` now re-evaluates the active foreground app continuously (every 2.5s) and enforces ScreenZen-style paced sessions (`sessionAllowanceMinutes` → mandatory `sessionCooldownMinutes` rest lock).
- **Urge & Trigger Analytics**: `BlockOverlayActivity` persists selected intent tags (`Urgent message`, `Study / Work`, `Habit / Boredom`, `Walked Away`) to Room DB; Insights displays trigger breakdown and peak temptation hour.
- **Cognitive Unlock Friction**: Optional Math Puzzle or exact Typing Code gate before granting 3-minute breaks.
- **Delayed Rule Cooldown & Offline Accountability Partner PIN**: Anti-impulse pending cooldown queue (`5m / 15m / 60m`) plus salted SHA-256 Partner PIN.
- **Opt-In Local DNS Shield (`RegainDnsVpnService`)**: On-device DNS-only `VpnService` (`10.111.222.2:53` returning `NXDOMAIN`) enforcing adult, custom, and category filters without Accessibility Service or HTTPS inspection.
- **DIY Physical NFC / Printable QR / Barcode Lock**: Pair cheap NTAG215 stickers, household barcodes, or printed offline QR keys (ZXing core + NFC foreground dispatch) with a 2/month emergency failsafe.
- **Step-Walk Unlock**: Optional `Sensor.TYPE_STEP_DETECTOR` walking requirement to unlock guarded apps.
- **Quick Settings Tile & Launcher App Shortcuts**: 1-tap `RegainQuickSettingsTile` (`TileService`) and 4 long-press app shortcuts (`25m Pomodoro`, `45m Focus`, `Focus Home`, `Blocks`).
- **Morning Briefing & Weekly Wrap Digest**: Local non-exact `AlarmManager` notifications + offline **Weekly Focus Wrap PNG** share card generator.
- **Auto-DND & Active Call Guard**: Automatic Do Not Disturb during focus (restored on pause/stop) and call-mode overlay suppression.
- **Minimalist Focus Home**: Calm essential-apps view with live clock, Focus Score, and active session timer.
- **Smart Routine Presets**: 1-tap *Morning Shield*, *Exam Sprint*, *Deep Work Pod*, and *Dopamine Detox* bundles.
- **Focus World Sanctuary**: Compassionate companion growth engine powered by completed sessions and streaks (no dying trees).
- **Burnout Guard & Adaptive Goals**: Detects heavy daily overwork and suggests realistic goal adjustments.
- **Shareable Focus Ruleset Packs**: Export/import rulesets via JSON or offline scannable QR codes.
- **2 Additional Home Screen Widgets**: `RegainQuickStartWidget` and `RegainHeatmapWidget`.
- **Wi-Fi SSID Auto-Schedules**: Optional context-based schedule activation (`ScheduleEntity.wifiSsid`).
- **Room Database Migration `v2 → v3`**: Adds `sessionAllowanceMinutes`, `sessionCooldownMinutes`, `wifiSsid`, and `intentTag` columns cleanly without data loss.

### Changed
- Added `INTERNET` and `ACCESS_NETWORK_STATE` permissions **strictly** for forwarding allowed UDP port-53 DNS lookups when the opt-in Local DNS Shield VPN is enabled.
- Disclosed exact permission usage clearly in the in-app Privacy card and README.

## [2.0.0] - 2026-12-26

### Added
- Native Kotlin + Jetpack Compose + Material 3 focus timer, Pomodoro/Stopwatch engine, 12 procedural stereo soundscapes, 8 studio themes, Focus Score (0–100), Streak Freeze safeguards, Target Exam Countdown, Productive/Distracting/Neutral app tagging, escalating Mindful Pause delays, Notification Shield & Digest Vault, Device Admin uninstall guard, Room DB v2 (`MIGRATION_1_2`), CSV/JSON export & import, and local Focus Rooms/Leagues/Friends/Challenges.

### Removed
- Removed Accessibility Service (`RegainAccessibilityService`), `QUERY_ALL_PACKAGES`, `HIDE_OVERLAY_WINDOWS`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, and Android cloud auto-backup in favor of a zero-Accessibility architecture.
