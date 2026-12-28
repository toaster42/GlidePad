# SPEC-007: Bluetooth HID reliability and host switching

- **Status**: `gate1_approved`
- **Target Project**: `.`
- **Owner / Requester**: `toaster42`
- **Created**: `2026-12-27`
- **Track**: feature

## 1. Problem and outcome

Users should know which computer will receive input, why a connection failed, and how to recover. A stale callback must never switch input back to a previous computer. This draft is independent of v0.2.0 release stabilization.

### Roadmap Alignment Check
- **Roadmap File**: `factory/knowledge/ROADMAP.md`
- **Matches Existing Roadmap Item?**: Yes, v0.3.0 Bluetooth HID reliability and connection UX
- **Classification**: `roadmap_feature`
- **Roadmap Spec Number Adjustment**: None

### Public Docs & Project Page Impact

Update Bluetooth setup and recovery in `README.md` and transport ownership in `docs/ARCHITECTURE.md`. No wire protocol, receiver, release, cloud, or P-04 layout changes.

## 2. Evidence from 04f805d

- `BluetoothHidManager.kt:125–175,234–256` accepts callbacks without checking the active transport or target. A disconnect can clear another host. A null proxy or rejected connect can still leave the UI pairing.
- `BluetoothHidManager.kt:269–301,336–343` records sends without checking report results and turns a failed bonded-device lookup into an empty list.
- `ConnectionDialog.kt:114` remembers a single snapshot of paired devices. `MainActivity.kt:104–120` does not refresh state on permission results. `MainViewModel.kt:334,688–730,1081` initializes HID, switches transports and lacks explicit teardown.

These are source observations. Hardware behavior has not been measured.

## 3. Recommended scope for approval

Keep OS pairing in system settings. Offer refresh on return and an explicit **Retry** for the last selected, still-bonded host in this session. Do not reconnect automatically after a disconnect, app restart, mode change or permission loss. This avoids restoring input to an unattended host. Proposed timeout is 15 seconds per connection attempt, subject to hardware validation.

Use a small Kotlin state machine behind an adapter for profile calls, with one serialized owner for mode, selected host, actual connection, registration and pending timeout. Compare stable device identities in memory, never display names. Invalidate obsolete attempts on cancellation. Verify the active profile and actual connected device before accepting callbacks, including a late callback for a retried host. Do not invent an attempt ID on platform callbacks.

When switching A to B, stop sending and clear held input on A where possible. Await disconnect confirmation before connecting B. If A cannot be released, stay blocked with a retry option. Ignore late A callbacks after B is active. Apply the same input gate when leaving Bluetooth for Wi-Fi or simulation. Never replay queued input. Retain HID report formats. Release profile, callbacks, timers and executor on teardown. Do not add permissions, persistent identifiers, background services or sensitive diagnostic logs.

## 4. Acceptance criteria

- **AC-1**: Distinguish unsupported API/profile, Bluetooth off, permission denied, registration failure and an empty bonded list. Refresh after a grant or return from pairing without reopening the dialog. Test revocation during enumeration. Preserve Wi-Fi and simulation access.
- **AC-2**: A missing proxy, failed registration or rejected connection never leaves a pairing spinner. With fake time, a pending request times out at 15 seconds, retry starts exactly one new attempt, and explicit cancellation prevents a late success from restoring a host.
- **AC-3**: Replay A to B with identical display names, overlapping requests and delayed callbacks. Assert zero reports during handoff, no input to A after switch, and no B connection before release of A. A stale disconnect cannot clear B. Failed release blocks sending.
- **AC-4**: After changing transport, delayed Bluetooth and Wi-Fi events cannot overwrite the selected mode, label or status. Dropped profile, lost permission and teardown clear pending work and block HID output. Only accepted HID reports count as sent. Verify key-up and button release behavior with fake sinks.
- **AC-5**: Compose tests verify the header, dialog, current host, disabled controls, refresh, disconnect and retry states. Verify P-04 regressions remain green. Document setup, recovery, timeout and manual retry in both affected guides.
- **AC-6**: Run deterministic JVM tests with fake profile, clock and host events, then debug assembly, full JVM suite, Python syntax, sync and offline receiver checks. Record any authorized hardware checks separately. No real pairing, input transmission or device access during intake.

## 5. Delivery plan

Start with failing transition tests. Then integrate the adapter and lifecycle in BluetoothHidManager, MainViewModel and MainActivity. Bind ConnectionDialog and ConnectionHeader to the same state, update guides and verify. Roll back as one scoped change without a data migration. Before claiming cross-host hardware support, separately exercise two bonded hosts, radio off/on and permission recovery with user authorization.

## 6. Gate 1 Approval

- **Approved By**: `user`
- **Approved At**: `2026-12-27T21:24:12Z`
- **Run ID**: `RUN-20261227-004`