# SPEC-004: Android Modernization & Deprecation Cleanup

- **Status**: `shipped`
- **Target Project**: `.`
- **Owner / Requester**: `toaster42`
- **Created**: `2026-12-25`
- **Track**: feature

## 1. Problem Statement

Current `:app:compileDebugKotlin` and Gradle configuration runs succeed on `main` (`v0.1.1`), but emit 17 recurring deprecation warnings and a Dokka configuration warning:

1. **`NetworkStreamManager.kt:646`**: Uses deprecated `WifiManager.connectionInfo` and `WifiInfo.ipAddress`.
2. **`Theme.kt:73-74`**: Uses deprecated `window.statusBarColor` and `window.navigationBarColor` (and calls `WindowCompat.setDecorFitsSystemWindows(it, false)` redundantly even though `MainActivity.kt:66` already calls `enableEdgeToEdge()`).
3. **Compose Material Icons (`AutoMirrored`)**: Four screens use deprecated `Icons.Filled.*` directional/mirrored icons instead of `Icons.AutoMirrored.Filled.*`:
   - `KeyboardScreen.kt:139, 158, 161, 164` (`Send`, `VolumeMute`, `VolumeDown`, `VolumeUp`)
   - `MacrosScreen.kt:293, 591, 592` (`Send`, `Undo`, `Redo`)
   - `SettingsScreen.kt:258, 305, 532, 885` (`Login`, `Logout`, `ShowChart`, `KeyboardArrowRight`)
   - `VirtualPreviewScreen.kt:218` (`ListAlt`)
4. **Dokka 2.1.0 Gradle warning**: `class org.jetbrains.dokka.gradle.adapters.AndroidExtensionWrapper could not get Android Extension for project :app` appears during Gradle configuration.

Cleaning these up keeps GlidePad aligned with API 36 / AGP 9 / Material 3 best practices and removes warning noise ahead of `v0.2.0` feature work.

## 2. Target Users & Context

GlidePad Android / ChromeOS users (minSdk 24, targetSdk 36) and developers compiling/maintaining the Kotlin codebase. Must preserve all `P-04` edge-to-edge window measurement and IME gating invariants documented in `AGENTS.md`.

## 3. Scope

### In Scope
- Replace deprecated `WifiManager.connectionInfo.ipAddress` in `NetworkStreamManager.getDeviceLocalIp()` with `ConnectivityManager` + `LinkProperties` IPv4 lookup (filtering for non-loopback `Inet4Address` on active Wi-Fi/network transport, preserving existing fallback strings `"Wi-Fi not connected"` / `"Unknown"` and unit testability).
- Remove deprecated `window.statusBarColor`, `window.navigationBarColor`, and redundant `WindowCompat.setDecorFitsSystemWindows(it, false)` from `Theme.kt`; configure dark system bar styling explicitly via `enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(...), navigationBarStyle = SystemBarStyle.dark(...))` in `MainActivity.kt` while keeping `P-04` `BoxWithConstraints` / `safeDrawing` / IME invariants untouched.
- Migrate all 12 deprecated `Icons.Filled.*` references across `KeyboardScreen.kt`, `MacrosScreen.kt`, `SettingsScreen.kt`, and `VirtualPreviewScreen.kt` to `Icons.AutoMirrored.Filled.*` (and update imports cleanly).
- Verify whether the Dokka `AndroidExtensionWrapper` warning can be fixed cleanly via plugin/extension configuration; fix it if supported without upgrading AGP or breaking `dokkaGenerateHtml`, otherwise document the exact upstream limitation in `docs/ARCHITECTURE.md` or `app/build.gradle.kts` comment and verify `dokkaGenerateHtml` succeeds.
- Add or update focused unit tests covering `NetworkStreamManager.getDeviceLocalIp()` (or a small pure helper for selecting the IPv4 address from `LinkProperties` / `List<InetAddress>`).

### Public Docs & Project Page Impact
- Affected public docs: `None — internal modernization only` (unless the Dokka warning requires a brief note in `docs/ARCHITECTURE.md` or `app/build.gradle.kts`).

