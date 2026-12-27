# GlidePad Development Roadmap (Now / Next / Later)

_Status: Updated 2026-12-27 (Latest release: **`v0.1.1`** at `95a7b77`, `versionName = "6.0"` / `versionCode = 6`; both Android CI and `Build and Release Android APK` succeeded. **`SPEC-006`** approved for PR)._

## Shipped (for context)

| Version / PR | Spec | Theme |
|---|---|---|
| `v0.0.6`–`v0.0.9` | `-` | Core Wi-Fi UDP trackpad, Bluetooth HID profile, kinematic `TouchpadEngine`, PC discovery/diagnostics, Firebase auth/Firestore sync, ChromeOS initial support (`2598c65`) |
| `v0.1.0` (`5765bb9`) | `-` | Dokka 2.1.0 (`DokkaExtension`) and full KDoc coverage across engine, services, dialogs, screens, and theme |
| `main` (`0fd3237`) | `-` | KSP updated to `2.3.6` (`googleDevtoolsKsp`) |
| PR #3 (`95c057c`) | `SPEC-002` | ChromeOS touchpad rework, Float window mode (`WindowLayoutPolicy` / `FloatModeController`), and Host Receiver removal |
| PR #4 (`4f918d9`) | `-` | CC BY-NC-SA 4.0 license and README updates |
| `v0.1.1` / PR #5 (`95a7b77`) | `SPEC-003` | Stabilization & repo hygiene: `README.md` URLs/badges (`toaster42/GlidePad`), `AGENTS.md` scope & Section 2 workflow, `ROADMAP.md` bootstrap, release APK built & published |

## Minor Patches (In Flight / Out-of-Roadmap)

| Target Version | Spec | Status | Theme |
|---|---|---|---|
| `-` | `-` | `-` | None currently in flight |

## Now (next 1–2 weeks — `v0.2.0` milestone, `SPEC-004+`)

1. **`SPEC-004` — Android Modernization & Deprecation Cleanup** (`shipped` — Gate 2 approved for PR)
   - Eliminate all Kotlin/Compose deprecation warnings (`NetworkStreamManager.getDeviceLocalIp()` via `ConnectivityManager`/`LinkProperties`, `Theme.kt` edge-to-edge system bar handling paired with `MainActivity.enableEdgeToEdge()`, and `Icons.AutoMirrored.Filled.*` across `KeyboardScreen`, `MacrosScreen`, `SettingsScreen`, and `VirtualPreviewScreen`).
   - Investigate and resolve (or cleanly document if upstream AGP 9 / Dokka 2.1 limitation) the `AndroidExtensionWrapper could not get Android Extension for project :app` Gradle warning.
   - Preserve `AGENTS.md` `P-04` edge-to-edge window measurement invariants (do not move `WindowInsets.safeDrawing` onto the measuring `BoxWithConstraints`).
2. **[`SPEC-005` — Python Receiver Consolidation & Setup UX](../specs/SPEC-005-python-receiver-consolidation.md)** *(Gate 2 approved for PR, merge pending)*
   - Consolidate legacy root scripts (`glidepad_receiver.py`, `glidepad_receiver_v2_2.py`, `glidepad_benchmark_receiver.py`, `glidepad_benchmark_receiver_v1_1.py`) cleanly so `glidepad_receiver_v2_3.py` is the clear canonical receiver, update `docs/PYTHON_RECEIVERS.md`, and improve Wayland/macOS/Windows startup diagnostics.
3. **[`SPEC-006` — Touchpad, Gesture & ChromeOS Float Mode Polish](../specs/SPEC-006-gesture-thresholds-and-float-tests.md)** *(Gate 2 approved for PR, merge pending)*
   - Refine haptic feedback, multi-finger gesture thresholds, and any real-device ChromeOS Float window edge cases.

## Next (1–2 months — `v0.3.0`)

- **Bluetooth HID reliability & connection UX**: Harden pairing/reconnect flows, active host switching, and clear status reporting across Bluetooth HID and Wi-Fi UDP.
- **Cloud macros & Firebase sync hardening**: Improve offline behavior, error handling, and unit test coverage across `CloudMacrosRepository`, `PcProfilesRepository`, and `AuthManager`.
- **Release hygiene**: Automate release notes generation from merged PRs/specs and consider aligning or documenting `versionName` (`6.0`) vs. Git release tags (`v0.x.y`).

## Later (quarter+)

- **Play Store / App Signing & distribution**: Finalize Google Play App Signing SHA-1 verification, production signing automation, and store listing readiness.
- **Cross-host & protocol evolution**: Expanded latency/jitter telemetry, shareable macro decks, and companion receiver packaging (e.g., standalone executable / installer).

## Risks / Dependencies

- **AGP 9 / Dokka 2.1 compatibility**: `AndroidExtensionWrapper` logs a configuration warning under the current AGP/Dokka combination; verify whether an upstream Dokka/plugin configuration fix exists without breaking `:app:assembleDebug` or `dokkaGenerateHtml`.
- **Edge-to-edge / Float mode regression (`P-04`)**: Any changes to `Theme.kt` or `MainActivity.kt` must preserve un-padded `BoxWithConstraints` measurement and IME visibility gating (per `AGENTS.md`).
- **Android signing secrets**: Release builds (`assembleRelease`) depend on `KEYSTORE_PATH` / `STORE_PASSWORD` / `KEY_PASSWORD` and `google-services.json` (missing locally is expected and warns only).
- **CI vs. local verification**: Full suite covers `.\gradlew.bat :app:assembleDebug`, `.\gradlew.bat :app:testDebugUnitTest`, Python AST lint, and `test_receiver_integration.py`.

## Open Questions

- Should `v0.2.0` stay tagged independently from `app/build.gradle.kts` `versionName = "6.0"` (recommended until Play Store alignment)?
