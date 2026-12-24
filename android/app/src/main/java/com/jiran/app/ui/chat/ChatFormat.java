package com.jiran.app.ui.chat;

import android.content.Context;
import com.jiran.app.R;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.ChatSummary;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Texts for chats: viewing times in the student's time zone (24-hour) and the preview line of a chat. */
final class ChatFormat {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEEE, d MMM, HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private ChatFormat() { }

    static String when(long millis, ZoneId zone) { return WHEN.format(Instant.ofEpochMilli(millis).atZone(zone)); }

    /** The date picker's day (UTC midnight) as "Saturday, 14 Nov". */
    static String day(long dayUtcMillis) { return DAY.format(Instant.ofEpochMilli(dayUtcMillis).atZone(ZoneId.of("UTC"))); }

    static String time(int hour, int minute) { return TIME.format(java.time.LocalTime.of(hour, minute)); }

    static String title(Context context, String name, String place) {
        String shown = name == null || name.isEmpty() ? context.getString(R.string.chat_title_fallback) : name;
        return place == null ? shown : context.getString(R.string.chat_row_title_place, shown, place);
    }

    /** The latest message as one line: the text, "Photo", "Viewing · …" or "Viewing confirmed". */
    static String preview(Context context, ChatSummary chat, String me, ZoneId zone) {
        ChatMessage last = chat.last;
        if (last == null) {
            return context.getString(chat.active ? R.string.chat_row_no_messages : R.string.chat_row_ended);
        }
        String body = body(context, last, zone);
        return last.sentBy(me) ? context.getString(R.string.chat_preview_you, body) : body;
    }

    private static String body(Context context, ChatMessage last, ZoneId zone) {
        switch (last.kind) {
            case PHOTO:
                return context.getString(R.string.chat_preview_photo);
            case VIEWING:
                return context.getString(R.string.chat_preview_viewing, when(last.viewingAtMillis, zone));
            case VIEWING_ACCEPTED:
                return context.getString(R.string.chat_preview_confirmed);
            default:
                return last.text;
        }
    }
}
