# Product Requirements Document (PRD) — Custom On-Device WhatsApp Client

**Pipeline Stage:** 1/15 — Product Discovery  
**Status:** Draft (Pending Discovery Sign-off)  
**Target Platform:** Android (Kotlin + Jetpack Compose + Material 3 Expressive, `compileSdk = 37` / `37.1`)  
**Core Protocol Engine:** Go (`whatsmeow`) embedded as `.aar` via `gomobile`

---

## 1. Core Purpose & Problem Statement

Build a clean, fast, privacy-preserving custom WhatsApp client for Android that runs the WhatsApp Web multi-device protocol **directly on-device** without third-party relay servers.

**Key Problems Solved:**
1. **Strict On-Device E2EE:** Keeps Signal encryption keys, sessions, and pre-keys strictly on the user's phone—no server hosting or middleman exposure.
2. **Modern Native UX:** Replaces bloated or legacy messaging UIs with a pure Jetpack Compose + Material 3 Expressive interface featuring a persistent floating 3-destination morphing bottom bar, context-aware FAB, and side-aware predictive back.
3. **Offline-First Reliability:** Guarantees message durability via Room outbox queuing, chunked `HistorySync` ingestion, and resilient network-switch reconnection.

---

## 2. Target Users & Needs

* **Primary User (Power User / Privacy-Conscious Android User):**
  * Wants a lightweight, Material 3 Expressive native WhatsApp client on Pixel/GrapheneOS/Android without Meta's official app bloat or a hosted VPS.
  * Needs reliable background message delivery (2–4% daily battery budget), inline notification replies, smooth media handling, and zero message loss across Wi-Fi ↔ 4G/5G transitions.
* **Future / Optional Power User Mode (v2):**
  * Wants zero-battery background persistence by offloading `whatsmeow` to a self-hosted VPS/home server over Tailscale with UnifiedPush/ntfy wakeups.

---

## 3. System Architecture & Layers

| Layer | Technology | Responsibility |
| :--- | :--- | :--- |
| **Protocol Engine** | Go (`whatsmeow`) | Noise handshake, WhatsApp WebSocket, Signal E2EE, device linking (QR / 8-digit pairing code), Protobuf framing, and media CDN crypto. |
| **FFI / Bridge** | `gomobile` (JNI) | Coarse-grained boundary. Exposes Go commands to Kotlin (`connect`, `disconnect`, `sendCommand`) and pushes Go events back via a single `EventCallback` interface serialized as Protobuf. |
| **Local Storage** | Room + SQLite | Two separate DBs: `whatsmeow` internal SQLite (Signal sessions, identity keys, pre-keys) and app Room DB (chats, messages, contacts, outbox queue). |
| **Background Runtime** | Android `ForegroundService` | `foregroundServiceType="remoteMessaging"` keeps the Go WebSocket alive, handles network switches (`ConnectivityManager.NetworkCallback`), and posts `MessagingStyle` notifications with `RemoteInput`. |
| **Media Pipeline** | Go + Coil | Streaming AES-256-CBC decrypt/encrypt + HMAC-SHA256 verification against WhatsApp CDN; decrypted files land in app-private cache for Coil rendering. |
| **UI Layer** | Compose + M3 Expressive | Unidirectional data flow (`StateFlow` from Room), floating 3-destination morphing bottom bar, context-aware FAB, side-aware predictive back. |

---

## 4. Feature Inventory & Priorities

### P0 — Must-Have (v1 Core)
1. **Device Linking & Initial Sync:**
   * QR code scan and 8-digit phone number pairing code flows via `bridge.startLogin()`.
   * Stream-parsed `HistorySync` in Go with chunked batch inserts into Room (e.g., 500 messages/transaction) to prevent JVM OOM.
2. **Messaging & Offline-First Outbox:**
   * Incoming message decryption, `SyncRepository` persistence, `lastMessage` and `unreadCount` updates.
   * Outgoing message insertion with `status = PENDING` and client UUID → `OutboxWorker` / coroutine observer → `SENT` / `DELIVERED` / `READ` receipt updates.
   * Reactions, mark-as-read, typing indicators, and profile picture fetching via `sendCommand(commandProto)`.
3. **Media Pipeline:**
   * Streaming AES-256-CBC + HMAC-SHA256 media download/decrypt and upload/encrypt in Go; Coil image/video thumbnail rendering from app-private cache.
4. **Background Persistence & Notifications:**
   * Persistent `ForegroundService` (`remoteMessaging`) without wakelocks.
   * `ConnectivityManager.NetworkCallback` immediate reconnect on Wi-Fi ↔ 4G/5G switches.
   * `MessagingStyle` notifications with inline `RemoteInput` reply when target chat is not active.
5. **Failure Mode Handling:**
   * **Protocol Drift (`405 / ClientOutdated`):** Decoupled `.aar` build pipeline so `whatsmeow` can be bumped independently of Kotlin code.
   * **Signal Session Desync (`UndecryptableMessage`):** Graceful placeholder UI state while `whatsmeow` requests a retry receipt.
   * **Ban Prevention:** Exponential backoff with jitter on disconnects; mimic desktop/web presence (never send `available` while backgrounded); no bulk scraping/messaging.
   * **14-Day Primary Device Expiry (`LoggedOut`):** Wipe local Signal store and route to pairing screen while preserving archived Room history unless user opts to delete.

### P1 — Secondary (v1 Polish)
* Chat search, media/document viewer, archived/pinned/muted chats, and connection/sync diagnostics screen.

### P2 — Deferred (v2)
* **Zero-Battery Hybrid Mode:** Self-hosted `whatsmeow` relay over Tailscale + UnifiedPush/ntfy or FCM + gRPC/WebSockets thin client.

---

## 5. Non-Functional Requirements

* **Architecture:** Pure Jetpack Compose (zero XML layouts, `viewBinding = false`), unidirectional data flow (`StateFlow` / `MutableSharedFlow<WaEvent>`).
* **JNI Discipline:** Minimal `gomobile` surface (`connect`, `disconnect`, `sendCommand`, `EventCallback.onEvent`) using Protobuf serialization—never map every WhatsApp struct to Kotlin/Java classes.
* **Performance & Memory:** Streaming `HistorySync` & media crypto in Go; zero main-thread blocking; Compose phase deferral and Baseline/Startup Profiles.
* **Battery:** Target 2–4% daily battery impact in pure on-device mode (no wakelocks).
* **Build & CI:** Decoupled Go `.aar` build + Android Gradle build compatible with Termux/GitHub Actions CI.

---

## 6. Assumptions & Unresolved Questions

### Assumptions
* v1 targets **Pure On-Device** mode first, keeping the repository/transport layer abstracted enough for a future v2 Hybrid gRPC/WebSocket backend.
* `whatsmeow` is the sole protocol engine for v1; official WhatsApp Business APIs are out of scope.

### Unresolved Questions (Required Before Stage 2–4 Lock)
1. **App Name & Package ID:** What should the project/app name and package identifier be?
2. **3-Destination Bottom Bar:** Which 3 root destinations should occupy the floating morphing dock (e.g., *Chats, Contacts, Settings* vs. *Chats, Updates/Calls, Settings*)?
3. **Visual Design Language:** Which saved design language should govern Stage 7–8 (e.g., *Google Messages + M3 Expressive*, *SOMA UI*, *Material Clock 1:1*, or *Atelier M3E*)?
4. **v1 Scope Confirmation:** Confirm v1 is Pure On-Device `.aar` only (with Hybrid mode deferred to v2).
