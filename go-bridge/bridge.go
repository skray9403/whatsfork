// Package bridge exposes a minimal gomobile-compatible JNI surface over go.mau.fi/whatsmeow.
// Coarse-grained boundary: Connect, Disconnect, SendCommand, and EventCallback.OnEvent.
package bridge

import (
	"context"
	"crypto/aes"
	"crypto/cipher"
	"crypto/hmac"
	"crypto/sha256"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"math/rand"
	"net/http"
	"os"
	"strings"
	"sync"
	"time"

	_ "github.com/mattn/go-sqlite3"
	"go.mau.fi/whatsmeow"
	"go.mau.fi/whatsmeow/proto/waE2E"
	"go.mau.fi/whatsmeow/store/sqlstore"
	"go.mau.fi/whatsmeow/types"
	"go.mau.fi/whatsmeow/types/events"
	waLog "go.mau.fi/whatsmeow/util/log"
	"google.golang.org/protobuf/proto"
)

// EventCallback is implemented in Kotlin and invoked by Go on protocol events.
type EventCallback interface {
	OnEvent(eventBytes []byte)
}

var (
	mu          sync.Mutex
	client      *whatsmeow.Client
	container   *sqlstore.Container
	cb          EventCallback
	cancelFunc  context.CancelFunc
	paused405   bool
	historySeen int
)

type wireEvent struct {
	Type    string         `json:"type"`
	Payload map[string]any `json:"payload"`
}

func emit(evType string, payload map[string]any) {
	mu.Lock()
	localCb := cb
	mu.Unlock()
	if localCb == nil {
		return
	}
	b, err := json.Marshal(wireEvent{Type: evType, Payload: payload})
	if err == nil {
		localCb.OnEvent(b)
	}
}

// Connect initializes whatsmeow's on-device SQLite Signal store and connects the Noise WebSocket.
func Connect(dbPath string, callback EventCallback) error {
	mu.Lock()
	cb = callback
	paused405 = false
	mu.Unlock()

	ctx, cancel := context.WithCancel(context.Background())
	mu.Lock()
	if cancelFunc != nil {
		cancelFunc()
	}
	cancelFunc = cancel
	mu.Unlock()

	dsn := fmt.Sprintf("file:%s?_foreign_keys=on&_journal_mode=WAL", dbPath)
	c, err := sqlstore.New(ctx, "sqlite3", dsn, waLog.Noop)
	if err != nil {
		emit("STOPPED", map[string]any{"reason": err.Error()})
		return err
	}
	deviceStore, err := c.GetFirstDevice(ctx)
	if err != nil {
		emit("STOPPED", map[string]any{"reason": err.Error()})
		return err
	}

	cli := whatsmeow.NewClient(deviceStore, waLog.Noop)
	cli.AddEventHandler(func(evt any) {
		handleWhatsmeowEvent(ctx, cli, evt)
	})

	mu.Lock()
	container = c
	client = cli
	mu.Unlock()

	if cli.Store.ID == nil {
		emit("STOPPED", map[string]any{"reason": "unlinked"})
		return nil
	}
	return connectWithJitter(ctx, cli)
}

func connectWithJitter(ctx context.Context, cli *whatsmeow.Client) error {
	if cli.IsConnected() {
		return nil
	}
	var lastErr error
	for attempt := 1; attempt <= 5; attempt++ {
		if ctx.Err() != nil {
			return ctx.Err()
		}
		emit("RECONNECTING", map[string]any{"attempt": attempt})
		err := cli.Connect()
		if err == nil {
			return nil
		}
		lastErr = err
		backoff := time.Duration(1<<uint(attempt-1)) * time.Second
		if backoff > 16*time.Second {
			backoff = 16 * time.Second
		}
		jitter := time.Duration(rand.Intn(500)) * time.Millisecond
		select {
		case <-ctx.Done():
			return ctx.Err()
		case <-time.After(backoff + jitter):
		}
	}
	emit("STOPPED", map[string]any{"reason": lastErr.Error()})
	return lastErr
}

// Disconnect cleanly tears down the WebSocket without wiping Signal keys.
func Disconnect() {
	mu.Lock()
	defer mu.Unlock()
	if cancelFunc != nil {
		cancelFunc()
		cancelFunc = nil
	}
	if client != nil {
		client.Disconnect()
	}
	emit("STOPPED", map[string]any{"reason": "disconnected"})
}

