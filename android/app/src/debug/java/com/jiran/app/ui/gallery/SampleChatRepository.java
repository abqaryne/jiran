package com.jiran.app.ui.gallery;

import android.os.Handler;
import android.os.Looper;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.domain.chat.ChatDraft;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.ChatSummary;
import com.jiran.app.domain.request.ConnectionRequest;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fictional chats for the offline Messages preview (E5.2); sent messages stay in memory. */
final class SampleChatRepository implements ChatRepository {
    static final SampleChatRepository INSTANCE = new SampleChatRepository();
    static final String ME = "sample-me";
    private static final long MINUTE = 60_000L;
    private final Map<String, Chat> chats = new LinkedHashMap<>();
    private final Map<String, List<ChatMessage>> messages = new HashMap<>();
    private final Map<String, List<Listener>> listeners = new HashMap<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private int next;

    private SampleChatRepository() { reset(); }

    void reset() {
        long now = System.currentTimeMillis();
        chats.clear();
        messages.clear();
        chats.put("sample-host", new Chat("sample-host", "sample-aisyah", "Aisyah", "Fictional Residensi, Block C", true));
        chats.put("sample-match", new Chat("sample-match", "sample-nadia", "Nadia", null, true));
        chats.put("sample-ended", new Chat("sample-ended", "sample-rina", "Rina", null, false));
        long saturday = LocalDate.now().plusDays(3).atTime(LocalTime.of(10, 0))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        List<ChatMessage> host = new ArrayList<>();
        host.add(text("h1", ME, "Hi Aisyah, is this room still available?", now - 90 * MINUTE));
        host.add(text("h2", "sample-aisyah", "Yes it is. Want to come and see it this week?", now - 80 * MINUTE));
        host.add(text("h3", ME, "Yes please, any morning works for me.", now - 70 * MINUTE));
        host.add(new ChatMessage("h4", "sample-aisyah", ChatMessage.Kind.VIEWING, "", null, saturday, null,
                now - 60 * MINUTE));
        messages.put("sample-host", host);
        List<ChatMessage> match = new ArrayList<>();
        match.add(text("m1", "sample-nadia", "Hi! Our sleep times match. Are you looking near Pantai Dalam?",
                now - 300 * MINUTE));
        messages.put("sample-match", match);
        List<ChatMessage> ended = new ArrayList<>();
        ended.add(text("e1", ME, "Thanks, I found a room already.", now - 3 * 24 * 60 * MINUTE));
        messages.put("sample-ended", ended);
        next = 0;
    }

    /** After an accept: opens a chat with the first name, which a Connection may see. All names are fictional. */
    String connect(ConnectionRequest request) {
        String name = request.initials.startsWith("H") ? "Hana" : request.initials.startsWith("M") ? "Mei Ling" : "Sofea";
        if (!chats.containsKey(request.id)) {
            chats.put(request.id, new Chat(request.id, request.otherUid, name, request.place, true));
            List<ChatMessage> first = new ArrayList<>();
            first.add(text("first", request.otherUid, request.message, request.createdAtMillis));
            messages.put(request.id, first);
        }
        return request.id;
    }

    private static ChatMessage text(String id, String sender, String body, long at) {
        return new ChatMessage(id, sender, ChatMessage.Kind.TEXT, body, null, null, null, at);
    }

    @Override public String me() { return ME; }

    @Override public void chats(Callback<List<ChatSummary>> callback) {
        List<ChatSummary> list = new ArrayList<>();
        for (Chat chat : chats.values()) {
            List<ChatMessage> all = messages.get(chat.chatId);
            ChatMessage last = all == null || all.isEmpty() ? null : all.get(all.size() - 1);
            list.add(new ChatSummary(chat.chatId, chat.otherUid, chat.name, chat.place, last, chat.active));
        }
        list.sort((a, b) -> Long.compare(b.sortKey(), a.sortKey()));
        main.post(() -> callback.success(list));
    }

    @Override public void open(String chatId, Callback<Chat> callback) {
        Chat chat = chats.get(chatId);
        main.post(() -> {
            if (chat == null) {
                callback.failure(Problem.DENIED);
            } else {
                callback.success(chat);
            }
        });
    }

    @Override public Registration listen(String chatId, Listener listener) {
        listeners.computeIfAbsent(chatId, key -> new ArrayList<>()).add(listener);
        main.post(() -> listener.messages(new ArrayList<>(messages.get(chatId))));
        return () -> listeners.get(chatId).remove(listener);
    }

    @Override public void send(String chatId, ChatDraft draft, Callback<Void> callback) {
        List<ChatMessage> list = messages.get(chatId);
        Chat chat = chats.get(chatId);
        if (list == null || chat == null || !chat.active) {
            main.post(() -> callback.failure(Problem.DENIED));
            return;
        }
        list.add(new ChatMessage("local-" + (++next), ME, draft.kind, draft.text, draft.attachmentUrl,
                draft.viewingAtMillis, draft.replyTo, System.currentTimeMillis()));
        main.post(() -> {
            callback.success(null);
            for (Listener listener : new ArrayList<>(listeners.getOrDefault(chatId, new ArrayList<>()))) {
                listener.messages(new ArrayList<>(list));
            }
        });
    }
}
