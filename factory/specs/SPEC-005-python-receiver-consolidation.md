# SPEC-005: Python Receiver Consolidation & Setup UX

- **Status**: `shipped`
- **Target Project**: `.`
- **Owner / Requester**: `toaster42`
- **Created**: `2026-12-27`
- **Track**: feature

## 1. Problem and outcome

PC users need one clear standard download, actionable startup errors and a separate benchmark command. Maintainers need to update input behavior once without breaking a user who copies a single Python file, runs a legacy command or copies a script from Android.

### Roadmap Alignment Check
- **Roadmap File**: `factory/knowledge/ROADMAP.md`
- **Matches Existing Roadmap Item?**: Yes, Now #2, SPEC-005
- **Classification**: `roadmap_feature`
- **Roadmap Spec Number Adjustment**: None

### Public Docs & Project Page Impact
Update `README.md` and `docs/PYTHON_RECEIVERS.md` with the command matrix, single-file downloads, diagnostics, trusted LAN scope and benchmark instructions. No website or release changes.

## 2. Local inventory and contracts

Inspected 93378f7, tree identical to local origin/main 899e867. Commands run from the repository root. Use the appropriate Python 3 launcher on the host.

| Invocation | Observed behavior and callers | Proposed treatment |
|---|---|---|
| `python3 glidepad_receiver_v2_3.py` | README, receiver guide and ConnectionDialog. Requires pynput. UDP 8089, best-effort 65,536-byte receive buffer. | Canonical standalone standard source. |
| `python3 glidepad_receiver.py` | Differs only in the usage comment. No separate tracked launcher found. | Generated standalone copy retaining its own usage. |
| `python3 glidepad_receiver_v2_2.py` | Same packet handlers, v2.2 banner and usage, no receive-buffer override. | Generated standalone compatibility copy retaining those differences. |
| `python3 glidepad_benchmark_receiver_v1_1.py --port 8089 --headless --output results.json` | All flags optional. Guide, BenchmarkEngine, BenchmarkDialog and ConnectionDialog. Supports sessions, RTT, discovery, optional cursor movement and JSON output. | Keep standalone v1.1 separate and unchanged. |
| `python3 glidepad_benchmark_receiver.py` | Executes sibling v1.1 relative to its own directory with original arguments. Exits 1 if missing. | Preserve wrapper, flags and missing-target behavior. |

Both modes default to UDP 8089. Run one at a time on that port. Standard handles ping/discovery, mouse, text, keyboard, URL and system requests. It lacks benchmark session handlers. Replacing v1.1 with v2.3 would break Android benchmarks.

The two raw Python strings in `app/src/main/java/com/example/service/NetworkStreamManager.kt` match the corresponding root v2.3 and v1.1 syntax trees today. Comments and shebangs differ. Android copies these strings independently of repository files. The CI command `python3 test_receiver_integration.py` uses its own loopback receiver and real sockets. It cannot establish production script parity.

## 3. Implementation proposal

1. Capture reference fixtures before changes. Put standard startup behind a main guard. Defer controller creation, address lookup, bind and receive loop until launch. Preserve successful startup and protocol semantics.
2. Add a deterministic developer-only generator with a read-only check mode. Derive both legacy standalone standard files from v2.3 using explicit version, usage and buffer settings. Avoid fragile global replacements. Keep generated outputs checked in. No generator or sibling import at user startup. Keep benchmark files untouched.
3. Synchronize only the standard Python literal in NetworkStreamManager. Keep advertised versions, filenames, Android callers, benchmark literal and Kotlin behavior unchanged. Check both extracted scripts for parity, including Kotlin string escaping. Do not modify layout, permissions or build configuration.
4. Update the two guides and add offline contract tests to CI alongside the existing loopback job. Keep diagnostic changes scoped to standard startup. Explain benchmark fallback separately.

### Diagnostic decisions

