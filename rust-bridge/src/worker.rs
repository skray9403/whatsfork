//! Dedicated Tokio worker runtime mirroring ZapFast's `src/backend/worker.rs` architecture.
//!
//! Owns the `whatsapp_rust::bot::Bot` handle, `SqliteStore`, single-flight connection state,
//! and executes commands from Kotlin over a typed async bridge.

use std::collections::HashMap;
use std::collections::hash_map::RandomState;
use std::hash::{BuildHasher, Hasher};
use std::sync::{
    Arc, Mutex,
    atomic::{AtomicBool, AtomicU64, AtomicUsize, Ordering},
};

use anyhow::{Context, Result, anyhow, bail};
use base64::Engine as _;
use serde::Deserialize;
use serde_json::{Value, json};
use tokio::runtime::Runtime;
use whatsapp_rust::bot::{Bot, BotHandle};
use whatsapp_rust::client::Client;
use whatsapp_rust::download::MediaType;
use whatsapp_rust::wacore::types::message_ref::{MessageId, MessageRef};
use whatsapp_rust::{MediaRetryResult, MediaReuploadRequest};
use whatsapp_rust::media::{
    AudioOptions, DocumentOptions, ImageOptions, VideoOptions, audio_message, document_message,
    image_message, video_message,
};
use whatsapp_rust::pair_code::PairCodeOptions;
use whatsapp_rust::upload::UploadOptions;
use whatsapp_rust::send::{EditOptions, RevokeType};
use whatsapp_rust::store::SqliteStore;
use whatsapp_rust::types::events::{Event, EventHandler};
use whatsapp_rust::wacore::store::DevicePropsOverride;
use whatsapp_rust::wacore_binary::JidExt;
use whatsapp_rust::wacore_binary::jid::Jid;
use whatsapp_rust::{
    PresenceStatus, ProfilePictureLookup, ProfilePictureRequest, ProfilePictureTarget,
    ProfilePictureType, StatusSendOptions,
};
use whatsapp_rust::waproto::buffa::{Message as _, MessageField};
use whatsapp_rust::waproto::whatsapp as wa;

use crate::events::{extract_message, make_wire_event};

pub type EventSink = Arc<dyn Fn(Vec<u8>) + Send + Sync>;

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BridgeCommand {
    #[serde(rename = "type")]
    pub kind: String,
    #[serde(default)]
    pub client_msg_id: Option<String>,
    #[serde(default)]
    pub chat_jid: Option<String>,
    #[serde(default)]
    pub phone_number: Option<String>,
    #[serde(default)]
    pub text: Option<String>,
    #[serde(default)]
    pub target_msg_id: Option<String>,
    #[serde(default, alias = "fromMe")]
    pub target_from_me: Option<bool>,
    #[serde(default)]
    pub target_sender: Option<String>,
    #[serde(default)]
    pub reaction_emoji: Option<String>,
    #[serde(default)]
    pub msg_ids: Option<Vec<String>>,
    #[serde(default)]
    pub composing: Option<bool>,
    #[serde(default)]
    pub state: Option<String>,
    #[serde(default)]
    pub muted: Option<bool>,
    #[serde(default)]
    pub pinned: Option<bool>,
    #[serde(default, alias = "rawProtoBase64")]
    pub raw_proto_b64: Option<String>,
    #[serde(default)]
    pub dest_cache_path: Option<String>,
    #[serde(default)]
    pub reply_to_msg_id: Option<String>,
    #[serde(default)]
    pub reply_to_sender: Option<String>,
    #[serde(default)]
    pub reply_to_text: Option<String>,
    #[serde(default)]
    pub file_path: Option<String>,
    #[serde(default)]
    pub mime_type: Option<String>,
    #[serde(default)]
    pub file_name: Option<String>,
    #[serde(default)]
    pub caption: Option<String>,
    #[serde(default)]
    pub duration_sec: Option<u32>,
    #[serde(default)]
    pub ptt: Option<bool>,
    #[serde(default)]
    pub jpeg_thumb_base64: Option<String>,
    #[serde(default)]
    pub width: Option<u32>,
    #[serde(default)]
    pub height: Option<u32>,
    #[serde(default)]
    pub archived: Option<bool>,
    #[serde(default)]
    pub poll_question: Option<String>,
    #[serde(default)]
    pub poll_options: Option<Vec<String>>,
    #[serde(default)]
    pub selectable_count: Option<u32>,
    #[serde(default)]
    pub preview: Option<bool>,
    #[serde(default)]
    pub available: Option<bool>,
    #[serde(default)]
    pub disabled: Option<bool>,
    #[serde(default)]
    pub locked: Option<bool>,
    #[serde(default)]
    pub expiration_sec: Option<u32>,
    #[serde(default)]
    pub recipients: Option<Vec<String>>,
    #[serde(default)]
    pub count: Option<u32>,
    #[serde(default)]
    pub starred: Option<bool>,
    #[serde(default)]
    pub read: Option<bool>,
    #[serde(default)]
    pub label_id: Option<String>,
    #[serde(default)]
    pub label_name: Option<String>,
    #[serde(default)]
    pub label_color: Option<i32>,
    #[serde(default)]
    pub associated: Option<bool>,
    #[serde(default)]
    pub server_id: Option<u64>,
    #[serde(default)]
    pub invite_code: Option<String>,
    #[serde(default)]
    pub sender_jid: Option<String>,
    #[serde(default)]
    pub jids: Option<Vec<String>>,
    #[serde(default)]
    pub timestamp_ms: Option<i64>,
}

fn generate_message_secret() -> Vec<u8> {
    let mut secret = Vec::with_capacity(32);
    for i in 0..4u64 {
        let mut h = RandomState::new().build_hasher();
        h.write_u64(i);
        secret.extend_from_slice(&h.finish().to_le_bytes());
    }
    secret
}

struct WorkerEventHandler {
    sink: EventSink,
    paused_405: Arc<AtomicBool>,
    history_seen: Arc<AtomicUsize>,
    client_slot: Arc<Mutex<Option<Arc<Client>>>>,
    contacts: Arc<Mutex<HashMap<String, Value>>>,
}

impl WorkerEventHandler {
    fn emit(&self, ev_type: &str, payload: Value) {
        (self.sink)(make_wire_event(ev_type, payload));
    }

    fn handle_inbound_message(
        &self,
        msg: &wa::Message,
        info: &whatsapp_rust::types::message::MessageInfo,
    ) {
        let chat_jid = info.source.chat.to_string();
        let sender_jid = info.source.sender.to_string();
        let ts_ms = info.timestamp.timestamp_millis();

        // Route WhatsApp Status updates (`status@broadcast`) to StatusEntity
        if chat_jid == "status@broadcast" {
            let extracted = extract_message(msg);
            if !extracted.text.is_empty() || extracted.media_type.is_some() {
                self.emit(
                    "STATUS_UPDATE",
                    json!({
                        "id": info.id,
                        "authorJid": sender_jid,
                        "authorName": if info.push_name.is_empty() { sender_jid.as_str() } else { info.push_name.as_str() },
                        "previewText": extracted.text,
                        "ts": ts_ms,
                        "isMine": info.source.is_from_me,
                        "rawProtoBase64": extracted.raw_proto_b64,
                        "mediaType": extracted.media_type,
                        "mimeType": extracted.mime_type,
                    }),
                );
            }
            return;
        }

        // Handle reaction messages
        if let Some(rxn) = msg.reaction_message.as_option() {
            if let Some(key) = rxn.key.as_option() {
                self.emit(
                    "REACTION",
                    json!({
                        "chatJid": chat_jid,
                        "targetMsgId": key.id.clone().unwrap_or_default(),
                        "emoji": rxn.text.clone().unwrap_or_default(),
                        "sender": sender_jid,
                    }),
                );
            }
            return;
        }

        // Handle protocol edit / revoke messages
        if let Some(proto_msg) = msg.protocol_message.as_option() {
            if let Some(key) = proto_msg.key.as_option() {
                let target_id = key.id.clone().unwrap_or_default();
                if let Some(edited) = proto_msg.edited_message.as_option() {
                    let extracted = extract_message(edited);
                    self.emit(
                        "MESSAGE_EDITED",
                        json!({
                            "chatJid": chat_jid,
                            "msgId": target_id,
                            "text": extracted.text,
                            "rawProtoBase64": extracted.raw_proto_b64,
                        }),
                    );
                    return;
                }
                if proto_msg.r#type
                    == Some(wa::message::protocol_message::Type::REVOKE.into())
                {
                    self.emit(
                        "MESSAGE_REVOKED",
                        json!({
                            "chatJid": chat_jid,
                            "msgId": target_id,
                        }),
                    );
                    return;
                }
            }
        }

        let extracted = extract_message(msg);
        if extracted.text.is_empty() && extracted.media_type.is_none() {
            return;
        }

        let mut payload = json!({
            "chatJid": chat_jid,
            "sender": sender_jid,
            "msgId": info.id,
            "text": extracted.text,
            "ts": ts_ms,
            "fromMe": info.source.is_from_me,
            "pushName": info.push_name,
            "rawProtoBase64": extracted.raw_proto_b64,
        });
        if let Some(obj) = payload.as_object_mut() {
            if let Some(mt) = extracted.media_type {
                obj.insert("mediaType".into(), json!(mt));
            }
            if let Some(fnm) = extracted.file_name {
                obj.insert("fileName".into(), json!(fnm));
            }
            if let Some(mime) = extracted.mime_type {
                obj.insert("mimeType".into(), json!(mime));
            }
            if let Some(len) = extracted.file_length {
                obj.insert("fileLength".into(), json!(len));
            }
            if let Some(reply_id) = extracted.reply_to_msg_id {
                obj.insert("replyToMsgId".into(), json!(reply_id));
            }
        }
        self.emit("MESSAGE", payload);
    }
}

