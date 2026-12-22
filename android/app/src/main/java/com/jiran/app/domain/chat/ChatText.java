package com.jiran.app.domain.chat;

/** A text message: 1 to 2000 characters after trimming, the same limits the Rules check (E5.2). */
public final class ChatText {
    public static final int MAX = 2000;

    private ChatText() { }

    public static boolean valid(String text) {
        if (text == null) { return false; }
        String trimmed = text.trim();
        return !trimmed.isEmpty() && trimmed.length() <= MAX;
    }
}
