# FigCraft Visual Design & Frozen Specification (`FIGMA_SPEC.md`) — WhatsFork

**Pipeline Stage:** 10/15 — Design Approval & Specification Freeze (**FROZEN**)  
**App:** WhatsFork (`com.whatsfork.app`)  
**Visual & Prototype Artifact:** `whatsfork_figcraft.html` (Light, Dark, and `#000000` AMOLED themes)  
**Scope:** Part A (Stage 8 High-Fidelity Visual Design) + Part B (Stage 9 Interactive Prototype) + Part C (Stage 10 Design Approval Audit & Implementation-Ready Frozen Handoff).  
**Freeze Rule:** Design is **FROZEN** as of 2026-12-02. Zero Kotlin/Compose UI code may deviate from this specification without explicit written justification and an update to `FIGMA_SPEC.md`.

---

## Part A: High-Fidelity Screen Specifications (Stage 8)
- **Reference Bottom Bar Applied:** `56dp` floating pill (`Chats` · `Status` · `Settings`) where only the active tab displays its icon + label inside a tonal pill while inactive tabs remain text-only, paired with a detached `56dp` circular FAB (`+` on Chats, `✎` on Status, hidden on Settings).
- **Screens Covered:** `AppLockGate`, `RiskDisclosureScreen`, `DeviceLinkingScreen`, `ChatsRoot`, `ChatDetailScreen`, `SearchScreen`, `ContactPicker`, `StatusRoot`, `SettingsRoot`, and Settings sub-screens (`ConnectionDiagnosticsScreen`, `NotificationSettingsScreen`, `PrivacySettingsScreen`, `StorageSettingsScreen`, `AppearanceSettingsScreen`, `AboutRisksScreen`).

---

## Part B: Interactive Prototype (Stage 9)

### Connected Flows & Live Interactions Verified
1. **Onboarding & Gate Flow:** `RiskDisclosureScreen` checkbox gates `Continue to Linking` → `DeviceLinkingScreen` (`8-Digit Code` | `QR Code` toggle, `Copy Code` toast, `Simulate Link Success`, and `14-Day LoggedOut` archive-preserved banner + `Clear local history`).
2. **Root Navigation & Scroll Compaction:** Clicking `Chats`, `Status`, or `Settings` morphs the active tonal pill and context FAB; scrolling `ChatsRoot` triggers `0.86x` Safari-style compaction while keeping all labels readable.
3. **Messaging, Outbox & E2EE States (`ChatDetailScreen`):**
   - Live composer sends messages (`PENDING` ⏱ → `SENT` ✓ → `READ` ✓✓, or `FAILED` `!` when Offline is toggled).
   - Tapping `FAILED` opens the `ModalBottomSheet` with working **Retry** and **Delete**.
   - Tapping `UndecryptableMessage` simulates in-place retry resolution.
   - Tapping the media thumbnail simulates Go AES-256-CBC streaming decrypt (`0%` → `100%`).
   - `⋮` / bubble tap opens the anchored `22dp` floating context menu with expandable `React` submenu (`👍 ❤️ 😂 🔥`).
4. **1:1 Predictive Back Scrubber:** Live `0%–100%` scrubber transforms sub-screens (`translationX`, `scale`, `cornerRadius`, `alpha`) and commits at `>=36%`.
5. **Accessibility & Failure Simulations:** Live toggles for `200%` font scale, `Reduced Motion`, `Offline Mode`, `405 ClientOutdated`, `HistorySync` replay, and `Biometric App Lock`.

---

## Part C: Stage 10 Design Approval & Frozen Specification

### 1. Cross-Artifact Audit Matrix

