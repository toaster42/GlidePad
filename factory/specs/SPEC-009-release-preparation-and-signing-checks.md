# SPEC-009 Release preparation and signing checks

- **Status**: `gate1_approved`
- **Target Project**: `.`
- **Owner / Requester**: `toaster42`
- **Created**: `2026-12-28`
- **Track**: feature

## 1. Outcome

Prepare v0.3.0 from a specific commit with reproducible release notes and a clear answer about whether its APK can update the previous published APK. Make a release preview available before a version tag can publish an asset.

### Roadmap Alignment Check

- **Roadmap File**: `factory/knowledge/ROADMAP.md`
- **Matches Existing Roadmap Item?**: Yes, release hygiene for v0.3.0
- **Classification**: `roadmap_feature`
- **Roadmap Spec Number Adjustment**: None

### Public Docs & Project Page Impact

Update `README.md` with version and upgrade guidance and add a maintainer guide under `docs/` for preparing and verifying releases. Generated notes belong to the candidate’s release preview.

## 2. Current behavior

- `.github/workflows/android-release.yml` publishes automatically when a `v*` tag is pushed, delegates notes to GitHub, and can generate a temporary key when the release key is absent.
- The v0.2.0 release record reports different APK signer fingerprints for v0.1.1 and v0.2.0.
- `app/build.gradle.kts` sets Android versionName to 6.0 and versionCode to 6. These values have evolved separately from Git release tags.

## 3. Proposed scope for Gate 1

Generate a Markdown preview for a supplied base tag and full candidate SHA. Use merged PRs and checked-in Factory records where available, and include commits without PR metadata in a separate section. Record both endpoints, the Android version fields, and links to the source changes. Run locally from repository history without write credentials.

Add a build-only preflight that verifies the candidate package, version, SHA-256 and signer against the previous published APK or an independently recorded signer and package identity. Treat missing evidence, a mismatched signer, package changes and a non-increasing Android versionCode as failures for an advertised in-place upgrade. Keep generated notes and APK diagnostics available for review. The tag workflow should stop before publication when release signing or required compatibility evidence is missing. A generated key may be used for nonpublishing checks.

Keep Git and Android version naming separate for this maintenance spec. Report the values and let the maintainer approve release-specific version changes. Actual v0.3.0 tagging, key recovery or rotation, distribution migrations, and any decision to require a clean install are separate release operations.

## 4. Acceptance criteria

- **AC-1**: Given the same reachable base tag and candidate SHA, the note generator produces identical Markdown. Fixture history covers a merged PR linked to a spec, an unlinked commit, duplicate metadata and an empty range. Invalid refs and a non-ancestor base fail clearly.
- **AC-2**: The preview records candidate SHA, base, package and Android version fields. It distinguishes Git version from Android versionName and versionCode. Notes generated for one candidate cannot be silently attached to another.
- **AC-3**: Preflight output includes the APK digest and verified signer. Fixtures cover matching and mismatching signers, an invalid signature, missing expected evidence, package mismatch and a non-increasing versionCode. A mismatched or unverified APK cannot be published by the tag workflow.
- **AC-4**: GitHub Actions can preview a candidate without creating a tag or release. A publish-path dry run proves missing release signing material causes a clear failure before the upload step. Credentials remain out of logs and artifacts.
- **AC-5**: README and maintainer guide explain preview commands, version fields, signer continuity, and how to handle an upgrade blocker before tagging. The existing v0.2.0 signing history remains available.
- **AC-6**: Run deterministic generator and validation tests, Python syntax checks, debug assembly, JVM tests and offline receiver contracts. Use test fixtures or disposable local signing inputs. Verification performs no publication or signing-secret changes.

## 5. Plan

Add fixture history and artifact-validation cases first. Implement the preview and preflight tools, wire preview and tag validation into the workflow, then document the operator steps. Keep publishing behavior tied to a separately authorized tag. Roll back through a workflow and tooling revert.

## 6. Gate 1 Approval

- **Approved By**: `user`
- **Approved At**: `2026-12-28T21:26:48Z`
- **Run ID**: `RUN-20261228-002`