# Privacy

Clear Mind Focus is built so your focus history, habits, and block rules belong solely to you.

## What Stays on Your Device

- All focus sessions, tasks, urge/trigger tags, schedules, app limits, blocklists, and muted notification digests live strictly in local app-private storage (Room DB + SharedPreferences).
- `android:allowBackup="false"` and `android:usesCleartextTraffic="false"` prevent cloud auto-backup and cleartext HTTP traffic.
- There are **no user accounts**, **no analytics**, **no crash reporters**, **no ads**, and **no cloud sync servers**.

## What Never Leaves Your Device

- **No Accessibility Service** — Clear Mind Focus never requests `BIND_ACCESSIBILITY_SERVICE` and never reads screen text, messages, passwords, or UI hierarchies of other apps.
- **No `QUERY_ALL_PACKAGES`** — package discovery uses a scoped `<queries>` launcher intent only.
- **Plaintext PINs / Physical Keys** — Accountability Partner PINs and Physical NFC/QR key values are hashed immediately with a 16-byte random salt using **PBKDF2WithHmacSHA256** (120,000 iterations) and never stored in plaintext.

## Why `INTERNET` Is Declared

`android.permission.INTERNET` and `ACCESS_NETWORK_STATE` exist **solely** for the opt-in **Local DNS Shield (`RegainDnsVpnService`)**:
- When **off** (default), the app performs zero network I/O.
- When **enabled** by you and approved in Android's VPN prompt, only DNS packets destined for `10.111.222.2:53` route through the tunnel.
- Blocked domains receive an immediate local `NXDOMAIN` reply.
- Allowed UDP port-53 DNS lookups are forwarded via a `protect()`ed socket to your active network's DNS server (fallback `1.1.1.1`). HTTP/HTTPS traffic never enters the app and TLS is never inspected.

## Notification Vault Safety

When you opt in to Notification Listener access, calls, alarms, group summaries, secret-visibility notifications, authenticator/banking/UPI apps, and OTP/2FA messages are automatically exempted and never silenced or archived.