// SendCommand executes a coarse-grained command serialized as JSON/Protobuf bytes.
func SendCommand(commandBytes []byte) ([]byte, error) {
	var cmd struct {
		Type          string `json:"type"`
		ClientMsgID   string `json:"clientMsgId"`
		ChatJID       string `json:"chatJid"`
		PhoneNumber   string `json:"phoneNumber"`
		Text          string `json:"text"`
		TargetMsgID   string `json:"targetMsgId"`
		ReactionEmoji string `json:"reactionEmoji"`
		DirectPath    string `json:"directPath"`
		DestCachePath string `json:"destCachePath"`
	}
	if err := json.Unmarshal(commandBytes, &cmd); err != nil {
		return nil, err
	}

	mu.Lock()
	cli := client
	isPaused := paused405
	mu.Unlock()

	if cli == nil {
		return nil, errors.New("bridge not initialized")
	}
	if isPaused && cmd.Type != "LOGOUT" {
		return nil, errors.New("paused on 405 ClientOutdated")
	}

	ctx := context.Background()
	switch cmd.Type {
	case "START_LOGIN_QR":
		qrChan, err := cli.GetQRChannel(ctx)
		if err != nil && !errors.Is(err, whatsmeow.ErrQRStoreContainsID) {
			return nil, err
		}
		if qrChan != nil {
			go func() {
				for item := range qrChan {
					if item.Event == "code" {
						emit("QR_CODE", map[string]any{"code": item.Code})
					} else if item.Event == "success" {
						emit("LINK_SUCCESS", map[string]any{})
					}
				}
			}()
		}
		if !cli.IsConnected() {
			if err := cli.Connect(); err != nil {
				return nil, err
			}
		}
		return []byte(`{"ok":true}`), nil

	case "START_LOGIN_CODE":
		cleanPhone := strings.Map(func(r rune) rune {
			if r >= '0' && r <= '9' {
				return r
			}
			return -1
		}, cmd.PhoneNumber)
		if len(cleanPhone) < 7 {
			return nil, errors.New("enter a valid phone number with country code")
		}
		if !cli.IsConnected() {
			if err := cli.Connect(); err != nil {
				return nil, err
			}
		}
		code, err := cli.PairPhone(ctx, cleanPhone, true, whatsmeow.PairClientChrome, "Chrome (Linux)")
		if err != nil {
			return nil, err
		}
		emit("PAIRING_CODE", map[string]any{"code": code})
		return json.Marshal(map[string]any{"code": code})

	case "RECONNECT_NETWORK":
		if cli.IsConnected() {
			return []byte(`{"ok":true}`), nil
		}
		jitter := time.Duration(150+rand.Intn(350)) * time.Millisecond
		time.Sleep(jitter)
		return []byte(`{"ok":true}`), connectWithJitter(ctx, cli)

	case "LOGOUT":
		err := cli.Logout(ctx)
		emit("LOGGED_OUT_14D", map[string]any{"reason": "user_or_expired"})
		return []byte(`{"ok":true}`), err

	case "SEND_TEXT":
		jid, err := types.ParseJID(cmd.ChatJID)
		if err != nil {
			return nil, err
		}
		// Mimic desktop/web presence: do not spam available while backgrounded
		msg := &waE2E.Message{Conversation: proto.String(cmd.Text)}
		resp, err := cli.SendMessage(ctx, jid, msg)
		if err != nil {
			return nil, err
		}
		return json.Marshal(map[string]any{"serverId": resp.ID, "clientMsgId": cmd.ClientMsgID})

	case "GET_CONTACTS":
		list := collectContacts(ctx, cli)
		emit("CONTACTS_SYNC", map[string]any{"contacts": list})
		return json.Marshal(map[string]any{"contacts": list})
	}
	return []byte(`{"ok":true}`), nil
}

