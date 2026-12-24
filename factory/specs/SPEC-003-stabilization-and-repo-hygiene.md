# SPEC-003: Stabilization & Repo Hygiene Patch (`v0.1.1`)

- **Status**: `shipped`
- **Target Project**: `.`
- **Owner / Requester**: `toaster42`
- **Created**: `2026-12-24`
- **Track**: minor_patch

## 1. Problem Statement

Following the Dokka 2.1.0 (`5765bb9`), KSP 2.3.6 (`0fd3237`), ChromeOS Float mode (`SPEC-002` / `95c057c`), and license/README (`4f918d9`) updates, a few low-risk repository hygiene and documentation mismatches remain:

1. `README.md` points its Android CI badge (line 3) and `git clone` URL (line 118) to `https://github.com/aistudio/glidepad` instead of `https://github.com/toaster42/GlidePad`.
2. `AGENTS.md` contains an uncommitted Section 2 update documenting the Android Studio Agent Mode factory workflow and still references `projects/GlidePad` on line 3 instead of `GlidePad`.
3. `factory/knowledge/ROADMAP.md` was bootstrapped locally and needs `SPEC-003` tracked cleanly as a `minor_patch` targeting `v0.1.1`, keeping Git release tags (`v0.1.x`) clearly documented alongside `app/build.gradle.kts` (`versionCode = 6`, `versionName = "6.0"`).

## 2. Target Users & Context

Maintainers, contributors, and users cloning or reviewing `toaster42/GlidePad` on GitHub or opening the repo in Android Studio Agent Mode / T3 Code. No runtime Android or Python behavior changes are introduced.

## 3. Scope

### In Scope
- Update `README.md` CI badge URL and `git clone` URL from `aistudio/glidepad` to `toaster42/GlidePad`.
- Update `AGENTS.md` line 3 wording from `projects/GlidePad` to `GlidePad` and retain/commit the Section 2 Software Factory Workflow (Android Studio Agent Mode) documentation.
- Update `factory/knowledge/ROADMAP.md` to record `SPEC-003` under `Minor Patches` targeting `v0.1.1` and document the current `v0.1.x` release tag vs. `app/build.gradle.kts` `versionName = "6.0"` note (without altering `versionCode` / `versionName` or breaking Play Store numbering).

### Public Docs & Project Page Impact
- Affected public docs: `README.md` (lines 3 and 118: CI badge and clone URL), `AGENTS.md` (line 3 scope label and Section 2 Android Studio Agent Mode workflow), `factory/knowledge/ROADMAP.md` (Minor Patches table and `SPEC-004+` baseline).

### Roadmap Alignment Check
- **Roadmap File**: `factory/knowledge/ROADMAP.md`
- **Matches Existing Roadmap Item?**: `No`
- **Classification**: `minor_patch`
- **Roadmap Spec Number Adjustment**: `Upcoming planned roadmap specs incremented to SPEC-004+`

### Non-Goals (Explicitly Out of Scope)
- Modifying Android Kotlin/Compose source code, `app/build.gradle.kts` `versionCode`/`versionName`, or Gradle plugin versions.
- Modifying Python receiver scripts or wire protocol behavior.
- Deleting or force-resetting the outer `C:\Users\micha\Documents\Projects\GlidePad` checkout (tracked separately as a local workspace note, not a repo commit).
- Creating a GitHub release tag or pushing directly to `main` (handled at Gate 2 only after explicit human approval).

## 4. Functional Requirements & User Stories

1. As a user or contributor visiting `toaster42/GlidePad`, I want the README CI badge and clone instructions to point to the actual repository so that CI status and setup commands work accurately.
2. As a developer using Android Studio Agent Mode, I want `AGENTS.md` to accurately scope invariants to `GlidePad` and include the single-agent factory workflow instructions cleanly committed in Git.
3. As a maintainer, I want `factory/knowledge/ROADMAP.md` to track `SPEC-003` as a `minor_patch` for `v0.1.1` so future planned features start cleanly at `SPEC-004`.

## 5. Acceptance Criteria (Testable)

Every criterion must map to at least one automated test or deterministic verification check during QA:

- **AC-1**: `README.md` contains zero references to `aistudio/glidepad`, and both the Android CI badge link and `git clone` command reference `https://github.com/toaster42/GlidePad`.
- **AC-2**: `AGENTS.md` references `GlidePad` (not `projects/GlidePad`) in line 3 and includes the complete Section 2 Software Factory Workflow (Android Studio Agent Mode) guidelines under the `< 24 KB` rule-file budget.
- **AC-3**: `factory/knowledge/ROADMAP.md` lists `SPEC-003` under `Minor Patches` targeting `v0.1.1`, notes the relationship between Git tags (`v0.1.x`) and `app/build.gradle.kts` (`versionCode = 6`, `versionName = "6.0"`), and shifts upcoming planned specs to `SPEC-004+`.
- **AC-4**: All stack checks pass with no regressions: `.\gradlew.bat :app:assembleDebug`, `.\gradlew.bat :app:testDebugUnitTest`, and Python AST syntax check across root `*.py` files.
- **AC-5**: `git diff` is strictly scoped to documentation/factory files (`README.md`, `AGENTS.md`, `factory/knowledge/ROADMAP.md`, `factory/specs/SPEC-003-stabilization-and-repo-hygiene.md`) with no unintended source or build-script changes.

## 6. Security, Privacy & Operational Requirements

- No secrets, keystores, or `google-services.json` modifications.
- Documentation-only patch; zero changes to runtime permissions, UDP networking, or Bluetooth HID logic.

## 7. Open Questions & Decisions

- [x] **Version alignment strategy**: Keep `app/build.gradle.kts` at `versionCode = 6` / `versionName = "6.0"` to avoid breaking Android/Play versioning and document Git release tags (`v0.1.1`) as the patch target in `ROADMAP.md`.

## 8. Gate 1 Approval

- **Approved By**: `toaster42`
- **Approved At**: `2026-12-24T08:12:45Z`
- **Run ID**: `RUN-20261224-001`