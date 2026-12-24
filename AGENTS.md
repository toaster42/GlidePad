# GlidePad — Project Invariants

These invariants apply only to `GlidePad` (Android / Jetpack Compose / ChromeOS adaptive windowing).

## 1. Edge-to-Edge Window Size & Float Mode Measurement (`P-04`)

- **Measure un-padded window bounds**: Keep `WindowLayoutPolicy.resolve(...)` / `BoxWithConstraints` measurement on the un-padded root container before applying `WindowInsets.safeDrawing`; apply `.windowInsetsPadding(WindowInsets.safeDrawing)` only on an inner child `Box` wrapping `MainLayoutFrame`. Applying `safeDrawing` to the measuring `BoxWithConstraints` subtracts system bars and IME height from `maxHeight` and falsely forces `LayoutMode.FLOAT` on landscape phones.
- **Gate size updates while IME is visible**: Skip `viewModel.onWindowSize(...)` updates whenever `WindowInsets.ime.getBottom(LocalDensity.current) > 0` so opening the soft keyboard in portrait never triggers `LayoutMode.FLOAT` and unmounts `KeyboardScreen`.

## 2. Software Factory Workflow (Android Studio Agent Mode)

When working on `GlidePad` inside Android Studio's built-in Gemini Agent Mode:

- **Factory Ledger**: Use `../../factory/` (specs, runs, lessons, proposals) when opened inside the parent `Software Factory` workspace, or `./factory/` if standalone.
- **Available Skills**: Invoke `@factory-intake`, `@factory-stack-detect`, `@factory-orchestrator`, `@factory-qa-gate`, `@factory-release`, `@record-lesson`, and `@retro-synthesizer`.
- **Execution Engine**: Android Studio Agent Mode does not support `run_workflow`, `/swarm`, `invoke_subagent`, or `hooks.json`. Follow `@factory-orchestrator`'s **Single-Agent Sequential Mode** (`references/single-agent-mode.md`).
- **Mandatory Human Gates**:
  1. **Gate 1**: Never implement a new feature spec until `gate1-approved.json` or explicit user approval exists.
  2. **Gate 2**: Never run `git push`, `gh pr create`, or merge branches autonomously. Verify with `.\gradlew.bat :app:assembleDebug` and `.\gradlew.bat :app:testDebugUnitTest`, write `verification-passed.json` and `release-packet.md`, and wait for explicit Gate 2 approval.
  3. **Retro Gate**: Never edit factory skills or rules during a feature run; capture non-obvious lessons via `record-lesson` (`append_lesson.ps1`).
- **Bounded Fix Loops**: Cap review/QA remediation at 3 rounds; write `escalation-report.md` and stop if blocking defects remain.

