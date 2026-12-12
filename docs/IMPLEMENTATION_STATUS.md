# Implementation & Verification Status (`IMPLEMENTATION_STATUS.md`) — WhatsFork

**App:** WhatsFork (`com.whatsfork.app`)  
**Stack:** Pure Jetpack Compose (Material 3 Expressive, zero XML UI layouts), `compileSdk = 37`, Kotlin `2.2+`, Room FTS4, Coil 3, CameraX, and on-device Rust `whatsapp-rust` JNI bridge (`libwhatsfork_bridge.so`).

## Current Architecture & Shipped Features

### 1. Rust Bridge (`rust-bridge/`)
- On-device Signal Protocol / linked-device engine built via `cargo-ndk` (replaces legacy Go `whatsmeow`).
- Streaming chunked `HistorySync` + PDO on-demand older history sync, LID canonicalization, AppState sync (pin, mute, archive, star, lock, custom lists, read receipts, link-preview privacy), media upload/decryption + `MediaReupload` recovery, Status & Channels.

### 2. Data & Background Service (`app/src/main/java/com/whatsfork/app/`)
- `data/db/`: Room DB with 5-state `OutboxStatus`, FTS4 message search, `LidMappingEntity`, `MessageRemovalEntity`, and 14-day `LoggedOut` archive preservation.
- `data/preferences/UserPrefsRepository.kt`: DataStore preferences including decoupled `ThemeMode` (`System` / `Light` / `Dark`) + `dynamicColor` (Material You), `reducedMotion`, per-chat themes/wallpapers/disappearing timers, and privacy toggles.
- `service/WhatsForkForegroundService.kt`: `remoteMessaging` foreground service with `WakeLock`, exponential reconnect backoff, and split silent connection vs. `MessagingStyle` notification channels.

### 3. Material 3 Expressive UI (`ui/`)
- **Navigation & Chrome**: Detached 56dp floating 2-tab dock (`WhatsForkFloatingDock.kt`) with hide-on-scroll, filled/outlined active icons, and inactive unread badge; adaptive `ListDetailPaneScaffold` on `>=600dp`.
- **Chat Experience**: Google Messages-style clustered bubbles (`WhatsForkMessageBubble.kt`), frameless 160dp stickers, OpenGraph link preview cards (`LinkPreviewFetcher.kt`), voice note progress scrubbing + `1x`/`1.5x`/`2x` speed pill, live amplitude waveform + hands-free recording lock, inline group `@mention` picker, in-chat multi-select (batch copy/star/forward/delete), and multi-chat forwarding sheet.
- **Updates & Media**: Segmented Status rings, photo/video/text status viewer & composer, Channels viewer & reactions, full-screen CameraX + gallery picker (`MediaPickerSheet.kt`), and 120Hz `Modifier.Node` `bouncyPress` physics.