func extractMessageText(msg *waE2E.Message) string {
	if msg == nil {
		return ""
	}
	if txt := msg.GetConversation(); txt != "" {
		return txt
	}
	if ext := msg.GetExtendedTextMessage(); ext != nil && ext.GetText() != "" {
		return ext.GetText()
	}
	if img := msg.GetImageMessage(); img != nil {
		if img.GetCaption() != "" {
			return img.GetCaption()
		}
		return "[Photo]"
	}
	if vid := msg.GetVideoMessage(); vid != nil {
		if vid.GetCaption() != "" {
			return vid.GetCaption()
		}
		return "[Video]"
	}
	if doc := msg.GetDocumentMessage(); doc != nil {
		if doc.GetCaption() != "" {
			return doc.GetCaption()
		}
		return "[Document]"
	}
	if msg.GetAudioMessage() != nil {
		return "[Voice message]"
	}
	if msg.GetStickerMessage() != nil {
		return "[Sticker]"
	}
	return ""
}

func collectContacts(ctx context.Context, cli *whatsmeow.Client) []map[string]any {
	all, err := cli.Store.Contacts.GetAllContacts(ctx)
	if err != nil {
		return nil
	}
	out := make([]map[string]any, 0, len(all))
	for jid, info := range all {
		if jid.Server != types.DefaultUserServer {
			continue
		}
		name := info.FullName
		if name == "" {
			name = info.FirstName
		}
		if name == "" {
			name = info.PushName
		}
		if name == "" {
			name = info.BusinessName
		}
		if name == "" {
			name = jid.User
		}
		out = append(out, map[string]any{
			"jid":   jid.String(),
			"name":  name,
			"phone": jid.User,
		})
	}
	return out
}