| Audit Dimension | Verification Result | Evidence / Alignment |
| :--- | :--- | :--- |
| **PRD Alignment (`PRD.md`)** | **PASS** | Pure On-Device `.aar` v1 scope preserved; v2 Hybrid/Tailscale/UnifiedPush cleanly deferred; `HistorySync`, Room outbox, Coil media cache, and `ForegroundService` diagnostics all represented. |
| **UX Audit Closure (`UX_AUDIT.md`)** | **PASS (0 Critical / 0 High Open)** | All 14 findings (F1–F14) mapped to concrete UI/states; all 4 Critical (F1–F4) and 3 High (F5–F7) findings verified interactive in `whatsfork_figcraft.html`. |
| **Information Architecture (`USER_FLOWS.md`)** | **PASS** | Strict 3-destination root dock (`Chats` · `Status` · `Settings`), zero hamburger drawer, zero Contacts root tab; all sub-screens reachable via defined entry points. |
| **Design System (`DESIGN_SYSTEM.md`)** | **PASS** | Zero gradients; Light, Dark, and `#000000` AMOLED fallback palettes; `324dp` zero-sum dock rail + `56dp` floating pill/FAB geometry; `20dp`/`4dp` grouped Settings pills; `MotionScheme.expressive()` + `spring(0.95f, 920f)`. |
| **Accessibility & Themes** | **PASS** | `48dp` minimum touch targets, TalkBack semantics defined per element, `>=4.5:1` / `>=3:1` contrast, `200%` font-scale wrapping, and `Reduced Motion` fallback verified. |
| **Scope Creep Check** | **PASS** | Zero unapproved features added. |

#### UX Audit Findings Closure Summary (Pre-Build Design Verification)
- **Critical (F1–F4):**
  - `F1` Single-device pairing: `8-Digit Code` default tab + `Copy Code` + step-by-step instructions in `DeviceLinkingScreen`.
  - `F2` Ban/ToS disclosure: Non-dismissible `RiskDisclosureScreen` checkbox gate + `AboutRisksScreen` in Settings.
  - `F3` `UndecryptableMessage`: Calm M3 placeholder bubble with tap-to-retry & timeout state in `ChatDetailScreen`.
  - `F4` 14-day `LoggedOut`: Wipes Signal store only, preserves Room archive, routes to `DeviceLinkingScreen` with banner + confirmed `Clear local history`.
- **High (F5–F7):**
  - `F5` Background delivery: `ConnectionDiagnosticsScreen` with `Connected` / `Reconnecting` / `Stopped` status, battery exemption CTA, OEM keep-alive guide, and `<=5s` / `<=15s` / `0%` soak targets.
  - `F6` `HistorySync` opacity: Non-blocking `LinearProgressIndicator` with live chat/message counts at top of `ChatsRoot`.
  - `F7` `405 ClientOutdated`: Dedicated actionable banner pausing backoff with update CTA.
- **Medium & Low (F8–F14):** Covered across `NotificationSettingsScreen` (split channels), `StorageSettingsScreen` + Coil progress, 5-state outbox icons + Retry/Delete sheet, A11y rules, `AppLockGate` + `PrivacySettingsScreen`, unsupported-feature copy, and empty/first-run/edited/deleted/reaction states.

---

### 2. Outstanding Issue Register

| ID | Item | Severity | Status | Notes |
| :--- | :--- | :---: | :--- | :--- |
| `SPEC-01` | `MediaViewerOverlay`, `ChatInfoScreen`, `ArchivedChatsScreen`, `StatusViewerOverlay`, `StatusComposerScreen` | **Low** | Documented in Spec | Layout/token/state specs frozen below in Section 3; reuse `ChatDetailScreen` / `ChatsRoot` / `StatusRoot` primitives in Stage 11. |
| `SPEC-02` | Actual device/emulator TalkBack, 24h OEM idle soak, and `whatsmeow` `.aar` JNI integration | **QA (Stage 12–15)** | Scheduled | Cannot be measured in HTML prototype; gated on Stage 12–15 physical/emulator verification. |

*Zero Critical or High unresolved design issues remain.*

---

### 3. Implementation-Ready Frozen Screen Specifications

