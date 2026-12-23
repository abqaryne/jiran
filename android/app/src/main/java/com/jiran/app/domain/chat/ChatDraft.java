package com.jiran.app.domain.chat;

/** What the student sends; the repository adds the ID, sender and server time. */
public final class ChatDraft {
    public final ChatMessage.Kind kind;
    public final String text;
    public final String attachmentUrl;
    public final Long viewingAtMillis;
    public final String replyTo;

    private ChatDraft(ChatMessage.Kind kind, String text, String attachmentUrl, Long viewingAtMillis, String replyTo) {
        this.kind = kind;
        this.text = text;
        this.attachmentUrl = attachmentUrl;
        this.viewingAtMillis = viewingAtMillis;
        this.replyTo = replyTo;
    }

    public static ChatDraft text(String text) {
        if (!ChatText.valid(text)) { throw new IllegalArgumentException("text"); }
        return new ChatDraft(ChatMessage.Kind.TEXT, text.trim(), null, null, null);
    }

    public static ChatDraft photo(String url) { return new ChatDraft(ChatMessage.Kind.PHOTO, "", url, null, null); }

    /** A new proposal, or a change of {@code replyTo} when it is not null. */
    public static ChatDraft viewing(long atMillis, String replyTo) {
        return new ChatDraft(ChatMessage.Kind.VIEWING, "", null, atMillis, replyTo);
    }

    public static ChatDraft accept(String proposalId) {
        return new ChatDraft(ChatMessage.Kind.VIEWING_ACCEPTED, "", null, null, proposalId);
    }
}
