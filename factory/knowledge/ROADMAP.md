# GlidePad Roadmap (Now / Next / Later)

_Status: Bootstrapped 2026-12-24 (Current release tag: **v0.1.0**, `versionName = "6.0"` / `versionCode = 6`; HEAD at `4f918d9`; `SPEC-003` is in flight as a `minor_patch` for `v0.1.1`, so upcoming planned specs start at `SPEC-004`)._

## Shipped (for context)

| Version / PR | Spec | Theme |
|---|---|---|
| `v0.0.6`–`v0.0.9` | `-` | Core Wi-Fi UDP trackpad, Bluetooth HID profile, kinematic `TouchpadEngine`, PC discovery/diagnostics, Firebase auth/Firestore sync, ChromeOS initial support (`2598c65`) |
| `v0.1.0` (`5765bb9`) | `-` | Dokka 2.1.0 (`DokkaExtension`) and full KDoc coverage across engine, services, dialogs, screens, and theme |
| `main` (`0fd3237`) | `-` | KSP updated to `2.3.6` (`googleDevtoolsKsp`) |
| PR #3 (`95c057c`) | `SPEC-002` | ChromeOS touchpad rework, Float window mode (`WindowLayoutPolicy` / `FloatModeController`), and Host Receiver removal |
| PR #4 (`4f918d9`) | `-` | CC BY-NC-SA 4.0 license and README updates |

## Minor Patches (In Flight / Out-of-Roadmap)

| Target Version | Spec | Status | Theme |
|---|---|---|---|
| `v0.1.1` | `SPEC-003` | `shipped` | Stabilization & repo hygiene: fix `README.md` URLs/badges (`toaster42/GlidePad`), finalize `AGENTS.md` scope & Section 2 workflow, document `v0.1.x` tag vs. `versionName = "6.0"` |

## Now (next 1-2 weeks — `SPEC-004+`)

1. **`TBD — First post-hygiene feature spec`**
   - Awaiting prioritization after `SPEC-003` (`v0.1.1`). Candidate areas: touchpad/gesture refinements, Bluetooth HID enhancements, Python receiver v2.3+ / packaging, or Firebase/macro sync improvements.

## Next (1-2 months)

- **Release alignment**: Tag and cut the next release (e.g., `v0.2.0` or `v0.1.1`) covering `SPEC-002` (ChromeOS Float mode) and subsequent `SPEC-003+` work, and reconcile Git release tag (`v0.1.0`) vs. `app/build.gradle.kts` `versionName` (`6.0`).
- **Companion receiver polish**: Expand Wayland/macOS/Windows setup UX or packaging for `glidepad_receiver_v2_3.py`.

## Later (quarter+)

- **Play Store / Signing & distribution**: Finalize Google Play App Signing SHA-1 verification and release automation.
- **Cross-host & protocol evolution**: Further latency/jitter telemetry, macro deck sharing, or transport improvements.

## Risks / Dependencies

- **Nested repository layout**: `C:\Users\micha\Documents\Projects\GlidePad` (at `0fd3237`, behind `origin/main` by 2 commits) contains a nested clone at `C:\Users\micha\Documents\Projects\GlidePad\GlidePad` (at `4f918d9`, with uncommitted edits to `AGENTS.md`). Avoid mixing commits or `factory/` artifacts between the two trees.
- **Android signing secrets**: Release builds (`assembleRelease`) depend on `KEYSTORE_PATH` / `STORE_PASSWORD` / `KEY_PASSWORD` and `google-services.json`.
- **CI runner vs. local environment**: `detect_stack.ps1` uses `.\gradlew.bat :app:assembleDebug` and `.\gradlew.bat :app:testDebugUnitTest`; Python lint/integration checks (`py_compile`, `test_receiver_integration.py`) also run in `.github/workflows/ci.yml`.

## Open Questions

- Which feature or stabilization item should become `SPEC-003`?
- Should the next tag follow `v0.x.y` (e.g., `v0.2.0`) and stay decoupled from `app/build.gradle.kts` `versionName` (`6.0`), or should they be aligned?
- Should the uncommitted `AGENTS.md` Section 2 edits be committed on a branch, and should the outer `GlidePad` checkout be fast-forwarded/cleaned up?
