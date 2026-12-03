# UX Audit (`UX_AUDIT.md`) — WhatsFork

**Pipeline Stage:** 2/15 — UX Audit (Pre-Build Risk Register)  
**App:** WhatsFork (`com.whatsfork.app`)  
**Scope:** Greenfield, pre-build assessment of the PRD-defined on-device `whatsmeow` client. No legacy WhatsFork codebase or prototype exists, so every finding below is an anticipated problem derived from the PRD, the linked-device protocol, and known WhatsApp-client pitfalls. Findings must be re-validated against the first working build.

## Conventions
- "Expected User Benefit" statements are targets, not measured results.
- Each finding carries a **Success Check**: a measurable condition that closes it.

---

## 1. Baseline Design Assumptions (To Validate)
These are PRD decisions the audit relies on. Each is an assumption until tested.
1. **Zero-middleman privacy:** Signal keys stay on-device in `whatsmeow`'s SQLite store, removing server-trust friction.
2. **Offline-first outbox:** Room `PENDING` rows with client-generated UUIDs should prevent message loss during Wi-Fi ↔ cellular handoffs.
3. **Chunked `HistorySync`:** Go stream-parsing with 500-message Room transactions should avoid UI freezes and OOM on large histories.
4. **3-destination morphing dock (`Chats` · `Status` · `Settings`):** Flat, one-handed navigation without a drawer.

---

## 2. Prioritised Issue Register

### Finding 1 — Single-Device QR Pairing Deadlock
- **Screen & Component:** Onboarding / Linking — QR display and scanner
- **Anticipated Problem:** `whatsmeow` is a linked companion. A user setting up WhatsFork on their only phone cannot scan a QR code shown on the same screen.
- **Why It Is a UX Problem:** Onboarding is fully blocked for single-device users unless an alternative is surfaced first.
- **Severity:** **Critical**
- **Recommended Correction:** Make the 8-digit phone-number pairing code a first-class, one-tap toggle next to QR, with a "Copy Code" action and step-by-step instructions for switching to primary WhatsApp (including a notification-tap prompt).
- **Success Check:** A tester with one phone and no second screen completes linking using only the pairing code, unaided, in at least 9 of 10 attempts. Target time: under 60 seconds.

### Finding 2 — Account Ban / ToS Risk Is Undisclosed
- **Screen & Component:** Onboarding (pre-link), Settings → About / Risks, store listing
- **Anticipated Problem:** WhatsApp may restrict or ban numbers used with unofficial clients. A user who links WhatsFork without understanding this risks losing their primary account.
- **Why It Is a UX Problem:** The consequence is severe and irreversible for the user, and discovering it after the fact destroys trust. It also affects distribution viability (Play Store policy).
- **Severity:** **Critical**
- **Recommended Correction:** Add a plain-language, non-dismissible-by-accident disclosure step before linking: what the app is, that it is unofficial, and that account restrictions are possible. Require an explicit acknowledgment. Keep a short "Risks & how WhatsFork connects" page in Settings.
- **Success Check:** No path to a linked session skips the disclosure. Comprehension test: at least 8 of 10 testers can state the risk in their own words after onboarding.

### Finding 3 — Silent `UndecryptableMessage` / Missing Message States
- **Screen & Component:** Chat Detail — message bubble / timeline
- **Anticipated Problem:** Signal session desyncs produce undecryptable messages while `whatsmeow` requests a retry receipt from the sender.
- **Why It Is a UX Problem:** Dropping the row makes users think messages vanished. Showing raw error codes or crashing breaks trust.
- **Severity:** **Critical**
- **Recommended Correction:** Render a calm M3 placeholder bubble ("Waiting for encrypted message…") with a subtle info/retry tap target that swaps in place when the retry resolves. Give it a timeout state ("Couldn't decrypt — ask the sender to resend") so it never spins forever.
- **Success Check:** In a forced-desync test, 100% of failed messages appear as placeholders (zero dropped rows, zero crashes), and resolved ones replace the placeholder in place without list jump.

### Finding 4 — Destructive or Confusing 14-Day `LoggedOut` Recovery
- **Screen & Component:** Global connection banner / Linking screen
- **Anticipated Problem:** WhatsApp logs out linked devices when the primary phone stays offline for 14 days. Companion clients often wipe local data or loop silently on reconnect.
- **Why It Is a UX Problem:** Silent loss of local chat history or an unexplained reconnect loop. This is data loss plus no explanation, so it is rated Critical.
- **Severity:** **Critical** (raised from High)
- **Recommended Correction:** On `LoggedOut`, wipe only the `whatsmeow` Signal store, preserve the Room archive by default, and show a clear re-link screen explaining why the session expired. Offer an optional, confirmed "Clear local history" action.
- **Success Check:** After a simulated `LoggedOut`, the Room archive is intact, the re-link screen appears within 2 seconds, and no reconnect loop occurs.