| Condition | Expected guidance |
|---|---|
| Missing pynput | Show the current interpreter's pip command. Distinguish a missing package from an installed backend that failed to initialize. |
| Windows | Distinguish occupied port and denied bind. Suggest stopping a competing receiver. For a listening but unreachable host, document checking the private network firewall rule. Never infer a firewall block from bind success. |
| Wayland or no display | Identify the session from environment hints, explain possible input limitations and suggest an available X11 session. Warn without rejecting a working backend. Remove blanket input-group and udev changes from setup. |
| macOS | On backend failure suggest checking Accessibility for the actual terminal, IDE or Python host and restarting it. Avoid claiming permission state from platform alone. |
| Local address lookup fails | Explain that loopback is unusable from a separate phone and tell users how to find the LAN address. Never present loopback as a usable remote destination. |

Fatal startup errors exit nonzero before the ready banner. Optional buffer tuning failures remain nonfatal. No automatic installs, privilege changes, firewall edits, new network probes or input-based self-tests.

## 4. Acceptance Criteria

- **AC-1**: All five invocations retain their contracts above. In isolation each standard file works without siblings. Generation is repeatable, check mode writes nothing and rejects a deliberately stale temporary copy. v2.2 retains its banner and socket behavior.
- **AC-2**: Against pre-change fixtures, all three standard paths preserve handler calls, mouse press/release transitions, pong and announce fields, client_port routing and source-port fallback. Malformed data must not dispatch input. Importing the revised standard scripts causes no host effects.
- **AC-3**: Both benchmark paths preserve default and custom ports, headless behavior, optional dependency fallback, output JSON, benchmark_start/ack, packet, finish/summary, benchmark_ping/pong sequence and timing fields, and discovery. Test wrapper execution from another directory and missing sibling exit 1.
- **AC-4**: Stub each diagnostic row, successful startup, a recoverable socket-option error and fatal bind failure. Assert messages, exit behavior and absence of false ready messages. Verify both guides show the correct commands, one-mode-per-port guidance and platform-specific remedies.
- **AC-5**: Compare the extracted Android payloads to canonical Python syntax trees, verify filename/version constants, and check standalone execution against the same fakes. A changed packet field in a temporary copy must fail parity. No Android UI changes.
- **AC-6**: Root Python AST checks and the new offline suite pass without pynput, a display or a network. CI retains the separate existing integration command. Record commands and actual outcomes separately from later Android verification.

## 5. Offline verification and rollback

After approval, add `tests/test_receiver_contracts.py` using standard-library unittest. Run `python -B -m unittest discover -s tests -p test_receiver_contracts.py`. Before loading any script, replace sockets, address and hostname lookup, platform/environment, clocks, pynput controllers, browser, process and native OS calls with recording fakes. Fail closed on unexpected effects. Feed finite fake datagrams, terminate loops deterministically, capture stdout/stderr and divert output to temporary storage. Never run baseline scripts directly. Benchmark v1.1 creates controllers before argument parsing, so headless alone is insufficient.

Reuse the SPEC-004 lesson about matching the production host and checking actual output. Assert captured replies and parsed summaries rather than exit codes alone. Keep the existing real loopback suite and Android Gradle checks separate for later authorized verification. Simulated platform checks cannot establish real OS permission behavior.

Rollback by reverting the scoped change as a unit, including generated files, embedded standard script, tests and docs. No installed user files, archive moves, packaging, releases, wire changes or live input tests in scope.

## 6. Open Questions & Decisions

Approved scope: keep all five paths with two standalone generated compatibility copies, separate benchmark v1.1 and wrapper, synchronized Android standard payload, diagnostics, docs and offline tests. This trades checked-in duplication for single-file compatibility. Thin standard wrappers would require users to download an additional file.

## 7. Gate 1 Approval

- **Approved By**: `toaster42`
- **Approved At**: `2026-12-27T15:49:37Z`
- **Run ID**: `RUN-20261227-001`

## 8. Delivery

Gate 2 approved delivery through a pull request from factory/spec-005 to main. Merge and release are separate decisions.
