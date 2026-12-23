package com.jiran.app.domain.chat;

import java.util.Objects;

/**
 * One message in {@code chats/{chatId}/messages} (E5.2). Messages never change after they are sent (Rules), so a
 * viewing proposal is answered by a new message: {@link Kind#VIEWING_ACCEPTED} or another {@link Kind#VIEWING}
 * with {@code replyTo} set to the proposal it changes.
 */
public final class ChatMessage {
    public enum Kind {
        TEXT("text"), PHOTO("photo"), VIEWING("viewing"), VIEWING_ACCEPTED("viewingAccepted");

        public final String stored;

        Kind(String stored) { this.stored = stored; }

        /** The kind for a stored value, or null for a kind this app does not know (the message is skipped). */
        public static Kind from(String stored) {
            for (Kind kind : values()) {
                if (kind.stored.equals(stored)) { return kind; }
            }
            return null;
        }
    }

    public final String id;
    public final String senderUid;
    public final Kind kind;
    public final String text;
    public final String attachmentUrl;
    public final Long viewingAtMillis;
    public final String replyTo;
    /** Server time; 0 while the message is still on its way (the local copy before the server answers). */
    public final long sentAtMillis;

    public ChatMessage(String id, String senderUid, Kind kind, String text, String attachmentUrl, Long viewingAtMillis,
            String replyTo, long sentAtMillis) {
        this.id = Objects.requireNonNull(id);
        this.senderUid = Objects.requireNonNull(senderUid);
        this.kind = Objects.requireNonNull(kind);
        this.text = text == null ? "" : text;
        this.attachmentUrl = attachmentUrl;
        this.viewingAtMillis = viewingAtMillis;
        this.replyTo = replyTo;
        this.sentAtMillis = sentAtMillis;
        if (kind == Kind.VIEWING && viewingAtMillis == null) { throw new IllegalArgumentException("viewingAt"); }
        if (kind == Kind.VIEWING_ACCEPTED && replyTo == null) { throw new IllegalArgumentException("replyTo"); }
        if (kind == Kind.PHOTO && attachmentUrl == null) { throw new IllegalArgumentException("attachmentUrl"); }
    }

    public boolean sentBy(String uid) { return senderUid.equals(uid); }

    public boolean pending() { return sentAtMillis == 0; }
}