All screens use `enableEdgeToEdge()`, `statusBarsPadding()`, `navigationBarsPadding()`, and `imePadding()` where applicable, with `MaterialTheme.colorScheme` (Dynamic Color primary; Light/Dark/AMOLED `#000000` fallbacks) and `MaterialTheme.typography`.

1. **`AppLockGate` (Conditional Security Gate)**
   - **Purpose:** Blocks app content when Biometric/PIN lock is enabled (F12).
   - **Layout & Components:** Centered lock icon (`48dp`), `headlineMedium` title, `Button` (`Unlock with Biometrics` / PIN fallback).
   - **States & Motion:** Locked → BiometricPrompt → Unlocked (`fadeOut(120ms)`). `FLAG_SECURE` enabled on window when active.

2. **`RiskDisclosureScreen` (First-Run Gate)**
   - **Purpose:** Mandatory Ban/ToS & capability disclosure before linking (F2, F13).
   - **Layout & Components:** `16dp` outer padding, `headlineMedium` title (`Before You Link`), `16dp` `errorContainer` Ban/ToS warning card, `surfaceContainerLow` "What WhatsFork Supports" card, `Checkbox` (`min 48dp` target) + `Button` (`Continue to Linking`).
   - **Interaction:** `Continue` disabled until checkbox is checked; no skip path.

3. **`DeviceLinkingScreen` (Pairing & `LoggedOut` Recovery)**
   - **Purpose:** Links companion device via 8-digit code or QR (F1) and handles 14-day `LoggedOut` (F4).
   - **Layout & Components:** Conditional `16dp` `LoggedOut` archive-preserved banner + `OutlinedButton` (`Clear local history` → `AlertDialog`), `SingleChoiceSegmentedButtonRow` (`8-Digit Code` | `QR Code`), `20dp` pairing card (`Copy Code` `FilledTonalButton` or `220dp` QR frame), step-by-step instructions, and just-in-time notification permission rationale.
   - **Navigation:** Link Success → `ChatsRoot` (clears onboarding back stack).

4. **`ChatsRoot` (Tab 1 — Main Shell)**
   - **Purpose:** Primary conversation list with non-blocking sync & protocol status.
   - **Layout & Components:** Floating pill top chrome (`WhatsFork` title + Search icon pill `48dp`), conditional `HistorySync` `LinearProgressIndicator` card (F6) or `405 ClientOutdated` banner (F7), `LazyColumn` of `ChatRow`s (`48dp` avatar, `titleMedium` name, `bodyMedium` 1-line preview, `labelSmall` timestamp, `primary` unread pill), `Archived` row, and `ZeroSumMorphingDock` (`Chats` active tonal pill + `Status` + `Settings`) + detached `56dp` circular `New Chat` FAB.
   - **Responsive & Motion:** `0.86x` scroll compaction on dock (`spring(0.95f, 920f)`). `WindowSizeClass >= 600dp` uses `ListDetailPaneScaffold` with `ChatDetailScreen`.

5. **`ChatDetailScreen` (Conversation & Composer)**
   - **Purpose:** E2EE messaging, outbox durability, media decryption, and reactions (F3, F9, F10, F13, F14).
   - **Layout & Components:** Floating pill top bar (`←` `52dp` capsule, center contact pill `204dp` with `titleMedium` name + presence, `⋮` `52dp` capsule), `LazyColumn` (`reverseLayout = true`) of `WhatsForkMessageBubble`s (`20dp` outer / `6dp` inner cluster radii; `primaryContainer` outgoing / `surfaceContainerLow` incoming; 5-state receipt icons; `UndecryptableMessage` placeholder; Coil media card with `CircularProgressIndicator`; unsupported call system pill), and `52dp` pill composer (`Attach`, `TextField`, `Send`).
   - **Interactions:** Tap `FAILED` → `ModalBottomSheet` (Retry / Delete); long-press / tap bubble → `CascadingContextMenu` (`22dp` card + elevated `React` submenu, `HapticFeedbackType.TextHandleMove`); `PredictiveBackHandler` 1:1 scrub (`>=36%` commits pop).

