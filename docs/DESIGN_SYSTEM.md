# Design System & Grayscale Wireframes (`DESIGN_SYSTEM.md`) — WhatsFork

**Pipeline Stage:** 7/15 — Design System  
**App:** WhatsFork (`com.whatsfork.app`)  
**Scope:** Part A (Stage 6 Grayscale Wireframes) + Part B (Stage 7 Material 3 Expressive Design System, Tokens, Component Catalogue, Motion, and Accessibility). *(No complete high-fidelity screens or Kotlin implementation code in Stage 7.)*

---

## Part A: Grayscale Wireframes (Stage 6 Summary)
*(Full screen-by-screen grayscale wireframes, component inventories, and state variations for `AppLockGate`, `RiskDisclosureScreen`, `DeviceLinkingScreen`, `ChatsRoot`, `ChatDetailScreen`, `MediaViewerOverlay`, `ChatInfoScreen`, `SearchScreen`, `ContactPicker`, `ArchivedChatsScreen`, `StatusRoot`, `StatusViewerOverlay`, `StatusComposerScreen`, `SettingsRoot`, and all 6 Settings sub-screens are locked in Stage 6.)*

---

## Part B: Material 3 Expressive Design System (Stage 7)

### 1. Theme Architecture & Color System
WhatsFork uses **Material 3 Dynamic Color** (`dynamicLightColorScheme` / `dynamicDarkColorScheme` on Android 12+) as the primary theme, with a crisp zero-gradient fallback palette (Light, Dark, and pure `#000000` AMOLED Dark) inspired by Google Messages.

#### Core Surface & Tonal Roles (Zero Gradients)
| Token | Light Fallback | Dark Fallback | AMOLED Dark | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `surface` | `#F8F9FA` | `#121316` | `#000000` | Screen background |
| `surfaceContainerLow` | `#F1F3F4` | `#1A1C20` | `#0D0E10` | Incoming message bubbles, grouped Settings rows |
| `surfaceContainer` | `#E8EAED` | `#22252A` | `#16181C` | Search bar, composer pill, dock background |
| `surfaceContainerHigh` | `#DCE1E8` | `#2B2F36` | `#1F2228` | Floating context menus, active dock capsule |
| `primary` | `#0B57D0` | `#A8C7FA` | `#A8C7FA` | Primary CTAs, active tab indicator, `New Chat` FAB |
| `primaryContainer` | `#D3E3FD` | `#0842A0` | `#0842A0` | Outgoing message bubbles, active chip fill |
| `onPrimaryContainer` | `#041E49` | `#D3E3FD` | `#D3E3FD` | Outgoing bubble text & receipt icons |
| `error` / `errorContainer` | `#B3261E` / `#F9DEDC` | `#F2B8B5` / `#8C1D18` | `#F2B8B5` / `#601410` | `FAILED` outbox badge, `405` banner, Ban/ToS warning |

#### Semantic WhatsFork Status Tokens
| Semantic Role | Light | Dark | Usage |
| :--- | :--- | :--- | :--- |
| `statusConnected` | `#146C2E` | `#6DD58C` | Connection dot & `Connected` pill in Diagnostics |
| `statusReconnecting` | `#B06000` | `#FFB74D` | `Reconnecting` dot & `HistorySync` accent |
| `statusOffline` | `#B3261E` | `#F2B8B5` | `Stopped` / `405 ClientOutdated` alert |
| `receiptRead` | `#0B57D0` | `#7FCFFF` | Double-check `READ` indicator |
| `statusRingUnviewed` | `#0B57D0` | `#A8C7FA` | Unviewed Status avatar ring (`2.5dp` stroke) |
| `statusRingViewed` | `#C4C7C5` | `#444746` | Viewed Status avatar ring (`1.5dp` stroke) |

---

### 2. Typography Scale (M3 Expressive)
Uses system **Google Sans / Roboto Flex** (`FontFamily.SansSerif`) with expressive weight contrast—never hardcoding `sp` sizes outside `MaterialTheme.typography`, and wrapping cleanly up to **200% font scale**.

