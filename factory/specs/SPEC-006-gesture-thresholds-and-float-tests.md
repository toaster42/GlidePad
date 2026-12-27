# SPEC-006: Gesture thresholds and ChromeOS Float-mode tests

- **Status**: `shipped`
- **Target Project**: `.`
- **Owner / Requester**: `toaster42`
- **Created**: `2026-12-27`
- **Track**: feature

## 1. Goal and decision

Make three- and four-finger gestures predictable on the main and floating touchpads. Prevent a scroll or swipe that reverses direction from ending in a tap. Keep the existing window policy. These are proposed outcomes based on source review. No device reproduction has been established.

**Recommended Gate 1 scope.** Characterize current thresholds first. Preserve the numeric cutoffs and settings, use monotonic event time, and suppress accidental taps after a movement excursion. Add resize, keyboard and haptic regression coverage. Defer density-based retuning until comparable device traces exist. Switching 80 px to 80 dp would double the physical pixel requirement on a 2x display.

### Roadmap Alignment Check
- **Roadmap File**: `factory/knowledge/ROADMAP.md`
- **Matches Existing Roadmap Item?**: Yes, Now #3, SPEC-006
- **Classification**: `roadmap_feature`
- **Roadmap Spec Number Adjustment**: None

### Public Docs & Project Page Impact

Review the gesture and Float-mode sections of `README.md` for the proposed release behavior. No receiver, network, protocol, version, permission or packaging changes. Keep SPEC-005 delivery independent. Local origin/main at f2c6b3d already contains PR #7.

## 2. Evidence and risks

Paths below are relative to `app/src/main/java/com/example/`.

| Source | Current behavior | Gap to exercise |
|---|---|---|
| `ui/components/TouchpadSurface.kt`, lines 77–166 | Uses wall time, peak finger count and net displacement from accumulated per-event mean deltas. On final lift, a tap requires under 350 ms and under 25 px. A swipe candidate needs at least three fingers and over 80 px. | Returning near the start can erase evidence of motion. One- or two-finger movement can also contribute to a later multi-finger swipe. |
| `engine/TouchpadEngine.kt` | Three fingers support four directions. Four fingers support horizontal only. Equal axis magnitudes take the vertical branch. Mappings and enabled settings determine the action. | Check callback counts as well as direction, including disabled and unmapped cases. |
| `ui/layout/WindowLayoutPolicy.kt` and `FloatModeController.kt` | Auto Float if both width < 600 dp and height < 480 dp, or either side < 320 dp. Otherwise expanded at width >= 600 dp and compact below. Overrides survive until the automatic Float decision flips. | Existing unit tests cover individual boundaries. Add continuous resize and input sequences through the actual Compose host. |

## 3. Proposed implementation and tests

First replay synthetic pointer events against current behavior. Extract only the gesture decision state needed for deterministic Kotlin tests. Use pointer uptime from first contact to final lift, maximum displacement from the start for tap eligibility, and net displacement for swipe direction. Track swipe movement only during a stable group of three or four contacts. On a change of group, do not inherit earlier cursor or scroll motion. Preserve an already completed swipe candidate during staggered lift. Dispatch at most once on final lift. Cancel and clear state if the surface leaves composition.

### Acceptance criteria

- **AC-1**: Test 349, 350 and 351 ms at 24 px, then 24, 25 and 26 px at 349 ms. Only values strictly below both tap limits qualify. At 79, 80 and 81 px with three fingers, only 81 qualifies for swipe. A 25–80 px movement produces neither release action. Use synthetic timestamps without sleeps.
- **AC-2**: Replay a 40 px two-finger scroll returning to origin within 300 ms. Preserve scrolling with zero right-click packets. A 90 px single-finger move followed by two stationary added fingers must not fire a swipe. A completed 81 px three-finger swipe with staggered lift fires once. Cancel mid-gesture and verify the next touch starts cleanly.
- **AC-3**: Run mapped three-finger swipes in all directions, four-finger left/right, unsupported four-finger vertical and five-finger gestures. Test equal-axis 60/60 px movement, which exceeds 80 px diagonally. Expect three-finger down and no four-finger action. Verify disabled taps and NONE mappings remain silent. For a mapped desktop action assert one feedback request and no vibration with haptics OFF or a missing vibrator. Preserve click press/release pairs.
- **AC-4**: In a resizable Compose host run the matrix below without recreating the controller. Assert surface bounds, visible navigation, current screen restoration and override clearing. Repeat a tap and swipe on both surfaces. Resizing into Float during contact must not emit a phantom release action.
- **AC-5**: Preserve P-04 and both existing DEF-001 assertions. Measure the unpadded root, apply safeDrawing inside the child around MainLayoutFrame, and skip size updates while the IME is visible. On IME dismissal resolve the latest bounds. Configure the test host with the production edge-to-edge helper as recorded in the [SPEC-004 lesson](../lessons/raw/20261226-032924-16950f-testing-compose.json).
- **AC-6**: Reconcile the README with verified behavior. Record local automated results separately from any later ChromeOS observations. No claim of hardware validation without a recorded run.

### Float-mode matrix for later execution

| Sequence in dp | Expected result |
|---|---|
| 600×480 → 599×480 → 599×479 → 600×479 | Rail → bottom navigation → Float only → rail. |
| 900×320 → 900×319 → 900×320 | Expanded → Float → expanded. Repeat on the short width axis using 320×700 and 319×700. |
| 400×300 → Escape → 390×290 → 700×500 → 400×300 | Exit to compact, stay compact, expand, then automatically float again. |
| 800×600 → F → 700×500 → 400×300 → 800×600 | Manual Float persists through the first resize. Crossing the auto threshold clears the override. Final state is expanded. Ctrl+F must not toggle. |
| 891×411 with 48 dp top and bottom bars | Remain expanded even though the inner height is 315 dp. |
| 411×731 Keyboard → IME visible at 411×391 → IME closes at 411×731 | Keyboard stays mounted and no Float overlay appears. Repeat with final bounds 411×470 and expect Float only after dismissal. |

## 4. Verification plan and limits

Extend `TouchpadEngineTest`, `TouchpadSurfaceUiTest` and `MainLayoutFrameUiTest`. Reuse existing policy, controller and shortcut suites. Use fake action and feedback sinks. Compare event traces at 1x and 2x density, holding pixel motion constant first and then holding dp motion constant. Capture the first failing trace before changing behavior. Later run targeted JVM tests followed by the full Android debug build and JVM suite.

With separate device authorization, repeat the resize matrix on a windowed Chromebook using touchscreen and physical trackpad separately. Record model, ChromeOS/Android versions, density, window dp, input source, delivered pointer count, IME state, actions and feedback. If ChromeOS consumes a gesture, record it as unavailable to the app. Do not infer app recognition from OS navigation. Revert the gesture change if it suppresses valid taps or breaks scrolling. Keep independently useful regression coverage.

## 5. Decision

Gate 1 approved retaining the thresholds and suppressing accidental taps. Gate 2 approved delivery through a PR from factory/spec-006 into main. Merge, release and physical device checks remain separate.

## 6. Gate 1 Approval

- **Approved By**: `toaster42`
- **Approved At**: `2026-12-27T19:35:50Z`
- **Run ID**: `RUN-20261227-002`