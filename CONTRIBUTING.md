# Contributing to Clear Mind Focus

Thank you for helping build a calmer, privacy-first open-source Android focus tool!

## Core Ground Rules

Before opening a pull request, please keep these invariants intact:

1. **No Accessibility Service** — do not re-introduce `BIND_ACCESSIBILITY_SERVICE` or screen-text scraping.
2. **No telemetry, ads, or remote backends** — features must remain offline-first. Any network access must be explicitly opt-in and scoped (like the local DNS-only `VpnService`).
3. **Explicit Room migrations** — whenever changing `@Entity` schemas, bump `RegainDatabase.version`, add a `Migration`, and commit the exported schema JSON under `app/schemas/`.
4. **Honesty over fake toggles** — clearly document OS limitations in the UI and README.

## Local Setup

- **Android SDK**: API 36 (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`)
- **JDK**: Gradle automatically provisions JDK 17 via the Foojay toolchain resolver.

### Run Checks

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug --no-daemon
```

Please make sure:
- All unit tests pass (`testDebugUnitTest`).
- Android Lint reports **0 errors** (`lintDebug`).
- New business logic in `data/engine/`, `security/`, or `util/` includes JUnit tests under `app/src/test/`.

## Pull Request Workflow

1. Fork the repository and create a feature branch from `main`.
2. Keep commits focused and descriptive.
3. Describe the problem, approach, permissions affected (if any), and test results in your PR description.
4. For UI changes, attach before/after screenshots when possible.
