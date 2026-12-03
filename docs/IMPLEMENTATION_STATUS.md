# Implementation & Verification Status (`IMPLEMENTATION_STATUS.md`) — WhatsFork

**Pipeline Stage:** 11/15 — Jetpack Compose Implementation  
**App:** WhatsFork (`com.whatsfork.app`)  
**Stack:** Pure Jetpack Compose (zero XML UI layouts, `viewBinding = false`), `compileSdk = 37`, AGP `9.5.1`, Gradle `9.6.0`, Kotlin `2.2.20`, `compose-bom = 2026.11.01`, `navigation-compose = 2.10.2`, `activity-compose = 1.13.0`, Room `2.7.2`, Coil `3.2.0`, Go `whatsmeow` (`gomobile` `.aar`).

---

## Stage 11: Build & Module Inventory

### 1. Build & CI Configuration
- `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`
- `app/build.gradle.kts` (`compileSdk = 37`, `minSdk = 29`, `targetSdk = 37`, `viewBinding = false`, R8 Full Mode `isMinifyEnabled = true`, `isShrinkResources = true`)
- `app/proguard-rules.pro` (targeted `com.whatsfork.bridge.**` keep rules only)
- `.github/workflows/build.yml` (Go `gomobile` `.aar` build + Gradle `assembleDebug`)

### 2. Go `whatsmeow` Bridge (`go-bridge/`)
- `go-bridge/go.mod`, `go-bridge/proto/bridge.proto`, `go-bridge/bridge.go`, `go-bridge/build_aar.sh`
- Minimal JNI surface: `Connect`, `Disconnect`, `SendCommand`, `EventCallback.OnEvent`
- Streaming 500-message `HistorySync` chunking, `ClientOutdated (405)` backoff pause, `LoggedOut` event, `UndecryptableMessage` event, and AES-256-CBC + HMAC-SHA256 `StreamDecryptMedia`

### 3. Data, Bridge & Background Service (`app/src/main/java/com/whatsfork/app/`)
- `bridge/WaBridge.kt`: `WhatsmeowBridgeClient` + `MutableSharedFlow<WaEvent>` + `ConnectionState`
- `data/db/Entities.kt`, `Daos.kt`, `WhatsForkDatabase.kt`: Room DB with 5-state `OutboxStatus`, `insertHistoryChunk` 500-message `@Transaction` batching, `UndecryptableMessage` timeout/resolution
- `data/preferences/UserPrefsRepository.kt`: DataStore preferences (`riskAcknowledged`, `isLinked`, `loggedOutBannerVisible`, `appLockEnabled`, `lockScreenContentMode`, `themeMode`, `reducedMotion`)
- `data/repository/SyncRepository.kt`: Outbox flushing, `LoggedOut` Signal-store-only wipe (preserving Room archive), `clearLocalHistory()`, decrypted media cache management
- `service/WhatsForkForegroundService.kt` + `BootReceiver`: `remoteMessaging` foreground service, `ConnectivityManager.NetworkCallback`, split `Background Connection` (silent) vs. `Messages` (`MessagingStyle` + `RemoteInput`) notification channels

