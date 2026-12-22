package com.jiran.app.data;

import com.jiran.app.domain.chat.ChatDraft;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.ChatSummary;
import java.util.List;

/** E5.2 chats: one per Connection, with the pair ID as its ID. All callbacks return on the main thread. */
public interface ChatRepository {
    enum Problem { SIGN_IN_REQUIRED, NETWORK, DENIED }

    interface Callback<T> {
        void success(T value);
        void failure(Problem problem);
    }

    /** Live messages, oldest first; called again on every change from either side. */
    interface Listener {
        void messages(List<ChatMessage> messages);
        void failure(Problem problem);
    }

    interface Registration { void remove(); }

    /** The chat header: who the other person is, where (for a Host Connection), and if it is still open. */
    final class Chat {
        public final String chatId;
        public final String otherUid;
        public final String name;
        public final String place;
        public final boolean active;

        public Chat(String chatId, String otherUid, String name, String place, boolean active) {
            this.chatId = chatId;
            this.otherUid = otherUid;
            this.name = name == null ? "" : name;
            this.place = place;
            this.active = active;
        }
    }

    /** The signed-in student's UID, or null. */
    String me();

    /** Every Connection of the student, active or ended, with its latest message. */
    void chats(Callback<List<ChatSummary>> callback);

    /** Reads the Connection; while it is active, creates the chat document the first time. */
    void open(String chatId, Callback<Chat> callback);

    Registration listen(String chatId, Listener listener);

    void send(String chatId, ChatDraft draft, Callback<Void> callback);
}
