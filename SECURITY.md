# Security Policy

## Privacy & Permission Principles

Clear Mind Focus is designed to stay strictly local and minimize privileged Android permissions:

- **No Accessibility Service** — the app never requests `BIND_ACCESSIBILITY_SERVICE` and never reads arbitrary screen text or UI trees.
- **No `QUERY_ALL_PACKAGES`** — package visibility uses a scoped `<queries>` intent for launcher apps only.
- **No cloud servers, accounts, analytics, or ads** — `allowBackup="false"` and `usesCleartextTraffic="false"` are enforced in the manifest.
- **Local DNS VPN scope (`INTERNET`)** — `android.permission.INTERNET` is declared strictly so the opt-in `RegainDnsVpnService` can forward *allowed* UDP port-53 DNS queries through a `protect()`ed socket to the active network's DNS server. Only `10.111.222.2/32` is routed through the tunnel; HTTP/HTTPS traffic never enters the app and TLS is never intercepted.
- **Credential hashing** — Accountability Partner PINs and Physical NFC/QR key tokens are hashed with a 16-byte random salt using **PBKDF2WithHmacSHA256** (120,000 iterations, `PinSecurity`, backward-compatible with legacy salted SHA-256 hashes) and verified using constant-time comparison (`MessageDigest.isEqual`). Plaintext secrets are never persisted.
- **Hardened exports & imports** — CSV exports neutralize formula-injection prefixes (`=`, `+`, `-`, `@`, `\t`, `\r`); JSON imports enforce a 2 MB size cap and transactional Room updates that never downgrade an active Strict Lock.
- **Overlay safety** — `BlockOverlayActivity` sets `filterTouchesWhenObscured = true` to mitigate tapjacking.
- **Notification safety** — `RegainNotificationListenerService` exempts calls, alarms, group summaries, secret-visibility notifications, authenticator/banking/UPI packages, and OTP/2FA messages.

## Reporting a Vulnerability

If you discover a security or privacy issue, please **do not** open a public issue with exploit details.

Instead, report it privately via GitHub Security Advisories on this repository (**Security → Advisories → Report a vulnerability**) with:
1. Affected Android version and device model
2. Steps to reproduce
3. Impact assessment and any suggested fix

We aim to acknowledge reports within 72 hours.
