# SPEC-009 Android release preparation

## Scope and decision

Standard run RUN-20261228-002. The implementation at 371a54d is ready for Gate 2 on factory/spec-009. [Gate 1](gate1-approved.json) and the [approved spec](../../specs/SPEC-009-release-preparation-and-signing-checks.md) cover the preview, notes generator and APK checks.

## Linear walkthrough

1. Generate notes for a base tag and the full candidate SHA. Inspect the generated PR and spec links, other commits and Android version metadata.
2. Verify a signed APK against the recorded previous package, version code and certificate. The SDK tools verify the signature and read the package fields. The evidence binds the candidate SHA to the APK and notes digests.
3. Use the manual GitHub workflow to preview notes with read-only permissions. The tag workflow requires configured signing material and verifies the APK before handing off a bundle. Publication checks the bundle, latest baseline and remote tag target.

## Verification

The [verification receipt](verification-passed.json) maps all six acceptance criteria to local evidence. Debug assembly, 115 JVM tests, six receiver contracts and six release tests passed. Six deliberate faults were detected in isolated negative checks. Git Bash parsed all workflow shell blocks and executed the missing-key step, which failed before writing a keystore. Android Build Tools verified the local debug APK signature and correctly rejected its signer as an upgrade from v0.2.0. The [local notes preview](traces/release-preview.md) is for the tested source commit.

## Adversarial review and remediation

QA found the base-tag pattern accepted non-dot separators. The corrected pattern rejects the existing malformed ref used by the regression fixture. Independent review and QA passed on 371a54d.

### Patch risk and blast radius

**Medium.** The change affects future GitHub APK releases. The hosted preview and publish jobs were checked locally. GitHub-hosted execution and release-key availability remain unverified. The existing Android versionCode is 6, so an upgrade from v0.2.0 requires a release-specific increase and access to the corresponding signing key.

### Rejected alternatives

GitHub-generated notes alone do not bind the preview or artifact to a reviewed candidate. An ephemeral signing key cannot preserve upgrade continuity.

## Spec delta and docs

The [Android release guide](../../../docs/ANDROID_RELEASE.md) and [README](../../../README.md) document the workflow and compatibility checks. Git tags and Android version fields remain separate. The branch also records PR #11?s merge in the prior run ledger. Revert the tooling and workflow change to roll back. No migration is required.

## Delivery

Gate 2 covers pushing factory/spec-009 and opening a PR against main. Merge, signing changes and future tagging remain separate.
