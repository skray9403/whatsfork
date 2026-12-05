//! Protocol event translation from `whatsapp-rust` into structured JSON wire events.

use base64::Engine as _;
use serde_json::{Value, json};
use whatsapp_rust::waproto::buffa::Message as _;
use whatsapp_rust::waproto::whatsapp as wa;

/// Wire envelope sent across JNI to `com.whatsfork.bridge.EventCallback.onEvent`.
pub fn make_wire_event(ev_type: &str, payload: Value) -> Vec<u8> {
    serde_json::to_vec(&json!({
        "type": ev_type,
        "payload": payload,
    }))
    .unwrap_or_default()
}

/// Extracts human-readable preview text and structured media metadata from a `wa::Message`.
#[derive(Debug, Default)]
pub struct ExtractedMessage {
    pub text: String,
    pub media_type: Option<String>,
    pub file_name: Option<String>,
    pub mime_type: Option<String>,
    pub file_length: Option<u64>,
    pub reply_to_msg_id: Option<String>,
    pub raw_proto_b64: String,
}

/// Unwraps WhatsApp FutureProofMessage containers (ephemeral, view-once,
/// document-with-caption, edited) so both metadata extraction and media
/// decryption see the inner message payload.
pub fn unwrap_message<'a>(mut msg: &'a wa::Message) -> &'a wa::Message {
    for _ in 0..6 {
        let next = msg
            .ephemeral_message
            .as_option()
            .and_then(|f| f.message.as_option())
            .or_else(|| msg.view_once_message.as_option().and_then(|f| f.message.as_option()))
            .or_else(|| msg.view_once_message_v2.as_option().and_then(|f| f.message.as_option()))
            .or_else(|| {
                msg.view_once_message_v2_extension
                    .as_option()
                    .and_then(|f| f.message.as_option())
            })
            .or_else(|| {
                msg.document_with_caption_message
                    .as_option()
                    .and_then(|f| f.message.as_option())
            })
            .or_else(|| msg.edited_message.as_option().and_then(|f| f.message.as_option()));
        match next {
            Some(inner) => msg = inner,
            None => break,
        }
    }
    msg
}

pub fn extract_message(msg: &wa::Message) -> ExtractedMessage {
    let raw_bytes = msg.encode_to_vec();
    let raw_proto_b64 = base64::engine::general_purpose::STANDARD.encode(&raw_bytes);
    let msg = unwrap_message(msg);

    let mut out = ExtractedMessage {
        raw_proto_b64,
        ..Default::default()
    };

    if let Some(conv) = msg.conversation.as_deref()
        && !conv.is_empty()
    {
        out.text = conv.to_string();
        return out;
    }

    if let Some(ext) = msg.extended_text_message.as_option() {
        out.text = ext.text.clone().unwrap_or_default();
        if let Some(ctx) = ext.context_info.as_option() {
            out.reply_to_msg_id = ctx.stanza_id.clone();
        }
        return out;
    }

    if let Some(img) = msg.image_message.as_option() {
        out.media_type = Some("image".to_string());
        out.mime_type = img.mimetype.clone();
        out.file_length = img.file_length;
        out.text = img
            .caption
            .as_deref()
            .filter(|s| !s.is_empty())
            .unwrap_or("[Photo]")
            .to_string();
        if let Some(ctx) = img.context_info.as_option() {
            out.reply_to_msg_id = ctx.stanza_id.clone();
        }
        return out;
    }

    if let Some(vid) = msg.video_message.as_option() {
        out.media_type = Some("video".to_string());
        out.mime_type = vid.mimetype.clone();
        out.file_length = vid.file_length;
        out.text = vid
            .caption
            .as_deref()
            .filter(|s| !s.is_empty())
            .unwrap_or("[Video]")
            .to_string();
        if let Some(ctx) = vid.context_info.as_option() {
            out.reply_to_msg_id = ctx.stanza_id.clone();
        }
        return out;
    }

    if let Some(doc) = msg.document_message.as_option() {
        out.media_type = Some("document".to_string());
        out.file_name = doc.file_name.clone();
        out.mime_type = doc.mimetype.clone();
        out.file_length = doc.file_length;
        out.text = doc
            .caption
            .as_deref()
            .filter(|s| !s.is_empty())
            .or(doc.file_name.as_deref())
            .unwrap_or("[Document]")
            .to_string();
        if let Some(ctx) = doc.context_info.as_option() {
            out.reply_to_msg_id = ctx.stanza_id.clone();
        }
        return out;
    }

    if let Some(aud) = msg.audio_message.as_option() {
        out.media_type = Some(if aud.ptt.unwrap_or(false) {
            "voice".to_string()
        } else {
            "audio".to_string()
        });
        out.mime_type = aud.mimetype.clone();
        out.file_length = aud.file_length;
        out.text = "[Voice message]".to_string();
        return out;
    }

    if let Some(stk) = msg.sticker_message.as_option() {
        out.media_type = Some("sticker".to_string());
        out.mime_type = stk.mimetype.clone();
        out.file_length = stk.file_length;
        out.text = "[Sticker]".to_string();
        return out;
    }

    let poll = msg
        .poll_creation_message
        .as_option()
        .or(msg.poll_creation_message_v2.as_option())
        .or(msg.poll_creation_message_v3.as_option())
        .or(msg.poll_creation_message_v5.as_option())
        .or(msg.poll_creation_message_v6.as_option());
    if let Some(p) = poll {
        out.media_type = Some("poll".to_string());
        let question = p.name.as_deref().unwrap_or("Poll");
        let opts: Vec<String> = p
            .options
            .iter()
            .filter_map(|o| o.option_name.as_deref())
            .filter(|s| !s.is_empty())
            .map(|s| format!("• {s}"))
            .collect();
        out.text = if opts.is_empty() {
            format!("📊 {question}")
        } else {
            format!("📊 {question}
{}", opts.join("
"))
        };
        return out;
    }

    if let Some(c) = msg.contact_message.as_option() {
        let name = c
            .display_name
            .as_deref()
            .filter(|s| !s.is_empty())
            .unwrap_or("Contact");
        out.text = format!("👤 {name}");
        return out;
    }

    if let Some(ca) = msg.contacts_array_message.as_option() {
        let label = ca
            .display_name
            .as_deref()
            .filter(|s| !s.is_empty())
            .map(|s| format!("👤 {s}"))
            .unwrap_or_else(|| format!("👤 {} contacts", ca.contacts.len().max(1)));
        out.text = label;
        return out;
    }

    if let Some(loc) = msg.location_message.as_option() {
        let label = loc
            .name
            .as_deref()
            .filter(|s| !s.is_empty())
            .or(loc.address.as_deref().filter(|s| !s.is_empty()))
            .unwrap_or("Location");
        out.text = format!("📍 {label}");
        return out;
    }

    if let Some(live) = msg.live_location_message.as_option() {
        let label = live
            .caption
            .as_deref()
            .filter(|s| !s.is_empty())
            .unwrap_or("Live location");
        out.text = format!("📍 {label}");
        return out;
    }

    out
}