### 4. Material 3 Expressive UI & Frozen Screens (`ui/`)
- `ui/theme/`: `Color.kt` (Light, Dark, AMOLED `#000000` + semantic tokens), `Type.kt`, `Shape.kt` (`20dp`/`4dp` grouped pills, `20dp`/`6dp` clustered bubbles, `22dp` menus), `Theme.kt` (`MotionScheme.expressive()` / `MotionScheme.standard()`, Dynamic Color, `LocalReducedMotion`)
- `ui/components/`: `ZeroSumMorphingDock.kt` (`324dp` zero-sum rail, reference floating pill bar + detached `56dp` FAB, `0.86x` scroll compaction, `1:1` `PredictiveBackHandler` lerp), `FloatingPillChrome.kt`, `CascadingContextMenu.kt` (`22dp` floating card + elevated `React` submenu), `WhatsForkMessageBubble.kt`
- `ui/screens/`: `OnboardingScreens.kt` (`AppLockGate`, `RiskDisclosureScreen`, `DeviceLinkingScreen`), `ChatsScreens.kt` (`ChatsRoot`, `SearchScreen`, `ContactPickerScreen`, `ArchivedChatsScreen`), `ChatDetailScreen.kt` (`ChatDetailScreen`, `MediaViewerOverlay`, `ChatInfoScreen`), `StatusScreens.kt` (`StatusRoot`, `StatusViewerOverlay`, `StatusComposerScreen`), `SettingsScreens.kt` (`SettingsRoot` + all 6 sub-screens)
- `ui/WhatsForkApp.kt` + `MainActivity.kt`: `enableEdgeToEdge()`, `FLAG_SECURE`, `BiometricPrompt`, `ListDetailPaneScaffold` (`>=600dp`), `PredictiveBackHandler`
- `app/src/test/java/com/whatsfork/app/DockSpecTest.kt`: Unit tests for `324dp` zero-sum dock invariant and Predictive Back lerp

---

## Verification Status (Stage 11)
- **Structural & Static Checks:** Verified zero XML layout files (`res/layout/` absent), `viewBinding = false`, `compileSdk = 37`, and complete file/package integrity across all Kotlin, Go, Protobuf, and Gradle sources.
- **Not Executed in Container:** Live `gradle assembleDebug` / `gomobile bind` / Android emulator instrumentation tests were not run in this VM because `gradle`, `go`, `gomobile`, and Android SDK `platforms/` are not installed in the container environment. Execute `.github/workflows/build.yml` or local Android Studio / Termux Gradle build before Stage 12 Visual QA.

**Next Required Step:** **Stage 12/15 — Visual QA** (capturing device/emulator screenshots across Light/Dark/AMOLED and comparing against `whatsfork_figcraft.html` & `FIGMA_SPEC.md`).

---

## Stage 12: Visual QA — Blocked Pending Screenshots

**Status:** **Blocked (Cannot Self-Approve Without Actual Screenshots)**  
**Reason:** This container lacks `gradle`, `go`, `gomobile`, Android SDK `platforms/`, and an Android emulator/device, so no APK was compiled and no device/emulator screenshots were captured.

### Required Screenshot Matrix (To Capture & Compare Against `whatsfork_figcraft.html` / `FIGMA_SPEC.md`)
| Screen / State | Light | Dark | AMOLED `#000000` | Compact (`<600dp`) | Expanded (`>=600dp`) |
| :--- | :---: | :---: | :---: | :---: | :---: |
| `RiskDisclosureScreen` & `DeviceLinkingScreen` (`8-Digit Code` + `LoggedOut`) | [ ] | [ ] | [ ] | [ ] | [ ] |
| `ChatsRoot` (`HistorySync` + `405` banners + `0.86x` scrolled dock + FAB) | [ ] | [ ] | [ ] | [ ] | [ ] |
| `ChatDetailScreen` (`PENDING`/`READ`/`FAILED` + `Undecryptable` + `22dp` context menu) | [ ] | [ ] | [ ] | [ ] | [ ] |
| `StatusRoot` & `SettingsRoot` + `ConnectionDiagnosticsScreen` (bottom-dock heading) | [ ] | [ ] | [ ] | [ ] | [ ] |
| Edge-to-edge `statusBars`/`navigationBars`/`imePadding` & `200%` font scale | [ ] | [ ] | [ ] | [ ] | [ ] |

---

## Stage 13: UX & Accessibility Testing — Blocked Pending Device/Emulator Run

**Status:** **Blocked (Test Suite Written; Execution Pending Device/Emulator)**  
**Deliverable Added:** `app/src/androidTest/java/com/whatsfork/app/WhatsForkAccessibilityAndFlowTest.kt`

