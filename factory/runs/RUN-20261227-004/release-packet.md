# SPEC-007 Bluetooth recovery and input routing

## 1. Scope and decision

Standard run RUN-20261227-004 resumed at b0f6f3a with the original [Gate 1](gate1-approved.json) and unchanged [spec](../../specs/SPEC-007-bluetooth-hid-reliability.md). Local implementation b413d09 on factory/spec-007 is ready for Gate 2. No delivery has been authorized.

## 2. Linear Walkthrough

1. Grant Nearby devices access or return from Android pairing. Opening the dialog, resuming the activity or choosing Refresh rebuilds the list without connecting.
2. Select a bonded host. The active profile and live state must confirm connection before the app sends reports. Failed attempts time out after 15 seconds. Retry checks that the selected device remains bonded.
3. Switching hosts releases held keys and buttons before disconnecting the old host. The app discards input during handoff. Cancelling clears the selection.
4. Changing transports invalidates queued Wi-Fi input. Simulator input stays local. Closing the view model invalidates profile callbacks and timers.

## 3. Verification

See the [recovery matrix](recovery-matrix.md) and [verification receipt](verification-passed.json) for AC-1 through AC-6, exit codes and test evidence. One Gradle invocation with two workers assembled debug and ran 106 JVM tests with zero skips. Six offline receiver contracts, Python syntax, synchronization and whitespace checks passed. All 17 targeted tests failed under combined deliberate faults in a temporary copy and passed on the integrated branch.

## 4. Adversarial Review & Remediation Summary

Review of 34b2c6d found keyboard and shortcut packets could reach the previous Wi-Fi receiver. The revision b413d09 routes keys through a single selected transport and checks queued Wi-Fi work before sending. Fresh independent review and QA passed on that revision with local test results confirmed by the coordinator.

### Patch Risk & Blast Radius

**Medium.** Changes affect Bluetooth registration, host selection, input routing, receiver-only commands and the connection dialog. Physical pairing, vendor-specific callbacks and real two-host handoff remain unverified. No device or emulator was used. The existing P-04 measurement logic and HID report formats are unchanged.

### Rejected Alternatives

Automatic reconnection could route input to an unattended computer. Display names alone cannot distinguish two hosts. Stopping heartbeat alone leaves the previous UDP destination reachable.

## 5. Spec Delta & Public Docs Reconciliation

The routing correction enforces AC-4. No extra permissions or protocol changes. [Setup](../../../README.md) and [architecture](../../../docs/ARCHITECTURE.md) explain manual recovery and Wi-Fi-only commands. The branch also contains an earlier release record update. The signed release is unchanged.

## 6. Delivery and rollback

Pending standalone Gate 2 for pushing factory/spec-007 to origin and opening a PR against main. Merge and publication are separate. No Retro promotion requested. Roll back the feature by reverting b413d09, 34b2c6d, f964638 and fcfdc57 in reverse implementation order, preserving the factory ledger and release record. No data migration is required.