### Roadmap Alignment Check
- **Roadmap File**: `factory/knowledge/ROADMAP.md`
- **Matches Existing Roadmap Item?**: `Yes` (`Now` #1: `SPEC-004 — Android Modernization & Deprecation Cleanup`)
- **Classification**: `roadmap_feature`
- **Roadmap Spec Number Adjustment**: `None`

### Non-Goals (Explicitly Out of Scope)
- Changing `app/build.gradle.kts` `versionCode` / `versionName`, AGP version, Kotlin version, or KSP version.
- Moving or modifying `WindowInsets.safeDrawing` / `WindowInsets.ime` layout measurement logic in `MainActivity.kt` (`P-04`).
- Modifying Python receiver scripts or wire protocol schemas.
- Redesigning UI layouts, colors, or icon semantics beyond direct `Icons.AutoMirrored.Filled.*` migration.

## 4. Functional Requirements & User Stories

1. As a GlidePad user on Android 12–16 / ChromeOS, I want the app to report my device's local IPv4 address using modern `ConnectivityManager` / `LinkProperties` APIs so it remains reliable across OS releases without deprecated `WifiManager` APIs.
2. As a GlidePad user, I want dark status and navigation bars configured via modern `enableEdgeToEdge(SystemBarStyle.dark(...))` with zero regressions to ChromeOS Float mode or portrait IME behavior.
3. As a contributor, I want `:app:compileDebugKotlin` to complete with **zero** deprecation warnings across all Kotlin source files.

## 5. Acceptance Criteria (Testable)

Every criterion must map to at least one automated test or deterministic verification check during QA:

- **AC-1**: `NetworkStreamManager.getDeviceLocalIp()` no longer references `WifiManager.connectionInfo` or `WifiInfo.ipAddress`; it resolves the active non-loopback IPv4 address via `ConnectivityManager` / `LinkProperties` (with unit tests covering IPv4 selection, IPv6-only/loopback filtering, and disconnected fallback returning `"Wi-Fi not connected"`).
- **AC-2**: `Theme.kt` no longer sets `window.statusBarColor`, `window.navigationBarColor`, or redundant `WindowCompat.setDecorFitsSystemWindows(it, false)`; `MainActivity.kt` configures `enableEdgeToEdge` with dark `SystemBarStyle` while preserving `P-04` un-padded `BoxWithConstraints` measurement and IME visibility gating (all existing layout/UI tests pass).
- **AC-3**: All 12 deprecated `Icons.Filled.*` usages across `KeyboardScreen.kt`, `MacrosScreen.kt`, `SettingsScreen.kt`, and `VirtualPreviewScreen.kt` are migrated to `Icons.AutoMirrored.Filled.*` with clean imports.
- **AC-4**: `:app:compileDebugKotlin` finishes with **zero** `w:` Kotlin deprecation warnings.
- **AC-5**: The Dokka `AndroidExtensionWrapper` warning is either resolved cleanly or explicitly documented as an upstream Dokka 2.1 / AGP 9 limitation with `.\gradlew.bat --no-daemon dokkaGenerateHtml` verified exiting `0` (or its exact blocker reported before completion).
- **AC-6**: All stack verification commands exit `0`: `.\gradlew.bat --no-daemon :app:assembleDebug :app:testDebugUnitTest` and root Python AST syntax check (`*.py`).

## 6. Security, Privacy & Operational Requirements

- Keep `ACCESS_NETWORK_STATE` permission requirement verified in `AndroidManifest.xml` before calling `ConnectivityManager.activeNetwork` / `getLinkProperties(...)` (do not add broad or unnecessary permissions).
- Handle `SecurityException` / null `ConnectivityManager` / null `LinkProperties` gracefully, returning `"Wi-Fi not connected"` or `"Unknown"` as before.
- Preserve `AGENTS.md` `P-04` invariants verbatim.

## 7. Open Questions & Decisions

- [x] **Fallback behavior on mobile/Ethernet vs. Wi-Fi**: Prefer active Wi-Fi transport (`TRANSPORT_WIFI`), falling back cleanly to `"Wi-Fi not connected"` when no active Wi-Fi IPv4 link address is present (matching the existing `getDeviceLocalIp()` contract).

## 8. Gate 1 Approval

- **Approved By**: `toaster42`
- **Approved At**: `2026-12-26T03:20:10Z`
- **Run ID**: `RUN-20261226-001`

## 9. Delivery notes

The Compose test activity shares the production edge-to-edge setup. Dokka uses explicit main sources and the Android debug classpath. The VirtualPreviewScreen KDoc link now points to com.example.VirtualScreenState.