impl EventHandler for WorkerEventHandler {
    fn handle_event(&self, event: Arc<Event>) {
        match &*event {
            Event::PairingQrCode(qr) => {
                self.emit("QR_CODE", json!({ "code": qr.code }));
            }
            Event::PairingCode(pc) => {
                self.emit("PAIRING_CODE", json!({ "code": pc.code }));
            }
            Event::PairSuccess(_) => {
                self.emit("LINK_SUCCESS", json!({}));
            }
            Event::Connected(_) => {
                let push_name = self
                    .client_slot
                    .lock()
                    .ok()
                    .and_then(|g| g.clone())
                    .map(|c| c.push_name())
                    .unwrap_or_default();
                self.emit("CONNECTED", json!({ "pushName": push_name }));
                self.emit("LINK_SUCCESS", json!({}));
            }
            Event::SelfPushNameUpdated(ev) => {
                if !ev.new_name.is_empty() {
                    self.emit("SELF_PUSH_NAME", json!({ "pushName": ev.new_name }));
                }
            }
            Event::ClientOutdated(_) => {
                self.paused_405.store(true, Ordering::SeqCst);
                self.emit(
                    "CLIENT_OUTDATED_405",
                    json!({ "message": "Protocol update required (405)" }),
                );
            }
            Event::LoggedOut(info) => {
                self.emit(
                    "LOGGED_OUT_14D",
                    json!({ "reason": format!("{:?}", info.reason) }),
                );
            }
            Event::Disconnected(_) => {
                self.emit(
                    "RECONNECTING",
                    json!({ "attempt": 1, "reason": "disconnected" }),
                );
            }
            Event::ConnectFailure(f) => {
                self.emit(
                    "RECONNECTING",
                    json!({ "attempt": 1, "reason": format!("{:?}", f.reason) }),
                );
            }
            Event::UndecryptableMessage(u) => {
                self.emit(
                    "UNDECRYPTABLE",
                    json!({
                        "chatJid": u.info.source.chat.to_string(),
                        "msgId": u.info.id,
                        "ts": u.info.timestamp.timestamp_millis(),
                    }),
                );
            }
            Event::Messages(_) => {
                for inbound in event.messages() {
                    self.handle_inbound_message(&inbound.message, &inbound.info);
                }
            }
            Event::Receipt(receipt) => {
                self.emit(
                    "RECEIPT",
                    json!({
                        "chatJid": receipt.source.chat.to_string(),
                        "msgIds": receipt.message_ids,
                        "type": format!("{:?}", receipt.r#type).to_lowercase(),
                    }),
                );
            }
            Event::Presence(p) => {
                self.emit(
                    "PRESENCE",
                    json!({
                        "chatJid": p.from.to_non_ad().to_string(),
                        "available": matches!(p.status, PresenceStatus::Available),
                        "lastSeenMs": p.last_seen.map(|dt| dt.timestamp_millis()),
                    }),
                );
            }
            Event::ChatPresence(cp) => {
                self.emit(
                    "TYPING",
                    json!({
                        "chatJid": cp.source.chat.to_string(),
                        "sender": cp.source.sender.to_string(),
                        "state": format!("{:?}", cp.state).to_lowercase(),
                    }),
                );
            }
            Event::IncomingCall(call) => {
                self.emit(
                    "CALL_OFFER",
                    json!({
                        "callId": call.stanza_id,
                        "from": call.from.to_string(),
                    }),
                );
            }
            Event::HistorySync(lazy_hs) => {
                let raw = match lazy_hs.decompress() {
                    Ok(r) => r,
                    Err(e) => {
                        log::warn!("HistorySync decompress failed: {e}");
                        return;
                    }
                };
                let hs = match wa::HistorySync::decode(&mut raw.as_ref()) {
                    Ok(h) => h,
                    Err(e) => {
                        log::warn!("HistorySync protobuf decode failed: {e}");
                        return;
                    }
                };
                log::info!(
                    "HistorySync chunk received: type={:?}, conversations={}",
                    hs.sync_type,
                    hs.conversations.len()
                );
                // Build pushname & LID->PN lookup maps from HistorySync metadata
                let mut pushname_map: std::collections::HashMap<String, String> =
                    std::collections::HashMap::with_capacity(hs.pushnames.len());
                for p in &hs.pushnames {
                    if let (Some(id), Some(name)) = (p.id.as_deref(), p.pushname.as_deref()) {
                        if !id.is_empty() && !name.is_empty() {
                            pushname_map.insert(id.to_string(), name.to_string());
                        }
                    }
                }
                let mut lid_to_pn: std::collections::HashMap<String, String> =
                    std::collections::HashMap::with_capacity(hs.phone_number_to_lid_mappings.len());
                for m in &hs.phone_number_to_lid_mappings {
                    if let (Some(lid), Some(pn)) = (m.lid_jid.as_deref(), m.pn_jid.as_deref()) {
                        if !lid.is_empty() && !pn.is_empty() {
                            lid_to_pn.insert(lid.to_string(), pn.to_string());
                        }
                    }
                }

                // Emit status updates from HistorySync.status_v3_messages
                for wm in &hs.status_v3_messages {
                    let Some(key) = wm.key.as_option() else { continue; };
                    let Some(raw_msg) = wm.message.as_option() else { continue; };
                    let extracted = extract_message(raw_msg);
                    if extracted.text.is_empty() && extracted.media_type.is_none() {
                        continue;
                    }
                    let author_jid = key
                        .participant
                        .as_deref()
                        .filter(|s| !s.is_empty())
                        .or(key.remote_jid.as_deref())
                        .unwrap_or("status@broadcast");
                    let author_name = wm
                        .push_name
                        .as_deref()
                        .filter(|s| !s.is_empty())
                        .or_else(|| pushname_map.get(author_jid).map(|s| s.as_str()))
                        .unwrap_or_else(|| author_jid.split('@').next().unwrap_or("Contact"));
                    let ts_ms = wm.message_timestamp.unwrap_or(0) as i64 * 1000;
                    self.emit(
                        "STATUS_UPDATE",
                        json!({
                            "id": key.id.clone().unwrap_or_default(),
                            "authorJid": author_jid,
                            "authorName": author_name,
                            "previewText": extracted.text,
                            "ts": ts_ms,
                            "isMine": key.from_me.unwrap_or(false),
                            "rawProtoBase64": extracted.raw_proto_b64,
                            "mediaType": extracted.media_type,
                            "mimeType": extracted.mime_type,
                        }),
                    );
                }

                let total = hs.conversations.len();
                let mut chats_batch = Vec::with_capacity(50);
                let mut msgs_batch = Vec::with_capacity(200);

                for (idx, conv) in hs.conversations.iter().enumerate() {
                    if conv.id == "status@broadcast" {
                        for hm in &conv.messages {
                            let Some(wm) = hm.message.as_option() else { continue; };
                            let Some(key) = wm.key.as_option() else { continue; };
                            let Some(raw_msg) = wm.message.as_option() else { continue; };
                            let extracted = extract_message(raw_msg);
                            if extracted.text.is_empty() && extracted.media_type.is_none() {
                                continue;
                            }
                            let author_jid = key
                                .participant
                                .as_deref()
                                .filter(|s| !s.is_empty())
                                .unwrap_or("status@broadcast");
                            let author_name = wm
                                .push_name
                                .as_deref()
                                .filter(|s| !s.is_empty())
                                .or_else(|| pushname_map.get(author_jid).map(|s| s.as_str()))
                                .unwrap_or_else(|| author_jid.split('@').next().unwrap_or("Contact"));
                            let ts_ms = wm.message_timestamp.unwrap_or(0) as i64 * 1000;
                            self.emit(
                                "STATUS_UPDATE",
                                json!({
                                    "id": key.id.clone().unwrap_or_default(),
                                    "authorJid": author_jid,
                                    "authorName": author_name,
                                    "previewText": extracted.text,
                                    "ts": ts_ms,
                                    "isMine": key.from_me.unwrap_or(false),
                                    "rawProtoBase64": extracted.raw_proto_b64,
                                    "mediaType": extracted.media_type,
                                    "mimeType": extracted.mime_type,
                                }),
                            );
                        }
                        continue;
                    }

                    let raw_conv_jid = conv.id.as_str();
                    let is_group = raw_conv_jid.ends_with("@g.us");
                    let resolved_pn = lid_to_pn
                        .get(raw_conv_jid)
                        .map(|s| s.as_str())
                        .or(conv.pn_jid.as_deref().filter(|s| !s.is_empty()))
                        .unwrap_or(raw_conv_jid);
                    // Canonicalize @lid chats to @s.whatsapp.net whenever mapping is known
                    let chat_jid = if raw_conv_jid.ends_with("@lid") && resolved_pn.ends_with("@s.whatsapp.net") {
                        resolved_pn.to_string()
                    } else {
                        raw_conv_jid.to_string()
                    };
                    let phone = resolved_pn.split('@').next().unwrap_or("").to_string();
                    let display_name = conv
                        .name
                        .as_deref()
                        .filter(|s| !s.is_empty())
                        .or(conv.display_name.as_deref().filter(|s| !s.is_empty()))
                        .or_else(|| pushname_map.get(&chat_jid).map(|s| s.as_str()))
                        .or_else(|| pushname_map.get(resolved_pn).map(|s| s.as_str()))
                        .unwrap_or(&phone)
                        .to_string();

                    let mut last_ts_ms = conv.conversation_timestamp.unwrap_or(0) as i64 * 1000;
                    let mut last_preview = String::new();

                    for hm in &conv.messages {
                        let Some(wm) = hm.message.as_option() else {
                            continue;
                        };
                        let Some(key) = wm.key.as_option() else {
                            continue;
                        };
                        let Some(raw_msg) = wm.message.as_option() else {
                            continue;
                        };
                        let extracted = extract_message(raw_msg);
                        if extracted.text.is_empty() && extracted.media_type.is_none() {
                            continue;
                        }
                        let ts_ms = wm.message_timestamp.unwrap_or(0) as i64 * 1000;
                        if ts_ms >= last_ts_ms && !extracted.text.is_empty() {
                            last_ts_ms = ts_ms;
                            last_preview = extracted.text.clone();
                        } else if last_preview.is_empty() && !extracted.text.is_empty() {
                            last_preview = extracted.text.clone();
                        }

                        let sender = key
                            .participant
                            .as_deref()
                            .filter(|s| !s.is_empty())
                            .unwrap_or(&chat_jid);
                        let sender_name = wm
                            .push_name
                            .as_deref()
                            .filter(|s| !s.is_empty())
                            .unwrap_or(&display_name);

                        msgs_batch.push(json!({
                            "chatJid": chat_jid,
                            "senderJid": sender,
                            "senderName": sender_name,
                            "msgId": key.id.clone().unwrap_or_default(),
                            "text": extracted.text,
                            "tsMs": ts_ms,
                            "fromMe": key.from_me.unwrap_or(false),
                            "mediaType": extracted.media_type,
                            "fileName": extracted.file_name,
                            "mimeType": extracted.mime_type,
                            "fileLength": extracted.file_length,
                            "rawProtoBase64": extracted.raw_proto_b64,
                        }));
                    }

                    chats_batch.push(json!({
                        "jid": chat_jid,
                        "displayName": display_name,
                        "phone": phone,
                        "lastPreview": last_preview,
                        "lastTsMs": last_ts_ms,
                        "unreadCount": conv.unread_count.unwrap_or(0),
                        "isPinned": conv.pinned.unwrap_or(0) > 0,
                        "isArchived": conv.archived.unwrap_or(false),
                        "isGroup": is_group,
                    }));

                    if msgs_batch.len() >= 200 || chats_batch.len() >= 50 {
                        let seen = self
                            .history_seen
                            .fetch_add(msgs_batch.len(), Ordering::Relaxed)
                            + msgs_batch.len();
                        self.emit(
                            "HISTORY_SYNC_DATA",
                            json!({ "chats": chats_batch, "messages": msgs_batch, "done": false }),
                        );
                        self.emit(
                            "HISTORY_SYNC_CHUNK",
                            json!({ "chats": idx + 1, "total": total, "messages": seen, "done": false }),
                        );
                        chats_batch.clear();
                        msgs_batch.clear();
                    }
                }

                let seen = self
                    .history_seen
                    .fetch_add(msgs_batch.len(), Ordering::Relaxed)
                    + msgs_batch.len();
                self.emit(
                    "HISTORY_SYNC_DATA",
                    json!({ "chats": chats_batch, "messages": msgs_batch, "done": true }),
                );
                self.emit(
                    "HISTORY_SYNC_CHUNK",
                    json!({ "chats": total, "total": total, "messages": seen, "done": true }),
                );
                if !hs.pushnames.is_empty() {
                    if let Ok(mut map) = self.contacts.lock() {
                        for pn in &hs.pushnames {
                            let jid = pn.id.clone().unwrap_or_default();
                            let name = pn.pushname.clone().unwrap_or_default();
                            if !jid.is_empty() && !name.is_empty() {
                                let phone = jid.split('@').next().unwrap_or("").to_string();
                                map.entry(jid.clone()).or_insert_with(|| {
                                    json!({ "jid": jid, "name": name, "phone": phone })
                                });
                            }
                        }
                    }
                }
            }
            Event::ArchiveUpdate(u) => {
                self.emit(
                    "ARCHIVE_UPDATE",
                    json!({
                        "chatJid": u.jid.to_string(),
                        "archived": u.action.archived.unwrap_or(false),
                    }),
                );
            }
            Event::MuteUpdate(u) => {
                self.emit(
                    "MUTE_UPDATE",
                    json!({
                        "chatJid": u.jid.to_string(),
                        "muted": u.action.muted.unwrap_or(false),
                    }),
                );
            }
            Event::PinUpdate(u) => {
                self.emit(
                    "PIN_UPDATE",
                    json!({
                        "chatJid": u.jid.to_string(),
                        "pinned": u.action.pinned.unwrap_or(false),
                    }),
                );
            }
            Event::LockChatUpdate(u) => {
                self.emit(
                    "CHAT_LOCK_UPDATE",
                    json!({
                        "chatJid": u.jid.to_string(),
                        "locked": u.action.locked.unwrap_or(false),
                    }),
                );
            }
            Event::UserStatusMuteUpdate(u) => {
                self.emit(
                    "STATUS_MUTE_UPDATE",
                    json!({
                        "chatJid": u.jid.to_string(),
                        "muted": u.muted,
                    }),
                );
            }
            Event::DeleteChatUpdate(u) => {
                self.emit(
                    "DELETE_CHAT_UPDATE",
                    json!({
                        "chatJid": u.jid.to_string(),
                    }),
                );
            }
            Event::ClearChatUpdate(u) => {
                self.emit(
                    "CLEAR_CHAT_UPDATE",
                    json!({
                        "chatJid": u.jid.to_string(),
                    }),
                );
            }
            Event::DeleteMessageForMeUpdate(u) => {
                self.emit(
                    "DELETE_MSG_FOR_ME_UPDATE",
                    json!({
                        "chatJid": u.chat_jid.to_string(),
                        "msgId": u.message_id,
                    }),
                );
            }
            Event::MarkChatAsReadUpdate(u) => {
                self.emit(
                    "MARK_READ_UPDATE",
                    json!({
                        "chatJid": u.jid.to_string(),
                        "read": u.action.read.unwrap_or(true),
                    }),
                );
            }
            Event::StarUpdate(u) => {
                self.emit(
                    "STAR_UPDATE",
                    json!({
                        "chatJid": u.chat_jid.to_string(),
                        "msgId": u.message_id,
                        "starred": u.action.starred.unwrap_or(false),
                    }),
                );
            }
            Event::FavoritesUpdate(u) => {
                let jids: Vec<String> = u
                    .action
                    .favorites
                    .iter()
                    .filter_map(|f| f.id.clone())
                    .collect();
                self.emit("FAVORITES_UPDATE", json!({ "jids": jids }));
            }
            Event::DisableLinkPreviewsUpdate(u) => {
                self.emit(
                    "DISABLE_LINK_PREVIEWS_UPDATE",
                    json!({ "disabled": u.previews_disabled }),
                );
            }
            Event::ContactUpdate(u) => {
                let jid = u.jid.to_string();
                let name = u
                    .action
                    .full_name
                    .as_deref()
                    .filter(|s| !s.is_empty())
                    .or(u.action.first_name.as_deref().filter(|s| !s.is_empty()))
                    .unwrap_or("")
                    .to_string();
                if !name.is_empty() {
                    let phone = jid.split('@').next().unwrap_or("").to_string();
                    let entry = json!({ "jid": jid, "name": name, "phone": phone });
                    if let Ok(mut map) = self.contacts.lock() {
                        map.insert(jid, entry);
                        let list: Vec<Value> = map.values().cloned().collect();
                        self.emit("CONTACTS_SYNC", json!({ "contacts": list }));
                    }
                }
            }
            _ => {}
        }
    }
}

pub struct BridgeRuntime {
    rt: Runtime,
    state: Mutex<BridgeState>,
    paused_405: Arc<AtomicBool>,
    history_seen: Arc<AtomicUsize>,
    last_reconnect_ms: Arc<AtomicU64>,
    client_slot: Arc<Mutex<Option<Arc<Client>>>>,
    contacts: Arc<Mutex<HashMap<String, Value>>>,
}

#[derive(Default)]
struct BridgeState {
    db_path: Option<String>,
    handle: Option<BotHandle>,
    sink: Option<EventSink>,
}

impl BridgeRuntime {
    pub fn new() -> Result<Self> {
        let rt = tokio::runtime::Builder::new_multi_thread()
            .worker_threads(2)
            .enable_all()
            .build()
            .context("Failed to initialize Tokio runtime")?;
        Ok(Self {
            rt,
            state: Mutex::new(BridgeState::default()),
            paused_405: Arc::new(AtomicBool::new(false)),
            history_seen: Arc::new(AtomicUsize::new(0)),
            last_reconnect_ms: Arc::new(AtomicU64::new(0)),
            client_slot: Arc::new(Mutex::new(None)),
            contacts: Arc::new(Mutex::new(HashMap::new())),
        })
    }