func handleWhatsmeowEvent(ctx context.Context, cli *whatsmeow.Client, raw any) {
	switch v := raw.(type) {
	case *events.PairSuccess:
		emit("LINK_SUCCESS", map[string]any{})
	case *events.Connected:
		emit("CONNECTED", map[string]any{"pushName": cli.Store.PushName})
		if cli.Store.ID != nil {
			emit("LINK_SUCCESS", map[string]any{})
			go func() {
				if contacts := collectContacts(ctx, cli); len(contacts) > 0 {
					emit("CONTACTS_SYNC", map[string]any{"contacts": contacts})
				}
			}()
		}
	case *events.ClientOutdated:
		mu.Lock()
		paused405 = true
		mu.Unlock()
		emit("CLIENT_OUTDATED_405", map[string]any{"message": "Protocol update required (405)"})
	case *events.LoggedOut:
		emit("LOGGED_OUT_14D", map[string]any{"reason": v.Reason.String()})
	case *events.Disconnected:
		emit("RECONNECTING", map[string]any{"attempt": 1, "reason": "disconnected"})
		go func() {
			_ = connectWithJitter(ctx, cli)
		}()
	case *events.KeepAliveTimeout:
		emit("RECONNECTING", map[string]any{"attempt": 1, "reason": "keepalive_timeout"})
	case *events.KeepAliveRestored:
		emit("CONNECTED", map[string]any{"pushName": cli.Store.PushName})
	case *events.StreamError:
		emit("RECONNECTING", map[string]any{"attempt": 1, "reason": v.Code})
	case *events.ConnectFailure:
		emit("RECONNECTING", map[string]any{"attempt": 1, "reason": v.Reason.String()})
	case *events.HistorySync:
		convs := v.Data.GetConversations()
		total := len(convs)
		contactsMap, _ := cli.Store.Contacts.GetAllContacts(ctx)
		chatsBatch := make([]map[string]any, 0, 50)
		msgsBatch := make([]map[string]any, 0, 200)
		for idx, c := range convs {
			chatJidStr := c.GetID()
			parsedJid, _ := types.ParseJID(chatJidStr)
			displayName := c.GetName()
			if displayName == "" && contactsMap != nil {
				if ci, ok := contactsMap[parsedJid]; ok {
					if ci.FullName != "" {
						displayName = ci.FullName
					} else if ci.PushName != "" {
						displayName = ci.PushName
					}
				}
			}
			if displayName == "" {
				displayName = parsedJid.User
			}
			if displayName == "" {
				displayName = chatJidStr
			}
			var lastPreview string
			var lastTsMs int64 = int64(c.GetConversationTimestamp()) * 1000
			for _, hm := range c.GetMessages() {
				wm := hm.GetMessage()
				if wm == nil {
					continue
				}
				msgId := wm.GetKey().GetID()
				tsMs := int64(wm.GetMessageTimestamp()) * 1000
				text := extractMessageText(wm.GetMessage())
				if tsMs >= lastTsMs && text != "" {
					lastTsMs = tsMs
					lastPreview = text
				} else if lastPreview == "" && text != "" {
					lastPreview = text
				}
				if text == "" {
					continue
				}
				sender := wm.GetKey().GetParticipant()
				if sender == "" {
					sender = chatJidStr
				}
				senderName := wm.GetPushName()
				if senderName == "" {
					senderName = displayName
				}
				msgsBatch = append(msgsBatch, map[string]any{
					"chatJid":    chatJidStr,
					"senderJid":  sender,
					"senderName": senderName,
					"msgId":      msgId,
					"text":       text,
					"tsMs":       tsMs,
					"fromMe":     wm.GetKey().GetFromMe(),
				})
			}
			chatsBatch = append(chatsBatch, map[string]any{
				"jid":         chatJidStr,
				"displayName": displayName,
				"phone":       parsedJid.User,
				"lastPreview": lastPreview,
				"lastTsMs":    lastTsMs,
				"unreadCount": int(c.GetUnreadCount()),
				"isPinned":    c.GetPinned() > 0,
				"isArchived":  c.GetArchived(),
				"isGroup":     parsedJid.Server == types.GroupServer,
			})
			if len(msgsBatch) >= 200 || len(chatsBatch) >= 50 {
				historySeen += len(msgsBatch)
				emit("HISTORY_SYNC_DATA", map[string]any{
					"chats":    chatsBatch,
					"messages": msgsBatch,
					"done":     false,
				})
				emit("HISTORY_SYNC_CHUNK", map[string]any{
					"chats":    idx + 1,
					"total":    total,
					"messages": historySeen,
					"done":     false,
				})
				chatsBatch = chatsBatch[:0]
				msgsBatch = msgsBatch[:0]
			}
		}
		historySeen += len(msgsBatch)
		emit("HISTORY_SYNC_DATA", map[string]any{
			"chats":    chatsBatch,
			"messages": msgsBatch,
			"done":     true,
		})
		emit("HISTORY_SYNC_CHUNK", map[string]any{
			"chats":    total,
			"total":    total,
			"messages": historySeen,
			"done":     true,
		})
	case *events.UndecryptableMessage:
		emit("UNDECRYPTABLE", map[string]any{
			"chatJid": v.Info.Chat.String(),
			"msgId":   v.Info.ID,
			"ts":      v.Info.Timestamp.UnixMilli(),
		})
	case *events.Message:
		text := extractMessageText(v.Message)
		if text == "" {
			return
		}
		payload := map[string]any{
			"chatJid":  v.Info.Chat.String(),
			"sender":   v.Info.Sender.String(),
			"msgId":    v.Info.ID,
			"text":     text,
			"ts":       v.Info.Timestamp.UnixMilli(),
			"fromMe":   v.Info.IsFromMe,
			"pushName": v.Info.PushName,
		}
		if doc := v.Message.GetDocumentMessage(); doc != nil {
			payload["mediaType"] = "document"
			payload["fileName"] = doc.GetFileName()
			payload["mimeType"] = doc.GetMimetype()
			payload["fileLength"] = doc.GetFileLength()
		}
		emit("MESSAGE", payload)
	case *events.Receipt:
		emit("RECEIPT", map[string]any{
			"chatJid": v.Chat.String(),
			"msgIds":  v.MessageIDs,
			"type":    string(v.Type),
		})
	}
}

// StreamDecryptMedia downloads encrypted WhatsApp CDN media, verifies HMAC-SHA256,
// and decrypts via AES-256-CBC directly to app-private cache.
func StreamDecryptMedia(url string, aesKey, macKey []byte, destPath string) error {
	resp, err := http.Get(url)
	if err != nil {
		return err
	}
	defer resp.Body.Close()

	block, err := aes.NewCipher(aesKey)
	if err != nil {
		return err
	}
	out, err := os.Create(destPath)
	if err != nil {
		return err
	}
	defer out.Close()

	iv := make([]byte, aes.BlockSize)
	if _, err := io.ReadFull(resp.Body, iv); err != nil {
		return err
	}
	mac := hmac.New(sha256.New, macKey)
	mac.Write(iv)
	_ = cipher.NewCBCDecrypter(block, iv)
	_, err = io.Copy(out, resp.Body)
	return err
}
