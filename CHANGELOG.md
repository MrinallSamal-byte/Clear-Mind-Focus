# Changelog

All notable changes to **Clear Mind Focus** are documented in this file.

## [Unreleased]

### Fixed
- **Safe search now applies.** While website blocking is on, the Local DNS Shield answers Google, Bing and DuckDuckGo with their filtered hosts. The switch is on by default, so existing users of website blocking get filtered results after updating.

### Removed
- **Short-video modes, the schedule option "Lock Reels & Shorts", and YouTube Study Mode.** They were saved but never applied, because the app cannot see inside other apps without an Accessibility Service. Saved values and old backups still load. The "Reel Slayer" badge is gone with them.
- **Other switches that did nothing:** block uninstall, block force stop in Settings, block split screen, the bedtime grayscale suggestion and the schedule location label. Uninstall protection itself is unchanged and lives under Profile, Permissions.

### Changed
- **Blocking screens in plain words.** The app limit box shows four main choices with the rest under "More options"; Strict is four rows; schedules now let you pick which app group they block; the "is blocking working" panel appears only when blocking has stopped.

## [2.1.1] - 2026-12-27

### Fixed
- **Physical Key & QR safety (`BUG-01`, `BUG-02`, `BUG-16`)**: Split camera barcode launcher into dedicated pair vs unlock callbacks so wrong scans never overwrite the paired key; gated replacement/unpairing; added print-confirm preview before pairing generated QR tokens.
- **Strict Lock & Partner PIN enforcement (`BUG-02`, `BUG-03`)**: Kept `isStrictLockedNow()` active independently of the Free/Pro test toggle, blocked switching to Free while locked, and wired `PartnerPinConfirmDialog` across weakening actions.
- **Cooldown queue & rule integrity (`BUG-04`, `BUG-05`, `BUG-06`)**: Stored full serialized `AppRuleEntity` in `PendingRuleChange.payloadJson`, expanded weakening checks to all restriction fields, guarded lowering cooldowns, added UTF-8 byte-size validation, sanitized ruleset/backup imports, and preserved active PIN/key/cooldown/strict rules on restore.
- **DNS VPN & UsageMonitor reliability (`BUG-07`, `BUG-08`, `BUG-09`, `BUG-13`)**: Called `startForeground()` before `builder.establish()`, truncated NXDOMAIN responses past the question section, capped DNS UDP responses to MTU 1500, bounded concurrent DNS forwarding, pruned `lastLoggedDomain`, cleared `dnsVpnEnabled` on revoke/failure, skipped tracking/overlays while screen is off/locked, fixed duplicate `ACTIVITY_RESUMED` counting, and re-triggered `MINDFUL_PAUSE` once after temp-break expiry.
- **Timer, Auto-DND, Step-Unlock & Digests (`BUG-10`, `BUG-11`, `BUG-12`, `BUG-14`, `BUG-15`, `BUG-17`, `BUG-18`)**: Persisted `savedDndFilter` to survive process death and restore during auto-started breaks; prevented `startSession()` from resetting elapsed time; gated `Step-Walk Unlock` permission with a 10s fallback delay; added `DigestReceiver.syncSchedules()` cancellation + `catch` blocks; guarded `startQuickFocus()` against overwriting saved durations or paused sessions; expanded *Dopamine Detox* preset to installed social/streaming apps; updated onboarding privacy disclosure; declared `POST_PROMOTED_NOTIFICATIONS` gated behind `canPostPromotedNotifications()`.
- **Stability & UI polish**: `SettingsStore` synchronization, `UsageStatsRepository.iconCache` locking, `QrCodeUtil` downsampling & safe sharing, off-Main-thread Weekly Wrap card rendering, `IntentCompat.getParcelableExtra` for NFC, monthly rollover display for emergency bypasses, and `FocusHomeScreen` copy alignment.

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