6. **`SearchScreen` & `ContactPicker` (Chats Sub-Screens)**
   - **Purpose:** Full-text Room message/chat search and new conversation creation.
   - **Layout & Components:** Floating pill search bar (`←` + `TextField` + clear), `FilterChip` row (`All`, `Unread`, `Media`, `Groups`), `LazyColumn` results (`min 48dp` rows). `PredictiveBackHandler` pops to `ChatsRoot`.

7. **`MediaViewerOverlay` & `ChatInfoScreen` (Detail Sub-Screens)**
   - **Purpose:** Fullscreen Coil image/video viewer and per-chat metadata (mute, disappearing/E2EE info, media grid).
   - **Layout & Components:** Edge-to-edge dark scrim (`#000000`) with floating `←` pill for `MediaViewerOverlay`; `20dp`/`4dp` grouped pill rows for `ChatInfoScreen`.

8. **`ArchivedChatsScreen` (Chats Sub-Screen)**
   - **Purpose:** Houses archived conversations without cluttering `ChatsRoot`.
   - **Layout & Components:** Floating `←` pill + `Archived` title pill, `LazyColumn` of `ChatRow`s with swipe/long-press unarchive.

9. **`StatusRoot`, `StatusViewerOverlay` & `StatusComposerScreen` (Tab 2)**
   - **Purpose:** View and post 24-hour status updates (F13, F14).
   - **Layout & Components:** Floating pill header (`Status`), grouped `My Status`, `Recent Updates` (`2.5dp` `statusRingUnviewed`), `Viewed Updates` (`1.5dp` `statusRingViewed`), detached `56dp` circular `New Status` FAB, and `ZeroSumMorphingDock`. `StatusViewerOverlay` renders segmented progress bars + tap-left/right navigation; `StatusComposerScreen` provides text/media status creation.

10. **`SettingsRoot` & 6 Grouped Sub-Screens (Tab 3)**
    - **Purpose:** 6 icon-led grouped `20dp`/`4dp` pill sections matching Google Messages M3E:
      1. `ConnectionDiagnosticsScreen` (F5, F7): Live `Connected` / `Reconnecting` / `Stopped` chip, `.aar` protocol version, battery optimization exemption CTA, OEM keep-alive guide, `BOOT_COMPLETED` status.
      2. `NotificationSettingsScreen` (F8): Split channel links (`Messages` high-importance vs. `Background Connection` silent) + warning before disabling connection channel.
      3. `PrivacySettingsScreen` (F4, F12): Biometric/PIN App Lock toggle, Lock-screen content (`Full` / `Sender only` / `Hidden`), `Unlink Device`, and confirmed `Clear local history` `AlertDialog`.
      4. `StorageSettingsScreen` (F9): App-private Go-decrypted media cache breakdown + `Clear Cache` action.
      5. `AppearanceSettingsScreen` (F11): Theme (`Dynamic` / `Light` / `Dark` / `AMOLED #000000`) and `Reduced Motion` override.
      6. `AboutRisksScreen` (F2, F13): Persistent Ban/ToS disclosure and "What WhatsFork Supports" reference.

---

## Exit Criteria Met (Stage 10)
- Full audit completed across `PRD.md`, `UX_AUDIT.md`, `USER_FLOWS.md`, `DESIGN_SYSTEM.md`, and `whatsfork_figcraft.html`.
- **0 Critical** and **0 High** unresolved design issues; all 14 UX Audit findings accounted for.
- Screen-by-screen frozen specifications documented above.
- **Design Status:** **FROZEN**.
- **Next Required Step:** **Stage 11/15 — Jetpack Compose Implementation** (creating `IMPLEMENTATION_STATUS.md` and implementing the Android + Go `whatsmeow` bridge project screen-by-screen).