| Role | Size / Line Height | Weight | Usage |
| :--- | :--- | :--- | :--- |
| `headlineMedium` | `28sp / 36sp` | `SemiBold (600)` | Gate screen titles (`Link WhatsFork`, `Before You Link`) |
| `titleLarge` | `22sp / 28sp` | `SemiBold (600)` | Root screen headers (`WhatsFork`, `Status`, `Settings`) |
| `titleMedium` | `16sp / 24sp` | `Medium (500)` | Chat row contact names, `ChatDetail` header name, Settings row titles |
| `bodyLarge` | `16sp / 24sp` | `Normal (400)` | Message bubble text, composer input |
| `bodyMedium` | `14sp / 20sp` | `Normal (400)` | Chat list last-message preview, Settings sub-labels, `Undecryptable` placeholder |
| `labelLarge` | `14sp / 20sp` | `Medium (500)` | Dock tab labels, primary buttons, `HistorySync` banner text |
| `labelSmall` | `11sp / 16sp` | `Medium (500)` | Bubble timestamps, `Edited` tag, unread count badge, section headers |

---

### 3. Spacing, Dimensions & Responsive Grid
- **Base Grid:** `4dp` increments (`4dp`, `8dp`, `12dp`, `16dp`, `24dp`).
- **Screen Horizontal Padding:** `16dp` (root lists and Settings), `12dp` (message bubble edge margin).
- **Minimum Touch Target:** `48dp x 48dp` enforced on every interactive element (buttons, switches, chat rows, bubble menu triggers, status rings).
- **Root Dock Geometry (Zero-Sum `324dp` Rail):**
  - Capsule height: `52dp` (`CircleShape`), positioned `10dp` above `navigationBarsPadding()`.
  - Root mode: `3` equal `33.3%` tab slots (`Chats`, `Status`, `Settings`) inside the floating rail, paired with a detached `52dp` `CircleShape` context FAB (`New Chat` / `New Status`) on `ChatsRoot` and `StatusRoot`.
  - Sub-screen mode (`ChatDetail`, `Settings` sub-pages): `capLeft (52dp, ←)` + `8dp` + `capCenter (204dp or 264dp)` + `8dp` + `capRight (52dp, ⋮)` = `324dp`.
  - Fit-scale safeguard for viewports `< 346dp`: `min(1f, (frameWidthDp - 22f) / 324f)`.
- **Adaptive Layout (`WindowSizeClass`):**
  - `Compact` (`<600dp`): Single-pane stack with `PredictiveBackHandler`.
  - `Medium` / `Expanded` (`>=600dp`): Official M3 **`ListDetailPaneScaffold`** (`ChatsRoot` left pane + `ChatDetailScreen` right pane) and `enableEdgeToEdge()` with full `WindowInsets` (`imePadding()`, `statusBarsPadding()`, `navigationBarsPadding()`).

---

### 4. Shape & Corner-Radius System
| Component | Corner Radius | Notes |
| :--- | :--- | :--- |
| **Floating Dock Capsules & Top Pills** | `CircleShape` (`50%`) | `52dp` bottom capsules; `44dp–48dp` floating top pills |
| **Grouped Settings Containers** | `20dp` outer / `4dp` inner | Google Messages–style grouped pill rows (top/middle/bottom radius) |
| **Message Bubbles (Standalone)** | `20dp` all corners | Asymmetric `6dp` tail corner on last message in a sender run |
| **Message Bubbles (Clustered)** | `20dp` outer / `6dp` inner | Consecutive messages from same sender tighten inner corners to `6dp` |
| **Floating Context Menus** | `22dp` | Compact content-fit (`180dp–232dp` wide) with layered elevated submenu card |
| **Banners & Disclosure Cards** | `16dp` | `405` alert, `HistorySync` card, `LoggedOut` info card |

---

### 5. Component Catalogue (Official M3 vs. Custom Patterns)