### Finding 5 — Background Delivery Reliability (OEM Killers, Doze, Reboot)
- **Screen & Component:** System level — foreground service lifecycle, Settings → Connection Diagnostics
- **Anticipated Problem:** A pure on-device client depends on a long-lived connection. Aggressive OEM battery management, Doze, app standby, user swipe-away, and device reboot can all stop message delivery without any visible sign.
- **Why It Is a UX Problem:** Users see messages arrive late or never and blame the app. Without a visible "not connected" state they cannot tell why.
- **Severity:** **High**
- **Recommended Correction:** Request battery-optimization exemption with a clear rationale, add a per-OEM "keep alive" guidance screen, restart the service on boot, and show a persistent in-app connection state (`Connected` / `Reconnecting` / `Stopped`) with a one-tap fix path.
- **Success Check:** Over a 24-hour idle soak test on at least 3 device/OEM profiles (including one aggressive OEM), delivery latency and missed-message rate stay within an agreed threshold (define before Stage 6), and the service recovers after reboot without opening the app.

### Finding 6 — `HistorySync` Progress Opacity on Large Accounts
- **Screen & Component:** Chats List — initial sync banner
- **Anticipated Problem:** Batch-inserting tens of thousands of messages takes seconds to minutes after linking.
- **Why It Is a UX Problem:** Without visible progress, users assume the app is broken or chats are missing and force-close it mid-sync.
- **Severity:** **High**
- **Recommended Correction:** Show a non-blocking M3 Expressive linear progress indicator with live chat/message counts at the top of Chats, while already-inserted chats stay browsable.
- **Success Check:** With a large test account (50k+ messages), the first chats are browsable before sync completes, progress updates at least every 2 seconds, and a mid-sync force-close resumes without duplicates.

### Finding 7 — `ClientOutdated` (`405`) Protocol Drift Dead End
- **Screen & Component:** Global connection status / Settings → Connection Diagnostics
- **Anticipated Problem:** WhatsApp periodically bumps its Web client version and rejects older handshakes with `405 / ClientOutdated`.
- **Why It Is a UX Problem:** Generic "No internet" or "Connecting…" states push users to toggle Wi-Fi or airplane mode when only an app update can fix it, and retry loops drain battery.
- **Severity:** **High**
- **Recommended Correction:** Distinguish `405` from network errors in `WaEvent`, pause exponential backoff, and show an actionable banner ("Protocol update required — update WhatsFork to reconnect") with an update link.
- **Success Check:** An injected `405` produces the dedicated banner (not a network error), and zero reconnect attempts occur after the pause.

### Finding 8 — Foreground Service Notification Clutter and Swipe-Away Confusion
- **Screen & Component:** Android notification shade — `remoteMessaging` foreground notification
- **Anticipated Problem:** The persistent service notification sits next to real message alerts. On Android 13+ users can swipe it away while the service keeps running, and some users will disable the channel or force-stop the app to clear it.
- **Why It Is a UX Problem:** Clutter or accidental disabling can silently kill delivery (see Finding 5).
- **Severity:** **Medium**
- **Recommended Correction:** Split channels: a low-importance, silent "Background Connection" channel with minimal status, and a high-importance "Messages" channel (`MessagingStyle` + `RemoteInput`). Explain in Settings what the connection channel does before the user can disable it.
- **Success Check:** Message alerts and the connection notification use separate channels. Disabling the connection channel shows an explanatory warning. Messaging notifications support inline reply.

### Finding 9 — Media Download / Decryption Latency and Cache Blindness
- **Screen & Component:** Chat Detail — image, video, document bubbles; Settings → Storage
- **Anticipated Problem:** Media is fetched from the CDN, AES-256-CBC decrypted and HMAC-verified in Go, written to private cache, then loaded by Coil. Unbounded cache silently consumes storage.
- **Why It Is a UX Problem:** Without progressive states, media feels unresponsive. Users cannot see or control storage use.
- **Severity:** **Medium**
- **Recommended Correction:** Show blurred thumbnail previews immediately, deterministic circular progress during streaming decrypt, and a Storage & Cache breakdown with a clear-cache action in Settings.
- **Success Check:** Thumbnails render before full download in all media bubbles. Progress is shown for downloads over 1 second. Cache size is visible and clearable.

