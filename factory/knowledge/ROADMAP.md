# GlidePad Development Roadmap (Now / Next / Later)

_Updated 2026-12-28. Latest tag **`v0.2.0`**. [PR #11](https://github.com/toaster42/GlidePad/pull/11) merged at `acfed1a`. Follow [post-merge Android CI](https://github.com/toaster42/GlidePad/actions/runs/52388337966)._

## Shipped (for context)

| Version / PR | Spec | Theme |
|---|---|---|
| `v0.0.6`–`v0.0.9` | `-` | Core Wi-Fi UDP trackpad, Bluetooth HID profile, kinematic `TouchpadEngine`, PC discovery/diagnostics, Firebase auth/Firestore sync, ChromeOS initial support (`2598c65`) |
| `v0.1.0` (`5765bb9`) | `-` | Dokka 2.1.0 (`DokkaExtension`) and full KDoc coverage across engine, services, dialogs, screens, and theme |
| `main` (`0fd3237`) | `-` | KSP updated to `2.3.6` (`googleDevtoolsKsp`) |
| PR #3 (`95c057c`) | `SPEC-002` | ChromeOS touchpad rework, Float window mode (`WindowLayoutPolicy` / `FloatModeController`), and Host Receiver removal |
| PR #4 (`4f918d9`) | `-` | CC BY-NC-SA 4.0 license and README updates |
| `v0.1.1` / PR #5 (`95a7b77`) | `SPEC-003` | Stabilization & repo hygiene: `README.md` URLs/badges (`toaster42/GlidePad`), `AGENTS.md` scope & Section 2 workflow, `ROADMAP.md` bootstrap, release APK built & published |

## Merged for [v0.2.0](../releases/v0.2.0.md)

- [SPEC-004](../specs/SPEC-004-android-modernization-and-deprecation-cleanup.md) modernized Android networking, system bars and directional icons (#6, `899e867`).
- [SPEC-005](../specs/SPEC-005-python-receiver-consolidation.md) consolidated setup around receiver v2.3 and added offline checks (#7, `f2c6b3d`).
- [SPEC-006](../specs/SPEC-006-gesture-thresholds-and-float-tests.md) refined gesture thresholds and added Float-mode coverage (#8, `04f805d`).

The [batched scroll fix](../runs/RUN-20261227-003/release-packet.md) merged in [PR #9](https://github.com/toaster42/GlidePad/pull/9). The annotated tag points to merge commit `f2c5f1e`.

## Merged for v0.3.0

- [SPEC-007 Bluetooth HID reliability and host switching](../specs/SPEC-007-bluetooth-hid-reliability.md) merged in PR #10. Physical Bluetooth validation remains outstanding.
- [SPEC-008 Cloud macros and Firebase sync reliability](../specs/SPEC-008-cloud-sync-reliability.md) merged in PR #11. Live Firebase and the Android credential picker remain unverified.

## Now (v0.3.0)

- [SPEC-009 Release preparation and signing checks](../specs/SPEC-009-release-preparation-and-signing-checks.md) is in local verification. It adds a release preview, reproducible notes, and APK signing and upgrade checks.

## Later (quarter+)

- **Play Store / App Signing & distribution**: Finalize Google Play App Signing SHA-1 verification, production signing automation, and store listing readiness.
- **Cross-host & protocol evolution**: Expanded latency/jitter telemetry, shareable macro decks, and companion receiver packaging (e.g., standalone executable / installer).

## Risks / Dependencies

- **Edge-to-edge / Float mode regression (`P-04`)**: Any changes to `Theme.kt` or `MainActivity.kt` must preserve un-padded `BoxWithConstraints` measurement and IME visibility gating (per `AGENTS.md`).
- **Android signing** requires certificate continuity with the latest published APK. See the [Android release guide](../../docs/ANDROID_RELEASE.md).
- **CI vs. local verification**: Full suite covers `.\gradlew.bat :app:assembleDebug`, `.\gradlew.bat :app:testDebugUnitTest`, Python AST lint, and `test_receiver_integration.py`.

## Open Questions

- When should Git tags and Android versionName align? v0.2.0 retained versionName 6.0 and versionCode 6.