#### Official Material 3 / M3 Expressive Components
- **`ListDetailPaneScaffold` & `SupportingPaneScaffold`** (Adaptive multi-pane navigation)
- **`FloatingActionButton` / `SmallFloatingActionButton`** (Context-aware `New Chat` / `New Status`)
- **`LinearProgressIndicator` & `CircularProgressIndicator`** (`HistorySync` chunk progress & Go media decrypt)
- **`Switch`, `Checkbox`, `RadioButton`, `SingleChoiceSegmentedButtonRow`** (Settings toggles, Risk disclosure, `8-Digit Code | QR Code` toggle)
- **`ModalBottomSheet` & `AlertDialog`** (`FAILED` message Retry/Delete sheet, confirmed *Clear local history* / *Unlink* dialogs)
- **`AssistChip` / `FilterChip`** (`SearchScreen` filters, reaction pills)

#### Custom WhatsFork Patterns (Explicitly Distinguished)
- **`ZeroSumMorphingDock`:** Root-mounted `324dp` 3-capsule rail with `0.84x` scroll compaction (preserving full text labels, no go-to-top button) and `1:1 PredictiveBackHandler` interpolation.
- **`FloatingPillChrome`:** `44dp–48dp` translucent/surface floating top pills replacing solid `TopAppBar` slabs.
- **`CascadingContextMenu`:** Anchored `22dp` floating menu with dimmed parent + elevated submenu card (`>` rotates to `v`) and unified tap-and-drag scrub-to-select (`HapticFeedbackType.TextHandleMove`).
- **`WhatsForkMessageBubble`:** Supports text, edited/deleted states, `UndecryptableMessage` timeout placeholder, unsupported call system pill, Coil progressive media, and 5-state outbox/receipt icons (`PENDING`, `SENT`, `DELIVERED`, `READ`, `FAILED`).

---

### 6. Motion & Animation Tokens
- **Official M3 Motion Scheme:** Configured via `MaterialTheme(motionScheme = MotionScheme.expressive())` for expressive spatial transitions, and `MotionScheme.standard()` for utility feedback.
- **Zero-Sum Dock Spring:** Critically damped `spring(dampingRatio = 0.95f, stiffness = 920f)` (`~220ms` settle, zero overshoot so shared capsule boundaries never collide).
- **Predictive Back (`1:1` Scrub):** `PredictiveBackHandler` drives `lerpDockSpec(current, previous, backProgress)` directly via `snapTo` during gesture, handing off to `spring(0.95f, 920f)` on release/cancel.
- **Screen Transitions:** Root tab switch = `fadeIn(150ms)` + `fadeOut(120ms)`; Forward detail push = M3 Shared Axis X (`±30dp`, `260ms`, `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)`).
- **Reduced Motion Path (F11):** When `reducedMotion == true` (system `ANIMATOR_DURATION_SCALE == 0` or in-app toggle), all springs/Shared Axis glides fall back to instant `tween(0)` / `100ms` crossfades.

---

### 7. Accessibility & Contrast Compliance (F11)
- **Contrast:** Minimum `4.5:1` for body/labels and `3:1` for icons/large text across Light, Dark, and AMOLED themes.
- **TalkBack Semantics:** Every dock tab, bubble, status ring, and receipt icon (`"Message sent"`, `"Message failed, tap for options"`, `"Waiting for encrypted message"`) carries explicit `contentDescription` and `Role`.
- **Font Scaling (`200%`):** No fixed-height text containers (`heightIn(min = 48.dp)` instead of `height(48.dp)`); dock labels and bubble metadata wrap/reflow cleanly without clipping.

---

## Exit Criteria Met (Stage 7)
- Complete M3 Expressive token set (colors, typography, spacing, shapes, `MotionScheme`, accessibility) and component catalogue defined.
- Official M3 components cleanly separated from custom WhatsFork patterns (`ZeroSumMorphingDock`, `CascadingContextMenu`, `WhatsForkMessageBubble`).
- **Next Required Step:** **Stage 8/15 — High-Fidelity Visual Design** (complete screen designs & component states in `FIGMA_SPEC.md` + interactive HTML/CSS visual specification).
