# Gate 2 for the v0.2.0 batched touch fix

## 1. Summary

The user approved a focused follow-up to SPEC-006. Local commit `ffe6a46` fixes an unintended right-click after two-finger scrolling. The [release draft](../../releases/v0.2.0.md) covers the pending release.

## 2. Linear Walkthrough

Android can batch movement samples. In the reproduction both contacts moved 40 px and returned to 16 px in a single event. The previous tap guard saw only 16 px and sent button 2 after a wheel step. TouchpadSurface now passes history to GestureTracker before the current position. Reaching 25 px cancels the tap even after reversal.

## 3. Verification

The [local receipt](verification-passed.json) covers debug assembly, 89 JVM tests with no skips, Python syntax and sync, six contracts, 44 of 44 loopback packets and whitespace checks. Regression cases cover the original scroll and 24/25 px peaks returning to 5 px without scrolling.

## 4. Adversarial Review & Remediation Summary

### Patch Risk & Blast Radius

**Medium.** Both main and Float surfaces share this path. The change uses experimental Compose pointer history. Physical ChromeOS input remains unverified. The SDK XML compatibility warning persists. Local review found no changes to motion deltas, insets, IME handling or transport code.

### Rejected Alternatives

Suppressing taps only after wheel output misses a 25 px excursion returning to 5 px. Replaying historical samples through the motion engine could duplicate scroll output.

## 5. Spec Delta & Public Docs Reconciliation

The gesture threshold and public settings are unchanged. The release draft records the correction. Bluetooth work remains separate.

## 6. Delivery and rollback

Pending Gate 2 for pushing `factory/v0.2.0-batched-touch` to origin and opening a PR against `main`. Merge and publication require separate approval. Revert `ffe6a46` to restore the previous gesture behavior and tests.
