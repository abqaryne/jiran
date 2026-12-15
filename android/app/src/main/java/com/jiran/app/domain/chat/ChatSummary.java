package com.jiran.app.domain.chat;

import java.util.Objects;

/** One row of Messages · Chats: a Connection and its latest message. */
public final class ChatSummary {
    public final String chatId;
    public final String otherUid;
    /** First name once connected (private/contact); initials when the name cannot be read. */
    public final String name;
    /** The Building of the Listing for a Host Connection, or null for a Match. */
    public final String place;
    public final ChatMessage last;
    public final boolean active;

    public ChatSummary(String chatId, String otherUid, String name, String place, ChatMessage last, boolean active) {
        this.chatId = Objects.requireNonNull(chatId);
        this.otherUid = Objects.requireNonNull(otherUid);
        this.name = name == null ? "" : name;
        this.place = place;
        this.last = last;
        this.active = active;
    }

    /** Newest first; chats with no message yet go last. */
    public long sortKey() { return last == null ? 0 : last.sentAtMillis; }
}
