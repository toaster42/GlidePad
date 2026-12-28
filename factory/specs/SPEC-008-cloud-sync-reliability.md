# SPEC-008 Cloud macros and Firebase sync reliability

- **Status**: `gate1_approved`
- **Target Project**: `.`
- **Owner / Requester**: `toaster42`
- **Created**: `2026-12-28`
- **Track**: feature

## 1. Problem and outcome

Users should be able to tell whether their macros and saved PC profiles are current, available from cache, waiting to sync, or unavailable. Signing out or switching accounts must immediately clear the previous account’s data and prevent late callbacks from restoring it.

### Roadmap Alignment Check

- **Roadmap File**: `factory/knowledge/ROADMAP.md`
- **Matches Existing Roadmap Item?**: Yes, cloud macros and Firebase sync hardening for v0.3.0
- **Classification**: `roadmap_feature`
- **Roadmap Spec Number Adjustment**: None

### Public Docs & Project Page Impact

Update `README.md` and `docs/ARCHITECTURE.md` to explain cached data, pending changes, error recovery and account switching.

## 2. Current behavior

- `CloudMacrosRepository` and `PcProfilesRepository` expose lists and can emit an empty list on listener error. Consumers cannot distinguish failures from an empty collection.
- Both repositories await Firestore acknowledgments for saves and deletes. An interrupted connection can delay acknowledgment.
- `MainViewModel` cancels sync jobs on auth changes. Its signed-in branch starts new collectors without first clearing both lists. `AuthManager` catches broad exceptions in its credential flow.

## 3. Proposed behavior for Gate 1

Use Firestore snapshot metadata to distinguish cache, pending writes and server confirmation. Keep the last usable snapshot for the current account on transient errors. A cached empty snapshot should indicate that no data is available offline until a server snapshot confirms the collection is empty. On permission denial, hide affected data and prompt recovery.

Preserve Firestore’s existing write and conflict behavior. Show a write as pending until acknowledgment or rejection. Suppress another submission of the same pending operation. Retry rejected writes explicitly and reuse the document identifier for a retried create. Use the existing cache and pending-write mechanism.

Bind reads and writes to the auth session that started them. Clear visible cloud state at the account boundary before attaching new listeners. Ignore obsolete events even in an A-to-B-to-A sequence. Preserve built-in macros, device settings and local control while signed out. Keep the existing Firestore schema and account paths. Exclude Firebase project configuration, production data changes and live credentials from verification.

## 4. Acceptance criteria

- **AC-1**: Fake macro and profile snapshots exercise initial load, confirmed empty results, cached rows, cached empty results and pending writes. An offline transition retains eligible rows for the active account and shows their status. Reconnection clears stale status after server confirmation.
- **AC-2**: A transient listener error preserves eligible rows, exposes retry and distinguishes failure from empty data. Retry replaces the listener once. Permission denial hides the affected rows. A malformed document cannot erase other valid rows.
- **AC-3**: Offline save and delete remain pending without blocking the rest of the UI. Acknowledgment clears pending state and rejection surfaces recovery. Duplicate taps while pending dispatch once. Retrying a failed create targets the same ID. An outdated completion cannot change the new account’s UI.
- **AC-4**: Exercise sign-out and A-to-B-to-A with delayed snapshots and errors. Old rows clear before new listeners publish. Obsolete callbacks and write completions are ignored and listeners are removed. Sign-in cancellation and coroutine cancellation preserve their semantics. Credential cleanup failure after sign-out cannot restore the old account.
- **AC-5**: Macro and profile UI tests cover loading, confirmed empty, cached, pending, error and signed-out views. Built-in macros, device settings and local controls remain usable. Both public guides describe recovery and offline behavior.
- **AC-6**: Verify with deterministic fake auth and Firestore events, Android debug assembly, the full JVM suite, Python syntax, receiver sync and offline receiver contracts. No Firebase credentials or live writes are needed for these checks.

## 5. Implementation plan

Start with repository and account-transition tests. Then wire snapshot metadata and operation outcomes through the repositories, auth lifecycle and ViewModel. Update macro and profile views and the public guides. Use the existing Firestore adapter and keep domain-facing state testable without Firebase. Roll back through an application revert without a data migration.

## 6. Gate 1 Approval

- **Approved By**: `user`
- **Approved At**: `2026-12-28T20:38:38Z`
- **Run ID**: `RUN-20261228-001`