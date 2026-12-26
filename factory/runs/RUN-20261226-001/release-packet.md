# SPEC-004 Android modernization

## 1. Summary of changes
The app now reads the active Wi-Fi IPv4 address through ConnectivityManager. The host activity owns edge-to-edge setup, and four screens use the 12 matching AutoMirrored icons. Dokka receives explicit main sources and Android dependencies.

## 2. Acceptance criteria traceability
The [verification receipt](verification-passed.json) maps AC-1 through AC-6 to checks. [Gate 1](gate1-approved.json) identifies the approved spec.

## 3. Automated verification receipts
The debug build and 78 tests passed, including three new address tests and both DEF-001 inset tests. No Kotlin deprecation warnings appeared. Six Python files parsed. Dokka generated 527 HTML pages, including the index and getDeviceLocalIp. See the runner evidence below.

## 4. Adversarial review and remediation summary
The first run failed both DEF-001 tests. Moving window setup out of the theme left the test activity without edge-to-edge drawing. The test host now uses the same activity helper before setting content. All assertions remain intact. The first successful Dokka command left an empty output directory. Explicit source and classpath configuration addresses that gap.

### Patch Risk & Blast Radius
**Medium.** Changes affect address display, system bars, directional icons, and developer documentation. No new permissions, storage changes, protocol changes, or dependency upgrades. Seven API 37 emulator views covered all five screens, portrait IME, and landscape. The keyboard stayed mounted and landscape retained expanded navigation. The Settings navigation label is clipped in portrait and the landscape rail omits Settings on this viewport. The header shortcut remains available. Physical ChromeOS and VPN behavior were not tested. A VPN exposing Wi-Fi transport may return its tunnel address. Dokka's legacy adapter still warns, and the local SDK tools report an XML version mismatch.

## 5. Efficiency and cost
Local Gradle and emulator checks. No billing data available.

## 6. Linear walkthrough and key trade-offs
1. NetworkStreamManager checks the active transport, reads link addresses and selects the first assigned non-loopback IPv4. LocalIpTest covers mixed, unusable, absent and empty inputs. Scanning other transports would change the Wi-Fi-only contract.
2. MainActivity configures dark system bars before composition. Theme now supplies colors and typography only. MainLayoutFrameUiTest shares the host setup. Moving safeDrawing or changing IME measurement would violate P-04.
3. KeyboardScreen, MacrosScreen, SettingsScreen and VirtualPreviewScreen use the corresponding directional icons.
4. The app Gradle script supplies Dokka with the Kotlin source directory and Android debug classpath. Reverting the AGP DSL or upgrading plugins would expand scope.

## 7. Spec delta and public docs reconciliation
The test activity setup was an additional file change needed for AC-2. The VirtualPreviewScreen KDoc link now points to com.example.VirtualScreenState. No functional scope changes. The Dokka limitation is documented in the build script. README and public guides require no change.

## 8. Lessons captured
[Compose host window setup](../../lessons/raw/20261226-032924-16950f-testing-compose.json). No rule changes proposed.

## 9. Rollback plan
Revert the delivery commit and rerun the debug suite. No data migration required.

## 10. Gate 2 approval
Pending human approval to create factory/RUN-20261226-001, commit scoped changes and run evidence, push that branch to toaster42/GlidePad and open a PR into main. Exclude the active lock and unrelated audit log. Merge, tag and publication are outside this request.

---


# Gate 2 review for SPEC-004

Awaiting human approval.

Approval mode standard
Delivery scope {"steps": []}
Repository .

Run RUN-20261226-001 from 95a7b775df6fb5b274922eeaa952ab66c981c16d
Approved spec factory/specs/SPEC-004-android-modernization-and-deprecation-cleanup.md
Worktree digest 45e20a9560c0a4efd398026f4a4810f9b4693f656ac65e8243828d6d1f78ebe3

## Completed tasks
- network IPv4 helper and three focused tests inspected, standalone JUnit 3 passed
- ui 12 migrations verified and MainAppContent identical to HEAD
- docs Cached Dokka adapter inspected and legacy BaseExtension lookup documented

## Verification
See [receipt](verification-passed.json).
- .\gradlew.bat --no-daemon :app:compileDebugKotlin :app:assembleDebug :app:testDebugUnitTest (exit 0)
- .\gradlew.bat --no-daemon dokkaGenerateHtml (exit 0)
- python -c "import ast, pathlib; [ast.parse(p.read_text(encoding='utf-8'), filename=str(p)) for p in sorted(pathlib.Path('.').glob('*.py'))]" (exit 0)
- git diff --check (exit 0)
- AC-1 passed. ACCESS_NETWORK_STATE present. Active Wi-Fi transport and LinkProperties checked. Three LocalIpTest cases passed.
- AC-2 passed. Dark SystemBarStyle for both bars. MainAppContent identical to HEAD, including IME gate and safeDrawing. Layout tests passed. API 37 emulator screenshots show keyboard retained with IME and expanded landscape navigation.
- AC-3 passed. Compared added AutoMirrored references with expected multiset of 12 icons across four screens.
- AC-4 passed. compileDebugKotlin executed with zero Kotlin deprecation warnings.
- AC-5 passed. Dokka 2.1 legacy BaseExtension lookup on AGP 9 documented in app/build.gradle.kts. 527 HTML files including index and getDeviceLocalIp page. VirtualScreenState link resolved.
- AC-6 passed. Debug APK built. Unit results {'tests': 78, 'failures': 0, 'errors': 0, 'skipped': 0}. AST parsed all six root Python files.

## Changes
~~~
 M app/build.gradle.kts
 M app/src/main/java/com/example/MainActivity.kt
 M app/src/main/java/com/example/service/NetworkStreamManager.kt
 M app/src/main/java/com/example/ui/screens/KeyboardScreen.kt
 M app/src/main/java/com/example/ui/screens/MacrosScreen.kt
 M app/src/main/java/com/example/ui/screens/SettingsScreen.kt
 M app/src/main/java/com/example/ui/screens/VirtualPreviewScreen.kt
 M app/src/main/java/com/example/ui/theme/Theme.kt
 M app/src/test/java/com/example/ui/MainLayoutFrameUiTest.kt
 M factory/knowledge/ROADMAP.md
?? app/src/test/java/com/example/LocalIpTest.kt
?? factory/lessons/
?? factory/runs/.active_run
?? factory/runs/RUN-20261226-001/
?? factory/runs/audit.jsonl
?? factory/specs/SPEC-004-android-modernization-and-deprecation-cleanup.md

 app/build.gradle.kts                               | 13 ++++++-
 app/src/main/java/com/example/MainActivity.kt      | 10 +++++-
 .../com/example/service/NetworkStreamManager.kt    | 30 ++++++++--------
 .../java/com/example/ui/screens/KeyboardScreen.kt  | 26 +++++---------
 .../java/com/example/ui/screens/MacrosScreen.kt    | 16 ++++-----
 .../java/com/example/ui/screens/SettingsScreen.kt  | 18 +++++-----
 .../com/example/ui/screens/VirtualPreviewScreen.kt |  8 ++---
 app/src/main/java/com/example/ui/theme/Theme.kt    | 27 ++------------
 .../java/com/example/ui/MainLayoutFrameUiTest.kt   | 12 +++++--
 factory/knowledge/ROADMAP.md                       | 42 +++++++++++++---------
 10 files changed, 98 insertions(+), 104 deletions(-)

~~~
