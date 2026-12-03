# User Flows & Competitive Research (`USER_FLOWS.md`) — WhatsFork

**Pipeline Stage:** 5/15 — User Flows  
**App:** WhatsFork (`com.whatsfork.app`)  
**Scope:** Stage 3 Competitive Research (Parts A–B) + Stage 4 Information Architecture (Part C) + Stage 5 User Flows, Transitions & Edge-Case Register (Part D).

---

## Part A: Competitive Research (Stage 3)

### 1. Google Messages (Material 3 Expressive 2026 Redesign)
* **References:** [Android Authority — Google Messages Pinned Chats & Bottom Controls](https://www.androidauthority.com/google-messages-pinned-chats-redesign-hands-on-how-to-3733526/) · [9to5Google — Google Messages Settings Redesign](https://9to5google.com/2026/12/01/google-messages-settings-redesign-26/) · [Material Design 3 Expressive Toolbars](https://m3.material.io/components/toolbars/overview)
* **What it does well:** Places Search + Start Chat in the bottom thumb zone; organizes Settings into 6 icon-led grouped sections with inline previews/toggles; enforces 48dp+ touch targets and dynamic font scaling.
* **Why the interaction works:** Reduces thumb travel on tall screens and lets users scan/toggle settings without deep drill-downs.
* **What can be adapted:** 6-section grouped Settings layout, airy flat list density, M3 Expressive message bubbles, and thumb-zone Search/Compose placement.
* **What should not be copied:** Deeply nested carrier/SIM/RCS/Gemini-promo menus.
* **How improved for WhatsFork:** Paired with WhatsFork's 3-destination floating morphing bottom dock (`Chats` · `Status` · `Settings`), context-aware FAB, and reduced-motion fallbacks.

### 2. WhatsApp (Official Companion & Linked Devices Flow)
* **References:** [WhatsApp Help Center — Link a Device with Phone Number](https://faq.whatsapp.com/1324084875126592)
* **What it does well:** QR + 8-character phone-number pairing code, clear 4-device / 14-day limits, and viewed/unviewed Status rings.
* **Why the interaction works:** 8-character pairing unblocks single-device setup where camera QR scanning is impossible.
* **What can be adapted:** Equal-footing QR + 8-character phone pairing with Copy button, Status rings, and 14-day expiry awareness.
* **What should not be copied:** Top-bar + bottom-tab + AI-button clutter, or silent local history wipes on logout.
* **How improved for WhatsFork:** Mandatory pre-link Ban/ToS Risk Disclosure + "What WhatsFork Supports" gate, live `HistorySync` progress, and Room archive preservation on `LoggedOut`.

### 3. pixelGram (Internal Reference Architecture)
* **What it does well:** Persistent 3-capsule floating morphing bottom dock with `PredictiveBackHandler`, flat chat rows, and cascading context menus.
* **Why the interaction works:** Eliminates abrupt bottom-bar hide/show jumps across list/detail transitions.
* **What can be adapted:** Root-level morphing dock grammar, `PredictiveBackHandler`, and Pixel-native row density.
* **What should not be copied:** Telegram-specific folder tabs or `Contacts` as a top-level dock tab.
* **How improved for WhatsFork:** Explicit TalkBack semantics, 200% font-scale resilience, and `whatsmeow` status/outbox/desync states.

### 4. Signal Android (E2EE, Background Reliability & Privacy Reference)
* **References:** [Signal Support — Delivery & Read Checkmark Icons](https://support.signal.org/hc/en-us/articles/360044737612-What-does-this-icon-mean)
* **What it does well:** Unmistakable 4-state receipt icons, graceful E2EE retry states, split silent-service vs. message notifications, OEM keep-alive guidance, and biometric Screen Lock + lock-screen content levels.
* **Why the interaction works:** Honest delivery/E2EE states and device-level privacy controls build trust in an on-device encrypted client.
* **What can be adapted:** Outbox/receipt icons, `UndecryptableMessage` timeout placeholder, split notification channels, battery-exemption/OEM keep-alive diagnostics, and Screen Lock.
* **What should not be copied:** Multi-step safety-number dialogs blocking casual replies.
* **How improved for WhatsFork:** Dedicated Connection Diagnostics & OEM Keep-Alive sub-screen (`Connected` / `Reconnecting` / `Stopped`, `.aar` version, `405 ClientOutdated` pause/update banner).

---

## Part B: Reference Library by Screen & Component

| Screen / Component | Adopted Pattern | Primary Reference | WhatsFork Adaptation (Audit Alignment) |
| :--- | :--- | :--- | :--- |
| **Pre-Link Disclosure** | Explicit risk & capability gate | Custom OSS Best Practice | Non-dismissible Ban/ToS risk + "What WhatsFork supports" (**F2, F13**) |
| **Onboarding / Linking** | QR + 8-char phone pairing toggle | WhatsApp Linked Devices | Equal-footing tabs, 1-tap Copy Code, just-in-time permissions (**F1, F14**) |
| **Root Navigation** | Persistent 3-capsule floating morphing dock | M3 Expressive + pixelGram | `Chats`, `Status`, `Settings` + `PredictiveBackHandler` + reduced motion (**F11**) |
| **Chats List** | Airy flat rows + bottom Search/Compose | Google Messages + pixelGram | Non-blocking `HistorySync` linear progress, unread/pinned/muted (**F6, F14**) |
| **Chat Detail & Composer** | M3 Expressive bubbles + inline receipts | Google Messages + Signal | Outbox/receipt icons, `UndecryptableMessage` placeholder, Coil media (**F3, F9, F10, F13, F14**) |
| **Status Screen** | Viewed/unviewed ring list + quick composer | WhatsApp | Grouped list (`My Status`, `Recent`, `Viewed`) (**F13, F14**) |
| **Settings & Diagnostics** | 6 grouped icon-led sections + toggles | Google Messages 2026 + Signal | Connection/OEM Keep-Alive, Notifications, Storage, Privacy, Risks (**F2, F4, F5, F7, F8, F9, F12**) |
| **Notifications & Service** | Split silent service + `MessagingStyle` | Signal + Android `remoteMessaging` | Silent `ForegroundService` channel + boot restart + `RemoteInput` (**F5, F8, F12**) |

---

## Part C: Information Architecture (Stage 4)

### 1. Application Sitemap & Screen Hierarchy
1. **Security & Session Gates:** `AppLockGate` (conditional) → `RiskDisclosureScreen` (first-run) → `DeviceLinkingScreen` (unlinked or `LoggedOut`).
2. **Main App Shell (3-Capsule Floating Morphing Dock):**
   * **`ChatsRoot`** → `ChatDetailScreen` (`MediaViewerOverlay`, `ChatInfoScreen`), `SearchScreen`, `ContactPicker`, `ArchivedChatsScreen`.
   * **`StatusRoot`** → `StatusViewerOverlay`, `StatusComposerScreen`.
   * **`SettingsRoot`** (6 grouped sections) → `ConnectionDiagnosticsScreen`, `NotificationSettingsScreen`, `PrivacySettingsScreen`, `StorageSettingsScreen`, `AppearanceSettingsScreen`, `AboutRisksScreen`.

### 2. Navigation Architecture Diagram

```mermaid
flowchart TD
    Launch([App Launch]) --> LockCheck{App Lock Enabled?}
    LockCheck -- Yes --> AppLock[AppLockGate: Biometric / PIN]
    LockCheck -- No --> LinkCheck{Session Linked?}
    AppLock --> LinkCheck

    LinkCheck -- "Unlinked & Unacknowledged" --> Risk[RiskDisclosureScreen: Ban/ToS + Supported List]
    Risk -- "Explicit Acknowledge" --> Pair[DeviceLinkingScreen: 8-Digit Code / QR]
    LinkCheck -- "Unlinked / 14-Day LoggedOut" --> Pair
    Pair -- "Link Success" --> MainShell

    LinkCheck -- Linked --> MainShell[[Main App Shell: 3-Capsule Morphing Dock]]

    MainShell --> Chats[Tab 1: ChatsRoot]
    MainShell --> Status[Tab 2: StatusRoot]
    MainShell --> Settings[Tab 3: SettingsRoot]

    Chats -- "Tap Chat / Notification" --> ChatDetail[ChatDetailScreen]
    Chats -- "Search" --> Search[SearchScreen]
    Chats -- "FAB: New Chat" --> ContactPicker[ContactPicker]
    Chats -- "Archived Row" --> Archived[ArchivedChatsScreen]
    Archived --> ChatDetail
    ContactPicker --> ChatDetail
    Search --> ChatDetail

    ChatDetail -- "Tap Media" --> MediaViewer[MediaViewerOverlay]
    ChatDetail -- "Tap Header" --> ChatInfo[ChatInfoScreen]

    Status -- "Tap Update" --> StatusViewer[StatusViewerOverlay]
    Status -- "FAB: New Status" --> StatusComposer[StatusComposerScreen]

    Settings --> ConnDiag[ConnectionDiagnosticsScreen & OEM Keep-Alive]
    Settings --> NotifSet[NotificationSettingsScreen]
    Settings --> PrivSet[PrivacySettingsScreen]
    Settings --> StorSet[StorageSettingsScreen]
    Settings --> AppSet[AppearanceSettingsScreen]
    Settings --> AboutSet[AboutRisksScreen]
    PrivSet -- "Unlink / LoggedOut" --> Pair
```

---

## Part D: User Flows, Transitions & Edge-Case Register (Stage 5)

### Flow 1 — First-Run Disclosure, Permissions & Single-Device Pairing (F1, F2, F5, F13, F14)

```mermaid
flowchart LR
    A[First Launch] --> B[RiskDisclosureScreen]
    B -- "Check 'I understand' + Continue" --> C[DeviceLinkingScreen]
    C -- "Tab: 8-Digit Code" --> D[Enter Phone + Request Code]
    D -- "Copy Code -> Open WhatsApp -> Confirm" --> E[Linked & ForegroundService Start]
    C -- "Tab: QR Code" --> F[Scan QR from Primary Phone]
    F --> E
    E --> G[Just-in-Time: Notifications + Battery Exemption]
    G --> H[ChatsRoot + HistorySync Banner]
```

1. **Entry Point:** App launch when `sessionLinked == false` and `riskAcknowledged == false`.
2. **Pre-Link Disclosure (`RiskDisclosureScreen`):**
   * Displays plain-language Ban/ToS risk + "What WhatsFork Supports" summary (Text, Media, Status, Groups; No Voice/Video Calls).
   * **Cancellation/Back:** System back exits app (cannot bypass to `DeviceLinkingScreen` without checking acknowledgment box + tapping **Continue**).
3. **Device Linking (`DeviceLinkingScreen`):**
   * **Default Tab:** `8-Digit Phone Code` (equal-footing segmented toggle with `QR Code`).
   * **8-Digit Flow:** User enters country code + phone number → taps **Get Pairing Code** → `bridge.startLogin(phone)` emits 8-char code → UI shows large code + **Copy Code** button + 3-step guide (*Tap WhatsApp notification → Confirm biometrics → Paste code*).
   * **QR Flow:** `bridge.startLogin()` emits QR payload → rendered as crisp high-contrast QR with 20s refresh countdown.
   * **Failure/Timeout:** Code/QR expires → inline **Refresh** button; network offline → *"Connect to internet to link"*.
4. **Just-in-Time Permissions (Post-Link on `ChatsRoot`):**
   * **Notifications (`POST_NOTIFICATIONS`):** Rationale sheet explaining silent `Background Connection` vs. `Messages` channels. If denied, non-blocking Settings chip remains.
   * **Battery Optimization Exemption:** Rationale card linking to `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` + per-OEM Keep-Alive guide.
   * **Contacts (`READ_CONTACTS`, optional):** Requested only when opening `ContactPicker` for the first time; if denied, falls back to WhatsApp-synced push names / formatted JID numbers (`+CC ...`).

---

### Flow 2 — Returning Launch, `AppLockGate` & `HistorySync` (F6, F12)
1. **Entry Point:** App launch or foreground resume when `sessionLinked == true`.
2. **App Lock Decision:** If `appLockEnabled == true`, `AppLockGate` covers task snapshot (`FLAG_SECURE`) and triggers `BiometricPrompt` (with device PIN fallback). Failure keeps content hidden; success reveals `ChatsRoot` (or deep-linked `ChatDetailScreen`).
3. **Chunked `HistorySync`:**
   * Go stream-parses `HistorySync` Protobuf and emits 500-message batches to `SyncRepository` → Room transaction.
   * **UI Response:** Non-blocking M3 linear progress bar at top of `ChatsRoot` (*"Syncing messages… 14,500 / ~50,000"*, updating every <= 2s).
   * **Interruption:** Force-closing mid-sync resumes cleanly from last committed Room checkpoint with zero duplicate `messageId` rows (`OnConflictStrategy.IGNORE` / upsert).

---

### Flow 3 — Messaging, Offline-First Outbox, Media & E2EE States (F3, F9, F10, F13, F14)
1. **Incoming Message:**
   * `whatsmeow` decrypts stanza → `EventCallback.onEvent()` → `SyncRepository` writes to Room → updates `lastMessage` & `unreadCount`.
   * If `activeChatJid != msg.chatJid`, `NotificationManager` posts `MessagingStyle` notification with `RemoteInput` inline reply (respecting `lockScreenPrivacy`: `Full` / `Sender only` / `Hidden`).
2. **Outgoing Message (Offline-First):**
   * User types text or picks attachment → taps **Send** → UI immediately inserts Room row (`status = PENDING`, client UUID) and clears composer.
   * `OutboxWorker` / coroutine observer sends via `bridge.sendCommand(commandProto)`.
   * **State Transitions:** `PENDING` (clock) → `SENT` (1 check) → `DELIVERED` (2 checks) → `READ` (tinted 2 checks).
   * **Failure (`FAILED`):** Shows red error badge; tapping opens bottom sheet with **Retry** (re-queues `PENDING`) or **Delete**.
3. **Signal Desync (`UndecryptableMessage`):**
   * `whatsmeow` emits `Undecryptable` event → Room inserts placeholder (`type = UNDECRYPTABLE_PENDING`) → bubble renders *"Waiting for encrypted message…"* with info tap.
   * When retry receipt resolves, Room updates row in-place (no list scroll jump). After 5 minutes unresolved, transitions to *"Couldn't decrypt — ask the sender to resend"*.
4. **Media Pipeline:**
   * Unfetched media renders inline blurred preview + download button + file size.
   * Tapping starts Go streaming AES-256-CBC + HMAC-SHA256 decrypt → deterministic circular progress → writes to app-private cache → Coil renders crisp thumbnail; tapping opens `MediaViewerOverlay`.
5. **Rich Message Variants (F14):**
   * **Groups:** Sender name + tinted avatar above incoming bubbles.
   * **Reactions:** Compact pill row anchored to bubble bottom-start/end; tapping shows reactor sheet.
   * **Edited / Deleted:** Subtle `Edited` label next to timestamp; deleted messages render muted italic *"This message was deleted"*.
   * **Unsupported Events (e.g., Voice/Video Call):** Renders centered system pill (*"Voice call — not supported in WhatsFork"*).

---

### Flow 4 — Status Feed, Viewer & Composer
1. **Entry Point:** Tap `Status` in 3-capsule dock.
2. **States:** Empty (*"No status updates yet"*) or grouped list (**My Status**, **Recent Updates** with primary ring, **Viewed Updates** with outlineVariant ring).
3. **Viewing:** Tap row → `StatusViewerOverlay` (tap right = next, tap left = previous, press-and-hold = pause, swipe down / predictive back = return to `StatusRoot`).
4. **Creating:** Tap `New Status` FAB → `StatusComposerScreen` (Text background-color cycle or Image picker) → **Send** → `sendCommand` → returns to `StatusRoot`.

---

### Flow 5 — `405 ClientOutdated`, 14-Day `LoggedOut` & Background Recovery (F4, F5, F7, F8)
1. **`405 / ClientOutdated`:**
   * Go emits `ClientOutdated` event → `ConnectionManager` **halts** exponential backoff retries (zero battery drain) → persistent top banner (*"Protocol update required — update WhatsFork to reconnect"* + **Details / Update** CTA routing to `ConnectionDiagnosticsScreen`).
2. **14-Day `LoggedOut`:**
   * Go emits `LoggedOut` → `SessionManager` wipes **only** `whatsmeow` SQLite Signal store, **preserves** Room chat/message archive, stops reconnect loop, and routes to `DeviceLinkingScreen` within 2s with an info card: *"Session expired (primary phone offline >14 days). Your local chat history is safe."* + optional confirmed **Clear local history** button.
3. **Network & Reboot Recovery:**
   * `ConnectivityManager.NetworkCallback` triggers immediate `whatsmeow` reconnect on Wi-Fi ↔ 4G/5G switch.
   * `BOOT_COMPLETED` receiver restarts `ForegroundService` (`remoteMessaging`) automatically if `sessionLinked == true`.

---

### Interactive Element & Transition Contract
- **3-Capsule Morphing Dock:** Equal 33.3% slots (`Chats`, `Status`, `Settings`). Tapping switches root tab without stack buildup; hold-and-scrub applies `±0.12` hysteresis dead-zone. Entering `ChatDetailScreen` or `Settings` sub-page morphs dock 1:1 with `PredictiveBackHandler` (`backProgress`) into contextual back/header/composer chrome (or instant crossfade when Reduced Motion is enabled).
- **Every Visible Element:** All buttons, switches, chat rows, status rings, and bubble actions enforce `>=48dp` touch targets, TalkBack `contentDescription` + semantic roles, and zero clipping at `200%` font scale.

---

### Edge-Case Register & Stage 6 Numeric Thresholds

| Edge Case / Finding | Trigger | Defined Behavior | Stage 6+ Verification Threshold |
| :--- | :--- | :--- | :--- |
| **Background Delivery (F5)** | 24h Doze / OEM idle / Wi-Fi ↔ 5G / Reboot | `ForegroundService` + `NetworkCallback` + `BOOT_COMPLETED` | `<= 5s` median active-network delivery; `<= 15s` reconnect on network switch/reboot; `0%` missed messages over 24h soak across 3 OEM profiles |
| **Empty Chats / Status (F14)** | Fresh link with 0 messages or 0 statuses | Illustrated M3 empty state + **Start a chat** CTA | Rendered cleanly with zero spinners |
| **Unresolved Contact Name (F14)** | `READ_CONTACTS` denied & no push name | Formatted E.164 phone number (`+1 555-0199`) | Zero raw `@s.whatsapp.net` JIDs shown in UI |
| **Channel Disabled (F8)** | User disables `Background Connection` channel | In-app warning banner + 1-tap system channel settings link | Separate `Background Connection` & `Messages` channels verified |
| **Offline Send (F10)** | Airplane mode active | Row stays `PENDING`, auto-flushes on reconnect | `0` duplicate messages; `FAILED` exposes Retry/Delete |

---

## Exit Criteria Met (Stage 5)
- All primary, secondary, first-run, returning, offline, permission-denied, and protocol-failure flows specified with clear entry, action, response, and recovery paths.
- Stage 6 numeric thresholds for Finding 5 (`<= 5s` median latency, `<= 15s` switch/reboot recovery, `0%` missed messages in 24h soak) locked.
- **Next Required Step:** **Stage 6/15 — Wireframing** (low-fidelity grayscale wireframes for every screen in `DESIGN_SYSTEM.md`).