    /// Idempotent connect: if already connected to the same `db_path`, skips duplicate session creation.
    pub fn connect(&self, db_path: String, sink: EventSink) -> Result<()> {
        {
            let mut st = self.state.lock().unwrap();
            if st.handle.is_some() && st.db_path.as_deref() == Some(db_path.as_str()) {
                st.sink = Some(sink);
                return Ok(());
            }
            if let Some(old_handle) = st.handle.take() {
                drop(old_handle);
            }
            st.db_path = Some(db_path.clone());
            st.sink = Some(sink.clone());
        }

        self.paused_405.store(false, Ordering::SeqCst);
        self.history_seen.store(0, Ordering::SeqCst);

        let paused_405 = self.paused_405.clone();
        let history_seen = self.history_seen.clone();
        let client_slot = self.client_slot.clone();
        let contacts = self.contacts.clone();
        let err_sink = sink.clone();

        let bot_result: Result<BotHandle> = self.rt.block_on(async move {
            let store = SqliteStore::open(&db_path)
                .await
                .context("Failed to open whatsapp-rust SqliteStore")?;

            let handler = WorkerEventHandler {
                sink,
                paused_405,
                history_seen,
                client_slot: client_slot.clone(),
                contacts,
            };

            let mut history_cfg = wa::device_props::HistorySyncConfig::default();
            history_cfg.inline_initial_payload_in_e2_ee_msg = Some(true);
            history_cfg.support_bot_user_agent_chat_history = Some(true);
            history_cfg.support_cag_reactions_and_polls = Some(true);
            history_cfg.support_recent_sync_chunk_message_count_tuning = Some(true);
            history_cfg.support_hosted_group_msg = Some(true);
            history_cfg.support_biz_hosted_msg = Some(true);
            history_cfg.support_fbid_bot_chat_history = Some(true);
            history_cfg.support_message_association = Some(true);
            history_cfg.support_call_log_history = Some(true);
            history_cfg.support_group_history = Some(true);
            history_cfg.full_sync_days_limit = Some(365);
            history_cfg.on_demand_ready = Some(true);
            history_cfg.complete_on_demand_ready = Some(true);

            let bot = Bot::builder()
                .with_backend(store)
                .with_device_props(
                    DevicePropsOverride::new()
                        .with_os("WhatsFork Android".to_string())
                        .with_platform_type(wa::device_props::PlatformType::UWP)
                        .with_require_full_sync(true)
                        .with_history_sync_config(history_cfg),
                )
                .with_event_handler(handler)
                .build()
                .await
                .context("Failed to build whatsapp-rust Bot")?;

            let handle = bot.spawn();
            *client_slot.lock().unwrap() = Some(handle.client());
            Ok(handle)
        });

        match bot_result {
            Ok(handle) => {
                self.state.lock().unwrap().handle = Some(handle);
                Ok(())
            }
            Err(err) => {
                (err_sink)(make_wire_event("STOPPED", json!({ "reason": err.to_string() })));
                Err(err)
            }
        }
    }

    pub fn disconnect(&self) {
        let sink = {
            let mut st = self.state.lock().unwrap();
            st.handle.take();
            st.db_path = None;
            st.sink.clone()
        };
        *self.client_slot.lock().unwrap() = None;
        if let Some(s) = sink {
            (s)(make_wire_event("STOPPED", json!({ "reason": "disconnected" })));
        }
    }