### Finding 10 — Outbox Retry and Failed Message Visibility
- **Screen & Component:** Chat Detail — outgoing message bubble
- **Anticipated Problem:** `PENDING` rows may stall when the network drops or a recipient session fails.
- **Why It Is a UX Problem:** Users must tell at a glance whether a message is queued, sent, delivered, read, or failed, and need a one-tap retry or delete.
- **Severity:** **Medium**
- **Recommended Correction:** Compact status icons (clock for `PENDING`, single/double check for `SENT`/`DELIVERED`/`READ`, error badge with tap-to-retry sheet).
- **Success Check:** Airplane-mode send test shows `PENDING`, then transitions correctly on reconnect with no duplicates. Failed messages expose retry and delete.

### Finding 11 — Accessibility Gaps
- **Screen & Component:** All screens, especially message bubbles, the morphing dock, and Settings
- **Anticipated Problem:** A custom morphing dock, custom bubbles, and dense lists are prone to missing TalkBack labels, broken focus order, text clipping at large font scales, low-contrast status text, and sub-48dp targets.
- **Why It Is a UX Problem:** Excludes users with low vision or motor impairments and violates platform expectations.
- **Severity:** **Medium**
- **Recommended Correction:** Require content descriptions and semantic roles on dock items, bubbles, and status icons. Support font scaling to 200% without clipping. Meet WCAG AA contrast. Enforce at least 48dp touch targets. Give animations a reduced-motion path.
- **Success Check:** Pass an Accessibility Scanner run with no errors on core screens, complete the send-message flow using TalkBack only, and show no clipping at 200% font scale.

### Finding 12 — Privacy and Security Controls
- **Screen & Component:** Settings → Privacy; notifications; post-logout state
- **Anticipated Problem:** Message content can show on the lock screen, there is no app lock, and a preserved archive after `LoggedOut` (Finding 4) remains readable on a shared or lost device.
- **Why It Is a UX Problem:** On-device storage is a privacy advantage only if the device-level exposure is controlled.
- **Severity:** **Medium**
- **Recommended Correction:** Add biometric/PIN app lock, a lock-screen notification content setting (full / sender only / hidden), and a clearly signposted "Delete local data" action.
- **Success Check:** With app lock on, no chat content is visible without authentication, including in recents. Lock-screen setting is honored by notifications.

### Finding 13 — Unsupported-Feature Expectation Gaps
- **Screen & Component:** Onboarding, Chat Detail, Status, Settings → About
- **Anticipated Problem:** Users expect parity with official WhatsApp: calls, full history beyond what sync provides, and certain Status behaviors may be absent or limited.
- **Why It Is a UX Problem:** Silent absence reads as a bug.
- **Severity:** **Medium**
- **Recommended Correction:** Publish a short "What WhatsFork supports" list in onboarding and Settings. Show a clear inline message when an unsupported item (such as a call) is received or attempted.
- **Success Check:** Every unsupported event type maps to a defined, user-readable state with no blank or error bubble.

### Finding 14 — First-Run and Baseline States
- **Screen & Component:** Permission prompts, empty states, contact name resolution, groups, reactions, edits/deletes
- **Anticipated Problem:** Basic states are not yet specified: notification and contacts permission flow, empty chat list, unresolved contact names (showing raw numbers), and rendering of group, reaction, edited, and deleted messages.
- **Why It Is a UX Problem:** These are the first things a new user sees and the most common sources of "feels unfinished."
- **Severity:** **Low**
- **Recommended Correction:** Specify each state in the Stage 3+ design inputs: a just-in-time permission flow with rationale, designed empty states, a name-resolution fallback, and explicit bubble variants for reactions, edits, and deletions.
- **Success Check:** Each listed state has a documented design and a test case before Stage 6.

---

## 3. Summary & Exit Criteria

| Severity | Count | Findings |
| :--- | :---: | :--- |
| **Critical** | 4 | 1 Single-device pairing, 2 Ban/ToS disclosure, 3 Undecryptable messages, 4 `LoggedOut` recovery |
| **High** | 3 | 5 Background delivery, 6 `HistorySync` progress, 7 `405 ClientOutdated` |
| **Medium** | 6 | 8 Notification channels, 9 Media/cache, 10 Outbox status, 11 Accessibility, 12 Privacy/security, 13 Unsupported features |
| **Low** | 1 | 14 First-run and baseline states |

### Exit Criteria for Stage 2
- Every finding has an owner stage (design, engineering, or QA) assigned in the pipeline.
- All Critical and High Success Checks are carried into the acceptance-test list.
- Numeric thresholds marked "define before Stage 6" are set.
- Findings are re-validated against the first working build and relabeled "Observed" where confirmed.

**Next Stage:** Stage 3/15 — Competitive Research
