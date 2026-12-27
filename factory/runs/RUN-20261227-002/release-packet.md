# SPEC-006 gesture and Float-mode review

## 1. Summary
Two original failures were reproduced and fixed. A reversed two-finger scroll emitted a right-click, and a 350 ms hold emitted a middle-click. Both surfaces now use pointer uptime and remember whether any contact reached the 25 px limit. Swipe motion comes from a stable group of three or four fingers.

## 2. Acceptance criteria
The [receipt](verification-passed.json) maps all six criteria to local evidence. [Gate 1](gate1-approved.json) covers implementation only.

## 3. Automated verification
The targeted suite passed 30 tests. The full debug build and all 86 JVM tests passed, with no skips. Six Python contracts and the sync check passed. The SDK XML version warning remains. [Baseline failures](traces/baseline.json) and [isolated regression checks](traces/mutation.json) cover all eight new tests. The isolated copy used original gesture code with altered swipe and window cutoffs, a horizontal tie-break and disabled tap and haptic guards removed.

## 4. Adversarial review and remediation
Independent review and QA approved the local scope. The existing P-04 layout and inset logic is unchanged.

### Patch Risk & Blast Radius
**Medium.** Gesture classification affects both touchpads. Per-finger excursion can suppress a tap even if opposing motions cancel. Desktop permission, physical vibration and actual Chromebook event routing were not exercised. Hardware observation requires separate authorization. No new permissions or transport changes.

## 5. Efficiency
Local Gradle, Robolectric and standard-library Python checks. No new dependencies.

## 6. Linear walkthrough and key trade-offs
TouchpadSurface collects contact positions and event times. GestureTracker remembers when a contact crosses the tap limit, accumulates net movement for the peak group and holds its swipe through staggered lift. The engine still chooses the mapped action. Tests cover timing, density, cancellation, disabled actions, feedback and resize transitions. Keeping pixel thresholds avoids an unmeasured sensitivity change. Wall-clock timing and net displacement alone failed the baseline traces.

## 7. Spec delta and public docs reconciliation
README documents tap and swipe boundaries and manual Float behavior. No scope changes. Physical ChromeOS evaluation remains separate.

## 8. Lessons
Reused the SPEC-004 test host configuration. No factory rule changes.

## 9. Rollback
Revert the scoped commit, then rerun the targeted and full suites. No stored settings or migration changes.

## 10. Decision
Approve committing scoped changes and evidence, pushing factory/spec-006 to toaster42/GlidePad and opening a PR into main. Exclude the active lock and unrelated audit log. No merge, tag, publication or device access.

---

# Gate 2 review for SPEC-006

Awaiting human approval.

Approval mode standard
Delivery scope {"steps": []}
Repository .

Run RUN-20261227-002 from f2c6b3d6851c1a5bd1c4e8cf28c93ea84806b1c8
Approved spec factory/specs/SPEC-006-gesture-thresholds-and-float-tests.md
Worktree digest 1706c4da4095a1f77a15c5426522c0d755e8d5c9b609512921035f7717882969

## Completed tasks
- surface Synthetic boundary and reversal failures reproduced, fixed and verified. README updated.
- window Continuous resize and IME dismissal tests passed and caught altered cutoff
- actions Swipe, tap and haptic tests passed and detected broken guards and diagonal routing

## Verification
See [receipt](verification-passed.json).
- .\gradlew.bat --no-daemon :app:testDebugUnitTest --tests "*TouchpadSurfaceUiTest" --tests "*MainLayoutFrameUiTest" --tests "*TouchpadEngineTest" --tests "*HapticFeedbackHelperTest" (exit 0)
- .\gradlew.bat --no-daemon :app:assembleDebug :app:testDebugUnitTest (exit 0)
- python -B tools/sync_receivers.py --check (exit 0)
- python -B -m unittest discover -s tests -p test_receiver_contracts.py (exit 0)
- git diff --check (exit 0)
- AC-1 passed. Compose injected time and distance boundaries at 1x and 2x passed.
- AC-2 passed. Reversed scroll, previous cursor motion, staggered lift and replacement cancellation passed.
- AC-3 passed. Direction, tie, settings, press/release and recording vibrator assertions passed.
- AC-4 passed. Both surfaces and resize/shortcut matrix passed.
- AC-5 passed. DEF-001 and IME dismissal at 470 dp passed. Window and inset code unchanged.
- AC-6 passed. README updated. Local JVM evidence only. No device observations.

## Changes
~~~
 M README.md
 M app/src/main/java/com/example/ui/components/TouchpadSurface.kt
 M app/src/test/java/com/example/TouchpadEngineTest.kt
 M app/src/test/java/com/example/ui/MainLayoutFrameUiTest.kt
 M app/src/test/java/com/example/ui/TouchpadSurfaceUiTest.kt
 M factory/knowledge/ROADMAP.md
?? app/src/main/java/com/example/engine/GestureTracker.kt
?? app/src/test/java/com/example/HapticFeedbackHelperTest.kt
?? factory/runs/.active_run
?? factory/runs/RUN-20261227-002/
?? factory/runs/audit.jsonl
?? factory/specs/SPEC-006-gesture-thresholds-and-float-tests.md

 README.md                                          |   6 +-
 .../com/example/ui/components/TouchpadSurface.kt   | 118 +++++-----------
 .../test/java/com/example/TouchpadEngineTest.kt    |  51 +++++++
 .../java/com/example/ui/MainLayoutFrameUiTest.kt   | 122 +++++++++++++++++
 .../java/com/example/ui/TouchpadSurfaceUiTest.kt   | 149 +++++++++++++++++++++
 factory/knowledge/ROADMAP.md                       |   2 +-
 6 files changed, 361 insertions(+), 87 deletions(-)

~~~