    pub fn send_command(&self, raw_json: &[u8]) -> Result<Vec<u8>> {
        let cmd: BridgeCommand =
            serde_json::from_slice(raw_json).context("Invalid bridge command JSON")?;

        if self.paused_405.load(Ordering::SeqCst) && cmd.kind != "LOGOUT" {
            bail!("paused on 405 ClientOutdated");
        }

        let client = self
            .client_slot
            .lock()
            .unwrap()
            .clone()
            .ok_or_else(|| anyhow!("bridge not initialized"))?;

        let sink = self.state.lock().unwrap().sink.clone();
        let contacts_ref = self.contacts.clone();
        let last_reconnect_ms = self.last_reconnect_ms.clone();

        self.rt.block_on(async move {
            match cmd.kind.as_str() {
                "START_LOGIN_QR" => Ok(serde_json::to_vec(&json!({ "ok": true }))?),
                "START_LOGIN_CODE" => {
                    let phone: String = cmd
                        .phone_number
                        .unwrap_or_default()
                        .chars()
                        .filter(|c| c.is_ascii_digit())
                        .collect();
                    if phone.len() < 7 {
                        bail!("enter a valid phone number with country code");
                    }
                    let code = client
                        .pair_with_code(PairCodeOptions {
                            phone_number: phone,
                            ..Default::default()
                        })
                        .await
                        .map_err(|e| anyhow!("pair_with_code failed: {e}"))?;
                    if let Some(s) = sink {
                        (s)(make_wire_event("PAIRING_CODE", json!({ "code": code })));
                    }
                    Ok(serde_json::to_vec(&json!({ "code": code }))?)
                }
                "RECONNECT_NETWORK" => {
                    // Always force reconnect on real network handoffs (debounced to 3s)
                    // so half-open/zombie TCP sockets after Wi-Fi<->5G or Doze recover immediately.
                    let now_ms = std::time::SystemTime::now()
                        .duration_since(std::time::UNIX_EPOCH)
                        .map(|d| d.as_millis() as u64)
                        .unwrap_or(0);
                    let prev_ms = last_reconnect_ms.load(Ordering::SeqCst);
                    let should_reconnect = !client.is_socket_connected()
                        || now_ms.saturating_sub(prev_ms) >= 3_000;
                    if should_reconnect {
                        last_reconnect_ms.store(now_ms, Ordering::SeqCst);
                        client.reconnect_immediately().await;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true, "reconnected": should_reconnect }))?)
                }
                "LOGOUT" => {
                    let _report = client.logout().await;
                    if let Some(s) = sink {
                        (s)(make_wire_event(
                            "LOGGED_OUT_14D",
                            json!({ "reason": "user_logout" }),
                        ));
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SEND_TEXT" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SEND_TEXT"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    let text = cmd.text.unwrap_or_default();

                    let mut msg = wa::Message::default();
                    let reply_id = cmd.reply_to_msg_id.filter(|s| !s.is_empty());
                    let exp_sec = cmd.expiration_sec.filter(|&e| e > 0);
                    if reply_id.is_some() || exp_sec.is_some() {
                        let mut ctx = wa::ContextInfo::default();
                        if let Some(rid) = reply_id {
                            ctx.stanza_id = Some(rid);
                            if let Some(sender) = cmd.reply_to_sender.filter(|s| !s.is_empty()) {
                                ctx.participant = Some(sender);
                            }
                            if let Some(quoted_text) = cmd.reply_to_text.filter(|s| !s.is_empty()) {
                                let mut quoted = wa::Message::default();
                                quoted.conversation = Some(quoted_text);
                                ctx.quoted_message = MessageField::some(quoted);
                            }
                        }
                        if let Some(exp) = exp_sec {
                            ctx.expiration = Some(exp);
                        }
                        let mut ext = wa::message::ExtendedTextMessage::default();
                        ext.text = Some(text);
                        ext.context_info = MessageField::some(ctx);
                        msg.extended_text_message = MessageField::some(ext);
                    } else {
                        msg.conversation = Some(text);
                    }

                    let resp = client
                        .send_message(jid, msg)
                        .await
                        .map_err(|e| anyhow!("send_message failed: {e}"))?;

                    Ok(serde_json::to_vec(&json!({
                        "serverId": resp.message_id.to_string(),
                        "clientMsgId": cmd.client_msg_id.unwrap_or_default(),
                    }))?)
                }
                "SEND_REACTION" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SEND_REACTION"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    let target_id = cmd
                        .target_msg_id
                        .ok_or_else(|| anyhow!("targetMsgId required for SEND_REACTION"))?;
                    let emoji = cmd.reaction_emoji.unwrap_or_default();
                    let mut key = wa::MessageKey::default();
                    key.remote_jid = Some(chat_jid_str);
                    key.from_me = Some(cmd.target_from_me.unwrap_or(false));
                    key.id = Some(target_id);
                    key.participant = cmd.target_sender;
                    client
                        .send_reaction_raw(jid, key, &emoji)
                        .await
                        .map_err(|e| anyhow!("send_reaction_raw failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "EDIT_MESSAGE" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for EDIT_MESSAGE"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    let target_id = cmd
                        .target_msg_id
                        .ok_or_else(|| anyhow!("targetMsgId required for EDIT_MESSAGE"))?;
                    let mut edited = wa::Message::default();
                    edited.conversation = Some(cmd.text.unwrap_or_default());
                    client
                        .edit_message_raw(jid, target_id, edited, EditOptions::default())
                        .await
                        .map_err(|e| anyhow!("edit_message_raw failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "REVOKE_MESSAGE" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for REVOKE_MESSAGE"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    let target_id = cmd
                        .target_msg_id
                        .ok_or_else(|| anyhow!("targetMsgId required for REVOKE_MESSAGE"))?;
                    client
                        .revoke_message_raw(jid, target_id, RevokeType::Sender)
                        .await
                        .map_err(|e| anyhow!("revoke_message_raw failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "MARK_READ" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for MARK_READ"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    let ids = cmd.msg_ids.unwrap_or_default();
                    let id_refs: Vec<&str> = ids.iter().map(String::as_str).collect();
                    if !id_refs.is_empty() {
                        client
                            .mark_as_read(&jid, None, &id_refs)
                            .await
                            .map_err(|e| anyhow!("mark_as_read failed: {e}"))?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SEND_TYPING" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SEND_TYPING"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    let is_composing = cmd.composing.unwrap_or_else(|| {
                        !matches!(cmd.state.as_deref(), Some("paused"))
                    });
                    if is_composing {
                        client.chatstate().send_composing(&jid).await?;
                    } else {
                        client.chatstate().send_paused(&jid).await?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SET_MUTED" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SET_MUTED"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    if cmd.muted.unwrap_or(false) {
                        client.chat_actions().mute_chat(&jid).await?;
                    } else {
                        client.chat_actions().unmute_chat(&jid).await?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SET_PINNED" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SET_PINNED"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    if cmd.pinned.unwrap_or(false) {
                        client.chat_actions().pin_chat(&jid).await?;
                    } else {
                        client.chat_actions().unpin_chat(&jid).await?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SEND_IMAGE" => {
                    let chat_jid = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SEND_IMAGE"))?;
                    let file_path = cmd
                        .file_path
                        .ok_or_else(|| anyhow!("filePath required for SEND_IMAGE"))?;
                    let jid: Jid = chat_jid.parse().context("invalid chatJid")?;
                    let bytes = tokio::fs::read(&file_path)
                        .await
                        .with_context(|| format!("failed to read {file_path}"))?;
                    let mime = cmd.mime_type.unwrap_or_else(|| "image/jpeg".to_string());
                    let upload = client
                        .upload(bytes, MediaType::Image, UploadOptions::default())
                        .await
                        .context("image upload failed")?;
                    let mut opts = ImageOptions::default().with_mimetype(mime);
                    if let Some(cap) = cmd.caption.filter(|s| !s.is_empty()) {
                        opts = opts.with_caption(cap);
                    }
                    if let Some(thumb_b64) = cmd.jpeg_thumb_base64.filter(|s| !s.is_empty()) {
                        if let Ok(thumb) = base64::engine::general_purpose::STANDARD.decode(&thumb_b64) {
                            opts.jpeg_thumbnail = Some(thumb);
                        }
                    }
                    let mut msg = image_message(upload, opts);
                    if let Some(img) = msg.image_message.as_option_mut() {
                        if cmd.width.is_some() {
                            img.width = cmd.width;
                        }
                        if cmd.height.is_some() {
                            img.height = cmd.height;
                        }
                    }
                    let raw_proto_b64 = base64::engine::general_purpose::STANDARD.encode(msg.encode_to_vec());
                    let resp = client.send_message(jid, msg).await?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                        "rawProtoBase64": raw_proto_b64,
                    }))?)
                }
                "SEND_VIDEO" => {
                    let chat_jid = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SEND_VIDEO"))?;
                    let file_path = cmd
                        .file_path
                        .ok_or_else(|| anyhow!("filePath required for SEND_VIDEO"))?;
                    let jid: Jid = chat_jid.parse().context("invalid chatJid")?;
                    let bytes = tokio::fs::read(&file_path)
                        .await
                        .with_context(|| format!("failed to read {file_path}"))?;
                    let mime = cmd.mime_type.unwrap_or_else(|| "video/mp4".to_string());
                    let upload = client
                        .upload(bytes, MediaType::Video, UploadOptions::default())
                        .await
                        .context("video upload failed")?;
                    let mut opts = VideoOptions::default().with_mimetype(mime);
                    if let Some(cap) = cmd.caption.filter(|s| !s.is_empty()) {
                        opts = opts.with_caption(cap);
                    }
                    opts.duration_seconds = cmd.duration_sec;
                    if let Some(thumb_b64) = cmd.jpeg_thumb_base64.filter(|s| !s.is_empty()) {
                        if let Ok(thumb) = base64::engine::general_purpose::STANDARD.decode(&thumb_b64) {
                            opts.jpeg_thumbnail = Some(thumb);
                        }
                    }
                    let mut msg = video_message(upload, opts);
                    if let Some(vid) = msg.video_message.as_option_mut() {
                        if cmd.width.is_some() {
                            vid.width = cmd.width;
                        }
                        if cmd.height.is_some() {
                            vid.height = cmd.height;
                        }
                    }
                    let raw_proto_b64 = base64::engine::general_purpose::STANDARD.encode(msg.encode_to_vec());
                    let resp = client.send_message(jid, msg).await?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                        "rawProtoBase64": raw_proto_b64,
                    }))?)
                }
                "SEND_DOCUMENT" => {
                    let chat_jid = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SEND_DOCUMENT"))?;
                    let file_path = cmd
                        .file_path
                        .ok_or_else(|| anyhow!("filePath required for SEND_DOCUMENT"))?;
                    let jid: Jid = chat_jid.parse().context("invalid chatJid")?;
                    let bytes = tokio::fs::read(&file_path)
                        .await
                        .with_context(|| format!("failed to read {file_path}"))?;
                    let mime = cmd
                        .mime_type
                        .unwrap_or_else(|| "application/octet-stream".to_string());
                    let name = cmd.file_name.unwrap_or_else(|| "document".to_string());
                    let upload = client
                        .upload(bytes, MediaType::Document, UploadOptions::default())
                        .await
                        .context("document upload failed")?;
                    let mut opts = DocumentOptions::default()
                        .with_mimetype(mime)
                        .with_file_name(name.clone())
                        .with_title(name);
                    if let Some(cap) = cmd.caption.filter(|s| !s.is_empty()) {
                        opts = opts.with_caption(cap);
                    }
                    let msg = document_message(upload, opts);
                    let raw_proto_b64 = base64::engine::general_purpose::STANDARD.encode(msg.encode_to_vec());
                    let resp = client.send_message(jid, msg).await?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                        "rawProtoBase64": raw_proto_b64,
                    }))?)
                }
                "SEND_VOICE" => {
                    let chat_jid = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SEND_VOICE"))?;
                    let file_path = cmd
                        .file_path
                        .ok_or_else(|| anyhow!("filePath required for SEND_VOICE"))?;
                    let jid: Jid = chat_jid.parse().context("invalid chatJid")?;
                    let bytes = tokio::fs::read(&file_path)
                        .await
                        .with_context(|| format!("failed to read {file_path}"))?;
                    let mime = cmd
                        .mime_type
                        .unwrap_or_else(|| "audio/ogg; codecs=opus".to_string());
                    let upload = client
                        .upload(bytes, MediaType::Audio, UploadOptions::default())
                        .await
                        .context("voice upload failed")?;
                    let mut opts = AudioOptions::default()
                        .with_mimetype(mime)
                        .with_ptt(cmd.ptt.unwrap_or(true));
                    if let Some(sec) = cmd.duration_sec {
                        opts = opts.with_duration_seconds(sec);
                    }
                    let msg = audio_message(upload, opts);
                    let raw_proto_b64 = base64::engine::general_purpose::STANDARD.encode(msg.encode_to_vec());
                    let resp = client.send_message(jid, msg).await?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                        "rawProtoBase64": raw_proto_b64,
                    }))?)
                }
                "DOWNLOAD_MEDIA" => {
                    let proto_b64 = cmd
                        .raw_proto_b64
                        .ok_or_else(|| anyhow!("rawProtoBase64 required for DOWNLOAD_MEDIA"))?;
                    let dest = cmd
                        .dest_cache_path
                        .ok_or_else(|| anyhow!("destCachePath required for DOWNLOAD_MEDIA"))?;
                    let raw = base64::engine::general_purpose::STANDARD
                        .decode(&proto_b64)
                        .context("invalid base64 protobuf")?;
                    let mut slice = raw.as_slice();
                    let msg = wa::Message::decode(&mut slice)
                        .context("invalid wa::Message protobuf")?;
                    let inner = crate::events::unwrap_message(&msg);
                    let file = std::fs::File::create(&dest)
                        .with_context(|| format!("failed to create {dest}"))?;
                    let mut fallback_thumb: Option<&[u8]> = None;
                    let mut media_key_bytes: Option<&[u8]> = None;
                    let dl_res = if let Some(img) = inner.image_message.as_option() {
                        fallback_thumb = img.jpeg_thumbnail.as_deref().filter(|b| !b.is_empty());
                        media_key_bytes = img.media_key.as_deref();
                        client
                            .download_to_writer(img, file, Default::default())
                            .await
                            .map(|_| ())
                            .map_err(anyhow::Error::from)
                    } else if let Some(vid) = inner.video_message.as_option() {
                        fallback_thumb = vid.jpeg_thumbnail.as_deref().filter(|b| !b.is_empty());
                        media_key_bytes = vid.media_key.as_deref();
                        client
                            .download_to_writer(vid, file, Default::default())
                            .await
                            .map(|_| ())
                            .map_err(anyhow::Error::from)
                    } else if let Some(doc) = inner.document_message.as_option() {
                        media_key_bytes = doc.media_key.as_deref();
                        client
                            .download_to_writer(doc, file, Default::default())
                            .await
                            .map(|_| ())
                            .map_err(anyhow::Error::from)
                    } else if let Some(aud) = inner.audio_message.as_option() {
                        media_key_bytes = aud.media_key.as_deref();
                        client
                            .download_to_writer(aud, file, Default::default())
                            .await
                            .map(|_| ())
                            .map_err(anyhow::Error::from)
                    } else if let Some(stk) = inner.sticker_message.as_option() {
                        media_key_bytes = stk.media_key.as_deref();
                        client
                            .download_to_writer(stk, file, Default::default())
                            .await
                            .map(|_| ())
                            .map_err(anyhow::Error::from)
                    } else {
                        Err(anyhow!("message contains no downloadable media"))
                    };
                    let mut final_res = dl_res;
                    if final_res.is_err() {
                        // Expired CDN URL: ask primary phone to re-upload via WhatsApp MediaRetry receipt
                        if let (Some(chat_str), Some(msg_id_str), Some(key_slice)) = (
                            cmd.chat_jid.as_deref().filter(|s| !s.is_empty()),
                            cmd.target_msg_id.as_deref().filter(|s| !s.is_empty()),
                            media_key_bytes.filter(|b| b.len() == 32),
                        ) {
                            if let (Ok(chat_jid), Ok(msg_id)) =
                                (chat_str.parse::<Jid>(), MessageId::new(msg_id_str))
                            {
                                let from_me = cmd.target_from_me.unwrap_or(false);
                                let sender_parsed = cmd
                                    .sender_jid
                                    .as_deref()
                                    .filter(|s| !s.is_empty())
                                    .and_then(|s| s.parse::<Jid>().ok())
                                    .filter(|j| !j.user.is_empty());
                                if let Ok(target) = MessageRef::new(
                                    &chat_jid,
                                    msg_id,
                                    sender_parsed.as_ref(),
                                    from_me,
                                ) {
                                    let mut key_arr = [0u8; 32];
                                    key_arr.copy_from_slice(key_slice);
                                    let req = MediaReuploadRequest {
                                        target,
                                        media_key: &key_arr,
                                    };
                                    log::info!(
                                        "DOWNLOAD_MEDIA: requesting media reupload for msg={msg_id_str} chat={chat_str}"
                                    );
                                    match client.media_reupload().request(&req).await {
                                        Ok(MediaRetryResult::Success { direct_path }) => {
                                            log::info!(
                                                "DOWNLOAD_MEDIA: media reupload succeeded for msg={msg_id_str}, retrying CDN download"
                                            );
                                            if let Ok(retry_file) = std::fs::File::create(&dest) {
                                                final_res = if let Some(img) = inner.image_message.as_option() {
                                                    let mut updated = img.clone();
                                                    updated.direct_path = Some(direct_path);
                                                    updated.url = None;
                                                    client
                                                        .download_to_writer(&updated, retry_file, Default::default())
                                                        .await
                                                        .map(|_| ())
                                                        .map_err(anyhow::Error::from)
                                                } else if let Some(vid) = inner.video_message.as_option() {
                                                    let mut updated = vid.clone();
                                                    updated.direct_path = Some(direct_path);
                                                    updated.url = None;
                                                    client
                                                        .download_to_writer(&updated, retry_file, Default::default())
                                                        .await
                                                        .map(|_| ())
                                                        .map_err(anyhow::Error::from)
                                                } else if let Some(doc) = inner.document_message.as_option() {
                                                    let mut updated = doc.clone();
                                                    updated.direct_path = Some(direct_path);
                                                    updated.url = None;
                                                    client
                                                        .download_to_writer(&updated, retry_file, Default::default())
                                                        .await
                                                        .map(|_| ())
                                                        .map_err(anyhow::Error::from)
                                                } else if let Some(aud) = inner.audio_message.as_option() {
                                                    let mut updated = aud.clone();
                                                    updated.direct_path = Some(direct_path);
                                                    updated.url = None;
                                                    client
                                                        .download_to_writer(&updated, retry_file, Default::default())
                                                        .await
                                                        .map(|_| ())
                                                        .map_err(anyhow::Error::from)
                                                } else if let Some(stk) = inner.sticker_message.as_option() {
                                                    let mut updated = stk.clone();
                                                    updated.direct_path = Some(direct_path);
                                                    updated.url = None;
                                                    client
                                                        .download_to_writer(&updated, retry_file, Default::default())
                                                        .await
                                                        .map(|_| ())
                                                        .map_err(anyhow::Error::from)
                                                } else {
                                                    Err(anyhow!("message contains no downloadable media"))
                                                };
                                            }
                                        }
                                        Ok(other) => {
                                            log::warn!("DOWNLOAD_MEDIA: media reupload status={other:?}");
                                        }
                                        Err(re_err) => {
                                            log::warn!("DOWNLOAD_MEDIA: media reupload failed: {re_err}");
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if let Err(err) = final_res {
                        if let Some(thumb_bytes) = fallback_thumb {
                            std::fs::write(&dest, thumb_bytes)
                                .with_context(|| format!("failed writing fallback thumbnail to {dest}"))?;
                        } else {
                            let _ = std::fs::remove_file(&dest);
                            return Err(err);
                        }
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true, "path": dest }))?)
                }
                "SET_ARCHIVED" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SET_ARCHIVED"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    if cmd.archived.unwrap_or(false) {
                        client.chat_actions().archive_chat(&jid, None).await?;
                    } else {
                        client.chat_actions().unarchive_chat(&jid, None).await?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "GET_GROUP_INFO" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for GET_GROUP_INFO"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    let meta = client
                        .groups()
                        .fetch_metadata(&jid)
                        .await
                        .map_err(|e| anyhow!("fetch_metadata failed: {e}"))?;
                    let participants: Vec<Value> = meta
                        .participants
                        .iter()
                        .map(|p| {
                            let pjid = p.jid.to_string();
                            let phone = p
                                .phone_number
                                .as_ref()
                                .map(|pn| pn.user.to_string())
                                .unwrap_or_else(|| pjid.split('@').next().unwrap_or("").to_string());
                            json!({
                                "jid": pjid,
                                "phone": phone,
                                "isAdmin": p.is_admin(),
                            })
                        })
                        .collect();
                    Ok(serde_json::to_vec(&json!({
                        "jid": chat_jid_str,
                        "subject": meta.subject.unwrap_or_default(),
                        "description": meta.description.unwrap_or_default(),
                        "isAnnouncement": meta.is_announcement,
                        "isLocked": meta.is_locked,
                        "participants": participants,
                    }))?)
                }
                "SEND_POLL" => {
                    let chat_jid_str = cmd
                        .chat_jid
                        .ok_or_else(|| anyhow!("chatJid required for SEND_POLL"))?;
                    let jid: Jid = chat_jid_str
                        .parse()
                        .map_err(|e| anyhow!("invalid JID {chat_jid_str}: {e}"))?;
                    let question = cmd
                        .poll_question
                        .filter(|s| !s.trim().is_empty())
                        .ok_or_else(|| anyhow!("pollQuestion required for SEND_POLL"))?;
                    let options = cmd.poll_options.unwrap_or_default();
                    if options.len() < 2 {
                        bail!("at least 2 poll options are required");
                    }
                    let selectable = cmd.selectable_count.unwrap_or(1);
                    let mut poll = wa::message::PollCreationMessage::default();
                    poll.name = Some(question);
                    poll.options = options
                        .into_iter()
                        .map(|opt| {
                            let mut o = wa::message::poll_creation_message::Option::default();
                            o.option_name = Some(opt);
                            o
                        })
                        .collect();
                    poll.selectable_options_count = Some(selectable);
                    poll.poll_content_type = Some(wa::message::PollContentType::TEXT.into());

                    let mut msg = wa::Message::default();
                    let mut mci = wa::MessageContextInfo::default();
                    mci.message_secret = Some(generate_message_secret());
                    msg.message_context_info = MessageField::some(mci);
                    if selectable == 1 {
                        msg.poll_creation_message_v3 = MessageField::some(poll);
                    } else {
                        msg.poll_creation_message = MessageField::some(poll);
                    }
                    let resp = client
                        .send_message(jid, msg)
                        .await
                        .map_err(|e| anyhow!("send_message poll failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                    }))?)
                }
                "GET_CONTACTS" => {
                    let list: Vec<Value> = contacts_ref
                        .lock()
                        .map(|m| m.values().cloned().collect())
                        .unwrap_or_default();
                    Ok(serde_json::to_vec(&json!({ "contacts": list }))?)
                }
                "GET_PROFILE_PICTURE" => {
                    let raw_jid = cmd.chat_jid.as_deref().unwrap_or("").trim();
                    let target_jid = if raw_jid.is_empty() || raw_jid.eq_ignore_ascii_case("me") {
                        match client.pn() {
                            Some(pn) => pn.to_non_ad(),
                            None => {
                                return Ok(serde_json::to_vec(&json!({
                                    "ok": true,
                                    "found": false,
                                }))?);
                            }
                        }
                    } else {
                        raw_jid.parse::<Jid>().context("invalid chatJid for GET_PROFILE_PICTURE")?
                    };
                    let target = if target_jid.is_group() {
                        ProfilePictureTarget::Group(&target_jid)
                    } else {
                        ProfilePictureTarget::Contact(&target_jid)
                    };
                    let pic_type = if cmd.preview.unwrap_or(true) {
                        ProfilePictureType::Preview
                    } else {
                        ProfilePictureType::Full
                    };
                    match client
                        .pictures()
                        .lookup(ProfilePictureRequest::new(target, pic_type))
                        .await
                    {
                        Ok(ProfilePictureLookup::Found(pic)) => Ok(serde_json::to_vec(&json!({
                            "ok": true,
                            "found": true,
                            "id": pic.id,
                            "url": pic.url,
                        }))?),
                        Ok(_) => Ok(serde_json::to_vec(&json!({
                            "ok": true,
                            "found": false,
                        }))?),
                        Err(e) => Ok(serde_json::to_vec(&json!({
                            "ok": true,
                            "found": false,
                            "error": e.to_string(),
                        }))?),
                    }
                }
                "SET_PROFILE_PICTURE" => {
                    let path = cmd
                        .file_path
                        .as_deref()
                        .context("SET_PROFILE_PICTURE requires filePath")?;
                    let bytes = tokio::fs::read(path)
                        .await
                        .with_context(|| format!("failed reading profile picture {path}"))?;
                    let raw_jid = cmd.chat_jid.as_deref().unwrap_or("").trim();
                    let resp = if !raw_jid.is_empty() && raw_jid.ends_with("@g.us") {
                        let group_jid: Jid = raw_jid
                            .parse()
                            .context("invalid group chatJid for SET_PROFILE_PICTURE")?;
                        client
                            .groups()
                            .set_profile_picture(group_jid, bytes)
                            .await
                            .map_err(|e| anyhow!("set group profile picture failed: {e}"))?
                    } else {
                        client
                            .profile()
                            .set_profile_picture(bytes)
                            .await
                            .map_err(|e| anyhow!("set own profile picture failed: {e}"))?
                    };
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "id": resp.id,
                    }))?)
                }
                "REMOVE_PROFILE_PICTURE" => {
                    let raw_jid = cmd.chat_jid.as_deref().unwrap_or("").trim();
                    let resp = if !raw_jid.is_empty() && raw_jid.ends_with("@g.us") {
                        let group_jid: Jid = raw_jid
                            .parse()
                            .context("invalid group chatJid for REMOVE_PROFILE_PICTURE")?;
                        client
                            .groups()
                            .remove_profile_picture(group_jid)
                            .await
                            .map_err(|e| anyhow!("remove group profile picture failed: {e}"))?
                    } else {
                        client
                            .profile()
                            .remove_profile_picture()
                            .await
                            .map_err(|e| anyhow!("remove own profile picture failed: {e}"))?
                    };
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "id": resp.id,
                    }))?)
                }
                "SET_PRESENCE" => {
                    if cmd.available.unwrap_or(true) {
                        client
                            .presence()
                            .set_available()
                            .await
                            .map_err(|e| anyhow!("set_available failed: {e}"))?;
                    } else {
                        client
                            .presence()
                            .set_unavailable()
                            .await
                            .map_err(|e| anyhow!("set_unavailable failed: {e}"))?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SUBSCRIBE_PRESENCE" => {
                    let raw = cmd.chat_jid.as_deref().context("SUBSCRIBE_PRESENCE requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid for SUBSCRIBE_PRESENCE")?;
                    let _ = client.presence().subscribe(jid).await;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "BLOCK_CONTACT" => {
                    let raw = cmd.chat_jid.as_deref().context("BLOCK_CONTACT requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid for BLOCK_CONTACT")?;
                    client
                        .blocking()
                        .block(&jid)
                        .await
                        .map_err(|e| anyhow!("block failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "UNBLOCK_CONTACT" => {
                    let raw = cmd.chat_jid.as_deref().context("UNBLOCK_CONTACT requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid for UNBLOCK_CONTACT")?;
                    client
                        .blocking()
                        .unblock(&jid)
                        .await
                        .map_err(|e| anyhow!("unblock failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "GET_BLOCKLIST" => {
                    let entries = client
                        .blocking()
                        .get_blocklist()
                        .await
                        .map_err(|e| anyhow!("get_blocklist failed: {e}"))?;
                    let list: Vec<String> = entries.into_iter().map(|e| e.jid.to_string()).collect();
                    Ok(serde_json::to_vec(&json!({ "ok": true, "blocked": list }))?)
                }
                "SET_LINK_PREVIEWS_DISABLED" => {
                    let disabled = cmd.disabled.unwrap_or(false);
                    client
                        .app_state_settings()
                        .set_link_previews_disabled(disabled)
                        .await
                        .map_err(|e| anyhow!("set_link_previews_disabled failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SET_CHAT_LOCKED" => {
                    let raw = cmd.chat_jid.as_deref().context("SET_CHAT_LOCKED requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid for SET_CHAT_LOCKED")?;
                    if cmd.locked.unwrap_or(false) {
                        client
                            .chat_actions()
                            .lock_chat(&jid)
                            .await
                            .map_err(|e| anyhow!("lock_chat failed: {e}"))?;
                    } else {
                        client
                            .chat_actions()
                            .unlock_chat(&jid)
                            .await
                            .map_err(|e| anyhow!("unlock_chat failed: {e}"))?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "FETCH_CHAT_HISTORY" => {
                    let raw = cmd.chat_jid.as_deref().context("FETCH_CHAT_HISTORY requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid for FETCH_CHAT_HISTORY")?;
                    let oldest_id = cmd.target_msg_id.as_deref().context("FETCH_CHAT_HISTORY requires targetMsgId")?;
                    let from_me = cmd.target_from_me.unwrap_or(false);
                    let ts_ms = cmd.timestamp_ms.context("FETCH_CHAT_HISTORY requires timestampMs")?;
                    let count = cmd.count.unwrap_or(50).clamp(10, 50) as i32;
                    let req_id = client
                        .fetch_message_history(&jid, oldest_id, from_me, ts_ms, count)
                        .await
                        .map_err(|e| anyhow!("fetch_message_history failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true, "requestId": req_id }))?)
                }
                "SET_STATUS_MUTED" => {
                    let raw = cmd.chat_jid.as_deref().context("SET_STATUS_MUTED requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid for SET_STATUS_MUTED")?;
                    client
                        .chat_actions()
                        .set_user_status_mute(&jid, cmd.muted.unwrap_or(false))
                        .await
                        .map_err(|e| anyhow!("set_user_status_mute failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SET_PROFILE_NAME" => {
                    let name = cmd.text.as_deref().unwrap_or("").trim();
                    if name.is_empty() {
                        bail!("SET_PROFILE_NAME requires non-empty text");
                    }
                    let _ = client
                        .profile()
                        .set_push_name(name)
                        .await
                        .map_err(|e| anyhow!("set_push_name failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SET_PROFILE_ABOUT" => {
                    let about = cmd.text.as_deref().unwrap_or("");
                    client
                        .profile()
                        .set_status_text(about)
                        .await
                        .map_err(|e| anyhow!("set_status_text failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "POST_TEXT_STATUS" => {
                    let text = cmd.text.as_deref().unwrap_or("").trim();
                    if text.is_empty() {
                        bail!("POST_TEXT_STATUS requires non-empty text");
                    }
                    let mut recipient_jids: Vec<Jid> = cmd
                        .recipients
                        .unwrap_or_default()
                        .into_iter()
                        .filter_map(|s| s.parse::<Jid>().ok())
                        .collect();
                    if recipient_jids.is_empty() {
                        if let Ok(map) = contacts_ref.lock() {
                            for k in map.keys() {
                                if !k.ends_with("@g.us") && !k.ends_with("@newsletter") && k != "status@broadcast" {
                                    if let Ok(j) = k.parse::<Jid>() {
                                        recipient_jids.push(j);
                                    }
                                }
                            }
                        }
                    }
                    let resp = client
                        .status()
                        .send_text(
                            text,
                            0xFF1E6E4F,
                            wa::message::extended_text_message::FontType::default(),
                            &recipient_jids,
                            StatusSendOptions::default(),
                        )
                        .await
                        .map_err(|e| anyhow!("status send_text failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                    }))?)
                }
                "POST_IMAGE_STATUS" => {
                    let path = cmd
                        .file_path
                        .as_deref()
                        .context("POST_IMAGE_STATUS requires filePath")?;
                    let bytes = tokio::fs::read(path)
                        .await
                        .with_context(|| format!("failed reading image status {path}"))?;
                    let thumb = cmd
                        .jpeg_thumb_base64
                        .as_deref()
                        .and_then(|b64| base64::engine::general_purpose::STANDARD.decode(b64).ok())
                        .unwrap_or_default();
                    let upload = client
                        .upload(bytes, MediaType::Image, UploadOptions::default())
                        .await
                        .map_err(|e| anyhow!("status image upload failed: {e}"))?;
                    let mut recipient_jids: Vec<Jid> = cmd
                        .recipients
                        .unwrap_or_default()
                        .into_iter()
                        .filter_map(|s| s.parse::<Jid>().ok())
                        .collect();
                    if recipient_jids.is_empty() {
                        if let Ok(map) = contacts_ref.lock() {
                            for k in map.keys() {
                                if !k.ends_with("@g.us") && !k.ends_with("@newsletter") && k != "status@broadcast" {
                                    if let Ok(j) = k.parse::<Jid>() {
                                        recipient_jids.push(j);
                                    }
                                }
                            }
                        }
                    }
                    let resp = client
                        .status()
                        .send_image(
                            upload,
                            thumb,
                            cmd.caption.as_deref().filter(|s| !s.is_empty()),
                            &recipient_jids,
                            StatusSendOptions::default(),
                        )
                        .await
                        .map_err(|e| anyhow!("status send_image failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                    }))?)
                }
                "REVOKE_STATUS" => {
                    let target_id = cmd
                        .target_msg_id
                        .as_deref()
                        .context("REVOKE_STATUS requires targetMsgId")?;
                    let mut recipient_jids: Vec<Jid> = cmd
                        .recipients
                        .unwrap_or_default()
                        .into_iter()
                        .filter_map(|s| s.parse::<Jid>().ok())
                        .collect();
                    if recipient_jids.is_empty() {
                        if let Ok(map) = contacts_ref.lock() {
                            for k in map.keys() {
                                if !k.ends_with("@g.us") && !k.ends_with("@newsletter") && k != "status@broadcast" {
                                    if let Ok(j) = k.parse::<Jid>() {
                                        recipient_jids.push(j);
                                    }
                                }
                            }
                        }
                    }
                    let _ = client
                        .status()
                        .revoke(
                            whatsapp_rust::MessageId::new(target_id).map_err(|e| anyhow!("invalid status messageId: {e}"))?,
                            &recipient_jids,
                            StatusSendOptions::default(),
                        )
                        .await
                        .map_err(|e| anyhow!("status revoke failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "LIST_CHANNELS" => {
                    let list = client
                        .newsletter()
                        .list_subscribed()
                        .await
                        .map_err(|e| anyhow!("list_subscribed channels failed: {e}"))?;
                    let channels: Vec<Value> = list
                        .into_iter()
                        .map(|n| {
                            json!({
                                "jid": n.jid.to_string(),
                                "name": n.name,
                                "description": n.description.unwrap_or_default(),
                                "subscriberCount": n.subscriber_count,
                                "muted": n.muted.unwrap_or(false),
                                "pictureUrl": n.picture_url.or(n.preview_url).unwrap_or_default(),
                            })
                        })
                        .collect();
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "channels": channels,
                    }))?)
                }
                "GET_CHANNEL_MESSAGES" => {
                    let raw = cmd
                        .chat_jid
                        .as_deref()
                        .context("GET_CHANNEL_MESSAGES requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid channel JID")?;
                    let count = cmd.count.unwrap_or(25).clamp(1, 50);
                    let msgs = client
                        .newsletter()
                        .get_messages(jid, count, None)
                        .await
                        .map_err(|e| anyhow!("get_messages channel failed: {e}"))?;
                    let out: Vec<Value> = msgs
                        .into_iter()
                        .map(|m| {
                            let body = m
                                .message
                                .as_ref()
                                .map(|proto| {
                                    let ex = extract_message(proto);
                                    if !ex.text.is_empty() {
                                        ex.text
                                    } else {
                                        ex.media_type.unwrap_or_else(|| "Media update".to_string())
                                    }
                                })
                                .unwrap_or_else(|| "Channel update".to_string());
                            let rxns: Vec<Value> = m
                                .reactions
                                .into_iter()
                                .take(5)
                                .map(|r| json!({ "emoji": r.code, "count": r.count }))
                                .collect();
                            json!({
                                "serverId": m.server_id,
                                "text": body,
                                "timestampMs": m.timestamp * 1000,
                                "viewsCount": m.views_count.unwrap_or(0),
                                "reactions": rxns,
                            })
                        })
                        .collect();
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "messages": out,
                    }))?)
                }
                "MUTE_CHANNEL" => {
                    let raw = cmd.chat_jid.as_deref().context("MUTE_CHANNEL requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid channel JID")?;
                    client
                        .newsletter()
                        .set_follower_mute(&jid, cmd.muted.unwrap_or(false))
                        .await
                        .map_err(|e| anyhow!("mute channel failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "LEAVE_CHANNEL" => {
                    let raw = cmd.chat_jid.as_deref().context("LEAVE_CHANNEL requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid channel JID")?;
                    client
                        .newsletter()
                        .leave(&jid)
                        .await
                        .map_err(|e| anyhow!("leave channel failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "DELETE_CHAT" => {
                    let raw = cmd.chat_jid.as_deref().context("DELETE_CHAT requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid")?;
                    client
                        .chat_actions()
                        .delete_chat(&jid, false, None)
                        .await
                        .map_err(|e| anyhow!("delete_chat failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "CLEAR_CHAT" => {
                    let raw = cmd.chat_jid.as_deref().context("CLEAR_CHAT requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid")?;
                    client
                        .chat_actions()
                        .clear_chat_with_options(&jid, whatsapp_rust::ClearChatOptions::default(), None)
                        .await
                        .map_err(|e| anyhow!("clear_chat failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "DELETE_MESSAGE_FOR_ME" => {
                    let raw = cmd.chat_jid.as_deref().context("DELETE_MESSAGE_FOR_ME requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid")?;
                    let target_id = cmd.target_msg_id.as_deref().context("DELETE_MESSAGE_FOR_ME requires targetMsgId")?;
                    let from_me = cmd.target_from_me.unwrap_or(true);
                    let sender_parsed: Option<Jid> = cmd.sender_jid.as_deref().and_then(|x| x.parse::<Jid>().ok());
                    let msg_ref = whatsapp_rust::MessageRef::new(
                        &jid,
                        whatsapp_rust::MessageId::new(target_id).map_err(|e| anyhow!("invalid msgId: {e}"))?,
                        sender_parsed.as_ref(),
                        from_me,
                    ).map_err(|e| anyhow!("invalid msgRef: {e}"))?;
                    client
                        .chat_actions()
                        .delete_message_for_me(&msg_ref, false, None)
                        .await
                        .map_err(|e| anyhow!("delete_message_for_me failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "MARK_CHAT_READ_STATE" => {
                    let raw = cmd.chat_jid.as_deref().context("MARK_CHAT_READ_STATE requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid")?;
                    let read = cmd.read.unwrap_or(true);
                    client
                        .chat_actions()
                        .mark_chat_as_read(&jid, read, None)
                        .await
                        .map_err(|e| anyhow!("mark_chat_as_read failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "STAR_MESSAGE" => {
                    let raw = cmd.chat_jid.as_deref().context("STAR_MESSAGE requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid")?;
                    let target_id = cmd.target_msg_id.as_deref().context("STAR_MESSAGE requires targetMsgId")?;
                    let from_me = cmd.target_from_me.unwrap_or(false);
                    let sender_parsed: Option<Jid> = cmd.sender_jid.as_deref().and_then(|x| x.parse::<Jid>().ok());
                    let msg_ref = whatsapp_rust::MessageRef::new(
                        &jid,
                        whatsapp_rust::MessageId::new(target_id).map_err(|e| anyhow!("invalid msgId: {e}"))?,
                        sender_parsed.as_ref(),
                        from_me,
                    ).map_err(|e| anyhow!("invalid msgRef: {e}"))?;
                    if cmd.starred.unwrap_or(true) {
                        client
                            .chat_actions()
                            .star_message(&msg_ref)
                            .await
                            .map_err(|e| anyhow!("star_message failed: {e}"))?;
                    } else {
                        client
                            .chat_actions()
                            .unstar_message(&msg_ref)
                            .await
                            .map_err(|e| anyhow!("unstar_message failed: {e}"))?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "CREATE_LABEL" => {
                    let lid = cmd.label_id.as_deref().context("CREATE_LABEL requires labelId")?;
                    let name = cmd.label_name.as_deref().context("CREATE_LABEL requires labelName")?;
                    let color = cmd.label_color.unwrap_or(0);
                    client
                        .labels()
                        .create_label(lid, name, color)
                        .await
                        .map_err(|e| anyhow!("create_label failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "DELETE_LABEL" => {
                    let lid = cmd.label_id.as_deref().context("DELETE_LABEL requires labelId")?;
                    client
                        .labels()
                        .delete_label(lid)
                        .await
                        .map_err(|e| anyhow!("delete_label failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SET_CHAT_LABEL" => {
                    let lid = cmd.label_id.as_deref().context("SET_CHAT_LABEL requires labelId")?;
                    let raw = cmd.chat_jid.as_deref().context("SET_CHAT_LABEL requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid")?;
                    if cmd.associated.unwrap_or(true) {
                        client
                            .labels()
                            .add_chat_label(lid, &jid)
                            .await
                            .map_err(|e| anyhow!("add_chat_label failed: {e}"))?;
                    } else {
                        client
                            .labels()
                            .remove_chat_label(lid, &jid)
                            .await
                            .map_err(|e| anyhow!("remove_chat_label failed: {e}"))?;
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "SET_GROUP_EPHEMERAL" => {
                    let raw = cmd.chat_jid.as_deref().context("SET_GROUP_EPHEMERAL requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid chatJid")?;
                    let exp = cmd.expiration_sec.unwrap_or(0);
                    client
                        .groups()
                        .set_ephemeral(jid, exp)
                        .await
                        .map_err(|e| anyhow!("set_ephemeral failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "VOTE_POLL" => {
                    let raw = cmd.chat_jid.as_deref().context("VOTE_POLL requires chatJid")?;
                    let chat_jid: Jid = raw.parse().context("invalid chatJid")?;
                    let target_id = cmd.target_msg_id.as_deref().context("VOTE_POLL requires targetMsgId")?;
                    let options = cmd.poll_options.unwrap_or_default();
                    let raw_proto = cmd.raw_proto_b64.as_deref().context("VOTE_POLL requires rawProtoBase64")?;
                    let proto_bytes = base64::engine::general_purpose::STANDARD
                        .decode(raw_proto)
                        .context("invalid rawProtoBase64")?;
                    let mut slice = proto_bytes.as_slice();
                    let wa_msg = wa::Message::decode(&mut slice).context("decode poll proto")?;
                    let secret = wa_msg
                        .message_context_info
                        .as_option()
                        .and_then(|c| c.message_secret.as_deref())
                        .filter(|b| b.len() == 32)
                        .context("poll message missing 32-byte message_secret")?;
                    let creator_jid: Jid = cmd
                        .sender_jid
                        .as_deref()
                        .filter(|x| !x.is_empty() && *x != "me")
                        .and_then(|x| x.parse::<Jid>().ok())
                        .or_else(|| client.pn().map(|j| j.to_non_ad()))
                        .unwrap_or_else(|| chat_jid.clone());
                    let resp = client
                        .polls()
                        .vote_raw(chat_jid, target_id, &creator_jid, &secret, &options)
                        .await
                        .map_err(|e| anyhow!("poll vote failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                    }))?)
                }
                "REACT_CHANNEL_POST" => {
                    let raw = cmd.chat_jid.as_deref().context("REACT_CHANNEL_POST requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid channel JID")?;
                    let sid = cmd.server_id.context("REACT_CHANNEL_POST requires serverId")?;
                    let emoji = cmd.reaction_emoji.as_deref().or(cmd.text.as_deref()).unwrap_or("");
                    client
                        .newsletter()
                        .send_reaction_raw(&jid, sid, emoji)
                        .await
                        .map_err(|e| anyhow!("channel reaction failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "JOIN_CHANNEL_BY_INVITE" => {
                    let raw_code = cmd.invite_code.as_deref().context("JOIN_CHANNEL_BY_INVITE requires inviteCode")?;
                    let code = raw_code
                        .trim()
                        .trim_end_matches('/')
                        .rsplit('/')
                        .next()
                        .unwrap_or(raw_code.trim());
                    let meta = client
                        .newsletter()
                        .get_metadata_by_invite(code)
                        .await
                        .map_err(|e| anyhow!("channel lookup failed: {e}"))?;
                    let joined = client
                        .newsletter()
                        .join(&meta.jid)
                        .await
                        .map_err(|e| anyhow!("join channel failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "jid": joined.jid.to_string(),
                        "name": joined.name,
                        "description": joined.description.unwrap_or_default(),
                        "subscriberCount": joined.subscriber_count,
                    }))?)
                }
                "GROUP_SET_SUBJECT" => {
                    let raw = cmd.chat_jid.as_deref().context("GROUP_SET_SUBJECT requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid group JID")?;
                    let subj_text = cmd.text.as_deref().context("GROUP_SET_SUBJECT requires text")?;
                    let subj = whatsapp_rust::GroupSubject::new(subj_text.to_string())
                        .map_err(|e| anyhow!("invalid group subject: {e}"))?;
                    client
                        .groups()
                        .set_subject(jid, subj)
                        .await
                        .map_err(|e| anyhow!("set_subject failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "GROUP_SET_DESCRIPTION" => {
                    let raw = cmd.chat_jid.as_deref().context("GROUP_SET_DESCRIPTION requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid group JID")?;
                    let desc_text = cmd.text.as_deref().unwrap_or("").trim();
                    let desc = if desc_text.is_empty() {
                        None
                    } else {
                        Some(
                            whatsapp_rust::GroupDescription::new(desc_text.to_string())
                                .map_err(|e| anyhow!("invalid group description: {e}"))?,
                        )
                    };
                    client
                        .groups()
                        .set_description(jid, desc, whatsapp_rust::PreviousDescription::Absent)
                        .await
                        .map_err(|e| anyhow!("set_description failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "GROUP_LEAVE" => {
                    let raw = cmd.chat_jid.as_deref().context("GROUP_LEAVE requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid group JID")?;
                    client
                        .groups()
                        .leave(jid)
                        .await
                        .map_err(|e| anyhow!("group leave failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true }))?)
                }
                "GROUP_GET_INVITE_LINK" => {
                    let raw = cmd.chat_jid.as_deref().context("GROUP_GET_INVITE_LINK requires chatJid")?;
                    let jid: Jid = raw.parse().context("invalid group JID")?;
                    let link = client
                        .groups()
                        .get_invite_link(jid, false)
                        .await
                        .map_err(|e| anyhow!("get_invite_link failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true, "inviteLink": link }))?)
                }
                "GROUP_JOIN_INVITE" => {
                    let code = cmd.invite_code.as_deref().context("GROUP_JOIN_INVITE requires inviteCode")?;
                    let res = client
                        .groups()
                        .join_with_invite_code(code)
                        .await
                        .map_err(|e| anyhow!("join group failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({ "ok": true, "jid": res.group_jid().to_string() }))?)
                }
                "RESOLVE_USERS" => {
                    let raw_jids = cmd.jids.unwrap_or_default();
                    let mut parsed_jids = Vec::new();
                    for raw in raw_jids.iter().take(40) {
                        if let Ok(j) = raw.parse::<Jid>() {
                            parsed_jids.push(j);
                        }
                    }
                    let mut out = Vec::new();
                    if !parsed_jids.is_empty() {
                        // First check local LID->PN cache so we can query usync with @s.whatsapp.net
                        // JIDs as well (WhatsApp usync often only returns verified_name for PN JIDs).
                        let mut lid_pn_map: std::collections::HashMap<Jid, Jid> =
                            std::collections::HashMap::new();
                        let mut query_jids: Vec<Jid> = parsed_jids.clone();
                        for j in &parsed_jids {
                            if let Ok(Some(entry)) = client.get_lid_pn_entry(j).await {
                                if !entry.phone_number.is_empty() {
                                    let pn_str = format!("{}@s.whatsapp.net", entry.phone_number);
                                    if let Ok(pn_jid) = pn_str.parse::<Jid>() {
                                        if !query_jids.contains(&pn_jid) {
                                            query_jids.push(pn_jid.clone());
                                        }
                                        lid_pn_map.insert(j.clone(), pn_jid);
                                    }
                                }
                            }
                        }

                        let mut usync_map = client
                            .contacts()
                            .get_user_info(&query_jids)
                            .await
                            .unwrap_or_default();

                        // If usync discovered new PN JIDs for any @lid without verified_name yet,
                        // do one follow-up usync batch on those PN JIDs to fetch business verified_name.
                        let mut extra_pn_jids: Vec<Jid> = Vec::new();
                        for j in &parsed_jids {
                            if let Some(info) = usync_map.get(j) {
                                let has_vn = info
                                    .verified_name
                                    .as_ref()
                                    .and_then(|v| v.name.as_deref())
                                    .map(|s| !s.trim().is_empty())
                                    .unwrap_or(false);
                                if !has_vn {
                                    if let Some(ref pn) = info.pn_jid {
                                        lid_pn_map.entry(j.clone()).or_insert_with(|| pn.clone());
                                        if !usync_map.contains_key(pn) && !extra_pn_jids.contains(pn) {
                                            extra_pn_jids.push(pn.clone());
                                        }
                                    }
                                }
                            }
                        }
                        if !extra_pn_jids.is_empty() {
                            if let Ok(extra_map) = client.contacts().get_user_info(&extra_pn_jids).await {
                                for (k, v) in extra_map {
                                    usync_map.insert(k, v);
                                }
                            }
                        }

                        for j in &parsed_jids {
                            let mapped_pn = lid_pn_map.get(j);
                            let mut phone = mapped_pn
                                .map(|p| p.user.to_string())
                                .unwrap_or_default();
                            let mut verified_name = String::new();
                            let mut is_business = false;

                            let candidates = [usync_map.get(j), mapped_pn.and_then(|p| usync_map.get(p))];
                            for info in candidates.into_iter().flatten() {
                                if info.is_business {
                                    is_business = true;
                                }
                                if verified_name.is_empty() {
                                    if let Some(ref vn) = info.verified_name {
                                        if let Some(ref name) = vn.name {
                                            if !name.trim().is_empty() {
                                                verified_name = name.trim().to_string();
                                            }
                                        }
                                    }
                                }
                                if phone.is_empty() {
                                    if let Some(ref pn) = info.pn_jid {
                                        phone = pn.user.to_string();
                                    }
                                }
                            }
                            if !phone.is_empty() || !verified_name.is_empty() {
                                out.push(json!({
                                    "jid": j.to_string(),
                                    "phone": phone,
                                    "verifiedName": verified_name,
                                    "isBusiness": is_business,
                                }));
                            }
                        }
                    }
                    Ok(serde_json::to_vec(&json!({ "ok": true, "users": out }))?)
                }
                "POST_VIDEO_STATUS" => {
                    let path = cmd
                        .file_path
                        .as_deref()
                        .context("POST_VIDEO_STATUS requires filePath")?;
                    let bytes = tokio::fs::read(path)
                        .await
                        .with_context(|| format!("failed reading video status {path}"))?;
                    let thumb = cmd
                        .jpeg_thumb_base64
                        .as_deref()
                        .and_then(|b64| base64::engine::general_purpose::STANDARD.decode(b64).ok())
                        .unwrap_or_default();
                    let upload = client
                        .upload(bytes, MediaType::Video, UploadOptions::default())
                        .await
                        .map_err(|e| anyhow!("status video upload failed: {e}"))?;
                    let mut recipient_jids: Vec<Jid> = cmd
                        .recipients
                        .unwrap_or_default()
                        .into_iter()
                        .filter_map(|s| s.parse::<Jid>().ok())
                        .collect();
                    if recipient_jids.is_empty() {
                        if let Ok(map) = contacts_ref.lock() {
                            for k in map.keys() {
                                if !k.ends_with("@g.us") && !k.ends_with("@newsletter") && k != "status@broadcast" {
                                    if let Ok(j) = k.parse::<Jid>() {
                                        recipient_jids.push(j);
                                    }
                                }
                            }
                        }
                    }
                    let resp = client
                        .status()
                        .send_video(
                            upload,
                            thumb,
                            cmd.duration_sec.unwrap_or(5),
                            cmd.caption.as_deref().filter(|s| !s.is_empty()),
                            &recipient_jids,
                            StatusSendOptions::default(),
                        )
                        .await
                        .map_err(|e| anyhow!("status send_video failed: {e}"))?;
                    Ok(serde_json::to_vec(&json!({
                        "ok": true,
                        "serverId": resp.message_id.to_string(),
                    }))?)
                }
                other => bail!("unsupported bridge command: {other}"),
            }
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn unknown_command_returns_error_not_silent_ok() {
        let rt = BridgeRuntime::new().unwrap();
        let err = rt.send_command(br#"{"type":"DOES_NOT_EXIST"}"#).unwrap_err();
        assert!(err.to_string().contains("bridge not initialized"));
    }

    #[test]
    fn v8_sync_and_interactive_commands_deserialize() {
        let star: BridgeCommand = serde_json::from_str(
            r#"{"type":"STAR_MESSAGE","chatJid":"123@s.whatsapp.net","targetMsgId":"M1","starred":true,"fromMe":false}"#,
        )
        .unwrap();
        assert_eq!(star.kind, "STAR_MESSAGE");
        assert_eq!(star.starred, Some(true));

        let lbl: BridgeCommand = serde_json::from_str(
            r#"{"type":"SET_CHAT_LABEL","labelId":"work","chatJid":"123@s.whatsapp.net","associated":true}"#,
        )
        .unwrap();
        assert_eq!(lbl.kind, "SET_CHAT_LABEL");
        assert_eq!(lbl.label_id.as_deref(), Some("work"));

        let rxn: BridgeCommand = serde_json::from_str(
            r#"{"type":"REACT_CHANNEL_POST","chatJid":"120363@newsletter","serverId":42,"emoji":"🔥"}"#,
        )
        .unwrap();
        assert_eq!(rxn.kind, "REACT_CHANNEL_POST");
        assert_eq!(rxn.server_id, Some(42));
    }

    #[test]
    fn channels_and_media_status_commands_deserialize() {
        let ch: BridgeCommand = serde_json::from_str(
            r#"{"type":"GET_CHANNEL_MESSAGES","chatJid":"120363000000@newsletter","count":20}"#,
        )
        .unwrap();
        assert_eq!(ch.kind, "GET_CHANNEL_MESSAGES");
        assert_eq!(ch.count, Some(20));

        let img_st: BridgeCommand = serde_json::from_str(
            r#"{"type":"POST_IMAGE_STATUS","filePath":"/tmp/s.jpg","caption":"Sunset"}"#,
        )
        .unwrap();
        assert_eq!(img_st.kind, "POST_IMAGE_STATUS");
        assert_eq!(img_st.caption.as_deref(), Some("Sunset"));

        let rev: BridgeCommand = serde_json::from_str(
            r#"{"type":"REVOKE_STATUS","targetMsgId":"ABC123"}"#,
        )
        .unwrap();
        assert_eq!(rev.kind, "REVOKE_STATUS");
        assert_eq!(rev.target_msg_id.as_deref(), Some("ABC123"));
    }

    #[test]
    fn privacy_and_protocol_commands_deserialize() {
        let block: BridgeCommand = serde_json::from_str(
            r#"{"type":"BLOCK_CONTACT","chatJid":"123@s.whatsapp.net"}"#,
        )
        .unwrap();
        assert_eq!(block.kind, "BLOCK_CONTACT");

        let pres: BridgeCommand = serde_json::from_str(
            r#"{"type":"SET_PRESENCE","available":false}"#,
        )
        .unwrap();
        assert_eq!(pres.available, Some(false));

        let lp: BridgeCommand = serde_json::from_str(
            r#"{"type":"SET_LINK_PREVIEWS_DISABLED","disabled":true}"#,
        )
        .unwrap();
        assert_eq!(lp.disabled, Some(true));

        let exp: BridgeCommand = serde_json::from_str(
            r#"{"type":"SEND_TEXT","chatJid":"123@s.whatsapp.net","text":"hi","expirationSec":86400}"#,
        )
        .unwrap();
        assert_eq!(exp.expiration_sec, Some(86400));

        let st: BridgeCommand = serde_json::from_str(
            r#"{"type":"POST_TEXT_STATUS","text":"Hello status","recipients":["123@s.whatsapp.net"]}"#,
        )
        .unwrap();
        assert_eq!(st.recipients.as_ref().map(|v| v.len()), Some(1));
    }

    #[test]
    fn profile_picture_commands_deserialize() {
        let get_pic: BridgeCommand = serde_json::from_str(
            r#"{"type":"GET_PROFILE_PICTURE","chatJid":"123@s.whatsapp.net","preview":false}"#,
        )
        .unwrap();
        assert_eq!(get_pic.kind, "GET_PROFILE_PICTURE");
        assert_eq!(get_pic.chat_jid.as_deref(), Some("123@s.whatsapp.net"));
        assert_eq!(get_pic.preview, Some(false));

        let set_pic: BridgeCommand = serde_json::from_str(
            r#"{"type":"SET_PROFILE_PICTURE","filePath":"/tmp/avatar.jpg"}"#,
        )
        .unwrap();
        assert_eq!(set_pic.kind, "SET_PROFILE_PICTURE");
        assert_eq!(set_pic.file_path.as_deref(), Some("/tmp/avatar.jpg"));

        let rem_pic: BridgeCommand = serde_json::from_str(
            r#"{"type":"REMOVE_PROFILE_PICTURE"}"#,
        )
        .unwrap();
        assert_eq!(rem_pic.kind, "REMOVE_PROFILE_PICTURE");
    }

    #[test]
    fn phase2_media_commands_deserialize_with_aliases() {
        let img: BridgeCommand = serde_json::from_str(
            r#"{"type":"SEND_IMAGE","chatJid":"123@s.whatsapp.net","filePath":"/tmp/a.jpg","mimeType":"image/jpeg","caption":"hi","width":800,"height":600}"#,
        )
        .unwrap();
        assert_eq!(img.kind, "SEND_IMAGE");
        assert_eq!(img.file_path.as_deref(), Some("/tmp/a.jpg"));
        assert_eq!(img.width, Some(800));

        let voice: BridgeCommand = serde_json::from_str(
            r#"{"type":"SEND_VOICE","chatJid":"123@s.whatsapp.net","filePath":"/tmp/v.ogg","durationSec":7,"ptt":true}"#,
        )
        .unwrap();
        assert_eq!(voice.kind, "SEND_VOICE");
        assert_eq!(voice.duration_sec, Some(7));
        assert_eq!(voice.ptt, Some(true));

        let dl: BridgeCommand = serde_json::from_str(
            r#"{"type":"DOWNLOAD_MEDIA","rawProtoBase64":"AAAA","destCachePath":"/tmp/out.bin"}"#,
        )
        .unwrap();
        assert_eq!(dl.raw_proto_b64.as_deref(), Some("AAAA"));

        let reply: BridgeCommand = serde_json::from_str(
            r#"{"type":"SEND_TEXT","chatJid":"123@s.whatsapp.net","text":"ok","replyToMsgId":"M1","replyToSender":"456@s.whatsapp.net","replyToText":"hello"}"#,
        )
        .unwrap();
        assert_eq!(reply.reply_to_msg_id.as_deref(), Some("M1"));
        assert_eq!(reply.reply_to_text.as_deref(), Some("hello"));

        let typing: BridgeCommand = serde_json::from_str(
            r#"{"type":"SEND_TYPING","chatJid":"123@s.whatsapp.net","state":"paused"}"#,
        )
        .unwrap();
        assert_eq!(typing.state.as_deref(), Some("paused"));
    }

    #[test]
    fn phase4_poll_extraction_and_commands() {
        let mut poll = wa::message::PollCreationMessage::default();
        poll.name = Some("Lunch?".to_string());
        let mut o1 = wa::message::poll_creation_message::Option::default();
        o1.option_name = Some("Pizza".to_string());
        let mut o2 = wa::message::poll_creation_message::Option::default();
        o2.option_name = Some("Sushi".to_string());
        poll.options = vec![o1, o2];
        let mut msg = wa::Message::default();
        msg.poll_creation_message_v3 = MessageField::some(poll);
        let extracted = extract_message(&msg);
        assert_eq!(extracted.media_type.as_deref(), Some("poll"));
        assert!(extracted.text.contains("Lunch?"));
        assert!(extracted.text.contains("• Pizza"));

        let cmd: BridgeCommand = serde_json::from_str(
            r#"{"type":"SEND_POLL","chatJid":"123@g.us","pollQuestion":"Lunch?","pollOptions":["Pizza","Sushi"],"selectableCount":1}"#,
        )
        .unwrap();
        assert_eq!(cmd.poll_question.as_deref(), Some("Lunch?"));
        assert_eq!(cmd.poll_options.as_ref().map(|v| v.len()), Some(2));
    }

    #[test]
    fn extract_document_metadata_preserves_fields_and_proto() {
        let mut doc = wa::message::DocumentMessage::default();
        doc.file_name = Some("invoice.pdf".into());
        doc.mimetype = Some("application/pdf".into());
        doc.file_length = Some(42_000);
        doc.caption = Some("Q4 Invoice".into());
        let mut msg = wa::Message::default();
        msg.document_message = MessageField::some(doc);

        let ext = extract_message(&msg);
        assert_eq!(ext.text, "Q4 Invoice");
        assert_eq!(ext.media_type.as_deref(), Some("document"));
        assert_eq!(ext.file_name.as_deref(), Some("invoice.pdf"));
        assert_eq!(ext.mime_type.as_deref(), Some("application/pdf"));
        assert_eq!(ext.file_length, Some(42_000));
        assert!(!ext.raw_proto_b64.is_empty());
    }

    #[test]
    fn unwrap_message_extracts_nested_document_with_caption_and_ephemeral() {
        let mut doc = wa::message::DocumentMessage::default();
        doc.file_name = Some("cdsco notice.pdf".to_string());
        doc.mimetype = Some("application/pdf".to_string());
        doc.file_length = Some(980_000);

        let mut inner = wa::Message::default();
        inner.document_message = MessageField::some(doc);

        let mut doc_wrap = wa::message::FutureProofMessage::default();
        doc_wrap.message = MessageField::some(inner);

        let mut mid = wa::Message::default();
        mid.document_with_caption_message = MessageField::some(doc_wrap);

        let mut eph_wrap = wa::message::FutureProofMessage::default();
        eph_wrap.message = MessageField::some(mid);

        let mut wrapped = wa::Message::default();
        wrapped.ephemeral_message = MessageField::some(eph_wrap);

        let unwrapped = crate::events::unwrap_message(&wrapped);
        assert!(unwrapped.document_message.as_option().is_some());
        let ext = extract_message(&wrapped);
        assert_eq!(ext.media_type.as_deref(), Some("document"));
        assert_eq!(ext.file_name.as_deref(), Some("cdsco notice.pdf"));
        assert_eq!(ext.mime_type.as_deref(), Some("application/pdf"));
    }

    #[test]
    fn extract_business_messages_unpacks_template_interactive_buttons_and_list() {
        let mut hydrated = wa::message::template_message::HydratedFourRowTemplate::default();
        hydrated.hydrated_content_text = Some("Private Limited Company | Compliance Schedule".into());
        hydrated.hydrated_footer_text = Some("Reply STOP to opt out".into());
        let mut tmpl = wa::message::TemplateMessage::default();
        tmpl.hydrated_template = hydrated.into();
        let mut tmpl_msg = wa::Message::default();
        tmpl_msg.template_message = tmpl.into();
        let ext_tmpl = extract_message(&tmpl_msg);
        assert!(ext_tmpl.text.contains("Compliance Schedule"));
        assert!(ext_tmpl.text.contains("Reply STOP"));

        let mut header = wa::message::interactive_message::Header::default();
        header.title = Some("New: Plan your next event".into());
        let mut body = wa::message::interactive_message::Body::default();
        body.text = Some("All on WhatsApp".into());
        let mut inter = wa::message::InteractiveMessage::default();
        inter.header = header.into();
        inter.body = body.into();
        let mut inter_msg = wa::Message::default();
        inter_msg.interactive_message = inter.into();
        let ext_inter = extract_message(&inter_msg);
        assert_eq!(ext_inter.text, "New: Plan your next event\nAll on WhatsApp");
    }

    #[test]
    fn extract_message_handles_contact_cards() {
        let mut contact = wa::message::ContactMessage::default();
        contact.display_name = Some("Ashok Sir Honda Devli".to_string());
        let mut msg = wa::Message::default();
        msg.contact_message = MessageField::some(contact);
        let ext = extract_message(&msg);
        assert_eq!(ext.text, "👤 Ashok Sir Honda Devli");
    }
}
