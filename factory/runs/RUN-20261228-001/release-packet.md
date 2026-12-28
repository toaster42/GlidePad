# SPEC-008 Cloud sync reliability

## Scope and decision

Standard run RUN-20261228-001. [Gate 1](gate1-approved.json) covers the approved [SPEC-008](../../specs/SPEC-008-cloud-sync-reliability.md). The implementation is at df02645 on factory/spec-008.

## Linear walkthrough

1. The macro and profile repositories deliver Firestore metadata with decoded records. Both screens distinguish loading, cache, confirmed empty data, pending writes and read errors.
2. A transient read error retains eligible rows. Access denial clears them and requires server confirmation before they return. A manual refresh replaces the failed listener.
3. Cloud editors dismiss after submission. An acknowledgment clears the pending count. A rejection offers retry with the same document ID. Persisted optimistic changes stay labeled as pending after an app restart.
4. A sign-in session owns its rows, writes and callbacks. An editor or callback from an earlier session cannot publish or write into the current session. Sign-out clears the session before credential cleanup.

## Verification

The [receipt](verification-passed.json) maps AC-1 through AC-6 to local build and test evidence. Nine targeted tests caught deliberate regressions in an isolated copy. The full suite includes the existing layout, Bluetooth and Wi-Fi tests.

## Adversarial review and remediation

Review caught a stale editor event that could use the new account before Compose recomposed. Passing the original session through each editor and action closes that gap. QA also identified persisted SDK writes with no in-memory count and optimistic empty snapshots. The status indicator now covers both. Independent review and QA passed on df02645.

### Patch Risk & Blast Radius

**Medium.** Changes touch Firestore observation, pending write feedback, account lifecycle and macro/profile screens. Firebase and Credential Manager behavior was checked with fake events and local JVM tests. Live Firebase, Android credential picker behavior and actual reconnection timing remain unverified.

### Rejected alternatives

A second offline queue would duplicate Firestore work. Treating listener errors as empty data hides actionable failures. Using a UID alone to own a callback cannot distinguish two sign-in sessions for the same account.

## Spec delta and public docs

The approved scope and Firestore paths are intact. The [README](../../../README.md) and [architecture guide](../../../docs/ARCHITECTURE.md) explain offline status and recovery. The branch includes the preceding PR #10 merge receipt as local bookkeeping. Rollback is an app revert without a schema migration.

## Delivery

This packet is pending Gate 2 for pushing factory/spec-008 and opening a PR against main. Merge and publication are separate decisions.