### Untested Scenarios (Not Marked Passed)
| Scenario / Check | Test Coverage | Execution Status |
| :--- | :--- | :--- |
| Risk disclosure gate & single-device `8-Digit Code` pairing (F1, F2) | `WhatsForkAccessibilityAndFlowTest` | [ ] Not run (no Android SDK/emulator in VM) |
| `14-Day LoggedOut` archive preservation & `Clear local history` dialog (F4) | `WhatsForkAccessibilityAndFlowTest` | [ ] Not run |
| `FAILED` outbox Retry/Delete sheet & `UndecryptableMessage` semantics (F3, F10) | `WhatsForkAccessibilityAndFlowTest` | [ ] Not run |
| `ZeroSumMorphingDock` `48dp` touch targets & tab semantics (F11) | `WhatsForkAccessibilityAndFlowTest` | [ ] Not run |
| TalkBack-only send-message flow, Accessibility Scanner, `200%` font scale & Reduced Motion | Manual + Accessibility Scanner | [ ] Not run |

---

## Stage 14: Performance Optimisation — Blocked Pending Release Profiling Baseline

**Status:** **Blocked (Cannot Profile or Optimize Without Measured Baseline)**  
**Guardrail:** Per Stage 14 rules, no speculative optimizations are applied without Profiler/Macrobenchmark measurements on a Release build (`isMinifyEnabled = true`, `isShrinkResources = true`).

### Required Measurements (To Capture on Physical Device / Benchmark Build)
| Area | Metric / Tool | Target | Status |
| :--- | :--- | :--- | :---: |
| **Cold / Warm Startup** | Macrobenchmark `StartupTimingMetric` + `ReportDrawnWhen` | Verify Startup Profile `"startup": true` in `r8.json`, Baseline Profile `< 1.5 MB` | [ ] Not measured |
| **Scroll & Dock Jank** | Macrobenchmark `FrameTimingMetric` (`P50–P99` `frameOverrunMs`) + Perfetto Composition Tracing | Zero jank during `ChatsRoot` `0.86x` dock compaction & `ChatDetailScreen` reverse scroll | [ ] Not measured |
| **Large `HistorySync`** | Android Studio Profiler (Memory / CPU) on 50k+ messages | No main-thread blocking, zero OOM with 500-msg Room transactions (Finding 6) | [ ] Not measured |
| **24h Idle Soak & Battery** | `dumpsys batterystats` + 3 OEM profiles | `<=5s` active delivery, `<=15s` Wi-Fi ↔ 4G/5G reconnect, `0%` missed messages, `~2–4%/day` battery (Finding 5) | [ ] Not measured |

---

## Stage 15: Regression Testing & Release Verification — Blocked Pending Build & Device Verification

**Status:** **Blocked — Pending Go `.aar`, Gradle Build, Test Logs, and APK Installation Verification**  
**Guardrail:** Release readiness cannot be approved without an actual compiled APK, unit/instrumentation test logs, and live verification of critical journeys on a running device/emulator.

### Release Readiness Checklist
| Gate | Required Evidence | Status |
| :--- | :--- | :---: |
| **1. Go `whatsmeow` `.aar`** | `cd go-bridge && bash build_aar.sh` producing `app/libs/whatsmeow-bridge.aar` | [ ] Not built in VM |
| **2. Unit & Instrumentation Tests** | `./gradlew testDebugUnitTest connectedDebugAndroidTest` (`DockSpecTest`, `WhatsForkAccessibilityAndFlowTest`) | [ ] Not executed |
| **3. APK Build & Installation** | `./gradlew assembleRelease` + `adb install` verification on device (e.g. Pixel / GrapheneOS) | [ ] Not built / installed |
| **4. Critical Journeys (UX Audit F1–F14)** | Live E2EE pairing (`8-Digit Code`), `HistorySync`, outbox `PENDING`→`READ`/`FAILED`, `405` pause, `14-Day LoggedOut`, `remoteMessaging` reboot recovery | [ ] Not verified live |
| **5. Visual, A11y & Perf Gates (Stages 12–14)** | Screenshots, Accessibility Scanner/TalkBack pass, Macrobenchmark Release baseline | [ ] Pending Stages 12–14 |
