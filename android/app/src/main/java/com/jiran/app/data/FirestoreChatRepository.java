package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.jiran.app.domain.chat.ChatDraft;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.ChatSummary;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chats from {@code connections/{pairId}} (written by the Worker, ADR-0007) and {@code chats/{pairId}/messages}.
 * The other person's first name comes from {@code users/{uid}/private/contact}, which Rules open only while the
 * Connection is active; otherwise the public initials are shown.
 */
public final class FirestoreChatRepository implements ChatRepository {
    private static final int CHATS = 50;
    private static final int MESSAGES = 500;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    @Override public String me() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }

    @Override public void chats(Callback<List<ChatSummary>> callback) {
        String me = me();
        if (me == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        Task<QuerySnapshot> asA = db.collection("connections").whereEqualTo("uidA", me).limit(CHATS).get();
        Task<QuerySnapshot> asB = db.collection("connections").whereEqualTo("uidB", me).limit(CHATS).get();
        Tasks.whenAllSuccess(asA, asB).addOnSuccessListener(ignored -> {
            List<DocumentSnapshot> connections = new ArrayList<>(asA.getResult().getDocuments());
            connections.addAll(asB.getResult().getDocuments());
            List<Task<Chat>> headers = new ArrayList<>();
            List<Task<QuerySnapshot>> lasts = new ArrayList<>();
            for (DocumentSnapshot connection : connections) {
                headers.add(header(me, connection));
                lasts.add(messages(connection.getId()).orderBy("sentAt", Query.Direction.DESCENDING).limit(1).get());
            }
            List<Task<?>> all = new ArrayList<>(headers);
            all.addAll(lasts);
            Tasks.whenAllComplete(all).addOnSuccessListener(done -> {
                List<ChatSummary> chats = new ArrayList<>();
                for (int i = 0; i < connections.size(); i++) {
                    Chat chat = headers.get(i).isSuccessful() ? headers.get(i).getResult() : null;
                    if (chat == null) { continue; }
                    ChatMessage last = null;
                    if (lasts.get(i).isSuccessful() && !lasts.get(i).getResult().isEmpty()) {
                        last = message(lasts.get(i).getResult().getDocuments().get(0));
                    }
                    chats.add(new ChatSummary(chat.chatId, chat.otherUid, chat.name, chat.place, last, chat.active));
                }
                chats.sort((a, b) -> Long.compare(b.sortKey(), a.sortKey()));
                callback.success(chats);
            });
        }).addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override public void open(String chatId, Callback<Chat> callback) {
        String me = me();
        if (me == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        db.collection("connections").document(chatId).get().addOnSuccessListener(connection -> {
            if (!connection.exists()) {
                callback.failure(Problem.DENIED);
                return;
            }
            header(me, connection).addOnSuccessListener(chat -> {
                if (chat == null) {
                    callback.failure(Problem.DENIED);
                } else if (!chat.active) {
                    callback.success(chat);
                } else {
                    ensureChat(me, chat, callback);
                }
            }).addOnFailureListener(error -> callback.failure(problem(error)));
        }).addOnFailureListener(error -> callback.failure(problem(error)));
    }

    private void ensureChat(String me, Chat chat, Callback<Chat> callback) {
        DocumentReference doc = db.collection("chats").document(chat.chatId);
        doc.get().addOnSuccessListener(existing -> {
            if (existing.exists()) {
                callback.success(chat);
                return;
            }
            Map<String, Object> data = new HashMap<>();
            data.put("chatId", chat.chatId);
            data.put("participantUids", Arrays.asList(me, chat.otherUid));
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("lastMessageAt", FieldValue.serverTimestamp());
            doc.set(data).addOnSuccessListener(ignored -> callback.success(chat))
                    .addOnFailureListener(error -> callback.failure(problem(error)));
        }).addOnFailureListener(error -> callback.failure(problem(error)));
    }

    /** The other person, the place and the state of a Connection; null when the document is malformed. */
    private Task<Chat> header(String me, DocumentSnapshot connection) {
        String uidA = connection.getString("uidA");
        String uidB = connection.getString("uidB");
        if (uidA == null || uidB == null || (!me.equals(uidA) && !me.equals(uidB))) { return Tasks.forResult(null); }
        String other = me.equals(uidA) ? uidB : uidA;
        boolean active = "active".equals(connection.getString("status"));
        String listingId = connection.getString("listingId");
        Task<DocumentSnapshot> contact = active
                ? db.collection("users").document(other).collection("private").document("contact").get()
                : Tasks.forException(new IllegalStateException("ended"));
        Task<DocumentSnapshot> profile = db.collection("users").document(other).get();
        Task<DocumentSnapshot> listing = listingId == null || listingId.contains("/")
                ? Tasks.forException(new IllegalStateException("none"))
                : db.collection("listings").document(listingId).get();
        return Tasks.whenAllComplete(contact, profile, listing).continueWith(done -> {
            String name = field(contact, "firstName");
            if (name == null) { name = field(profile, "initials"); }
            return new Chat(connection.getId(), other, name, field(listing, "buildingName"), active);
        });
    }

    @Override public Registration listen(String chatId, Listener listener) {
        ListenerRegistration registration = messages(chatId).orderBy("sentAt", Query.Direction.ASCENDING)
                .limitToLast(MESSAGES).addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null) {
                        listener.failure(error == null ? Problem.NETWORK : problem(error));
                        return;
                    }
                    List<ChatMessage> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        ChatMessage message = message(doc);
                        if (message != null) { list.add(message); }
                    }
                    listener.messages(list);
                });
        return registration::remove;
    }

    @Override public void send(String chatId, ChatDraft draft, Callback<Void> callback) {
        String me = me();
        if (me == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        DocumentReference doc = messages(chatId).document();
        Map<String, Object> data = new HashMap<>();
        data.put("messageId", doc.getId());
        data.put("senderUid", me);
        data.put("kind", draft.kind.stored);
        data.put("text", draft.text);
        data.put("attachmentType", draft.kind == ChatMessage.Kind.PHOTO ? "photo" : "none");
        if (draft.attachmentUrl != null) { data.put("attachmentUrl", draft.attachmentUrl); }
        if (draft.viewingAtMillis != null) { data.put("viewingAt", new Timestamp(new Date(draft.viewingAtMillis))); }
        if (draft.replyTo != null) { data.put("replyTo", draft.replyTo); }
        data.put("sentAt", FieldValue.serverTimestamp());
        WriteBatch batch = db.batch();
        batch.set(doc, data);
        batch.update(db.collection("chats").document(chatId), "lastMessageAt", FieldValue.serverTimestamp());
        batch.commit().addOnSuccessListener(ignored -> {
                    WorkerNotifier.message(chatId, doc.getId());
                    callback.success(null);
                })
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    private com.google.firebase.firestore.CollectionReference messages(String chatId) {
        return db.collection("chats").document(chatId).collection("messages");
    }

    /** A malformed or unknown message is skipped rather than shown with guessed fields. */
    static ChatMessage message(DocumentSnapshot doc) {
        try {
            ChatMessage.Kind kind = ChatMessage.Kind.from(doc.getString("kind"));
            if (kind == null) { return null; }
            Timestamp sent = doc.getTimestamp("sentAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
            Timestamp at = doc.getTimestamp("viewingAt");
            boolean local = doc.getMetadata().hasPendingWrites();
            return new ChatMessage(doc.getId(), doc.getString("senderUid"), kind, doc.getString("text"),
                    doc.getString("attachmentUrl"), at == null ? null : at.toDate().getTime(), doc.getString("replyTo"),
                    local || sent == null ? 0 : sent.toDate().getTime());
        } catch (IllegalArgumentException | NullPointerException error) {
            return null;
        }
    }

    private static String field(Task<DocumentSnapshot> task, String name) {
        if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) { return null; }
        String value = task.getResult().getString(name);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    static Problem problem(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) { return Problem.DENIED; }
            if (code == FirebaseFirestoreException.Code.UNAUTHENTICATED) { return Problem.SIGN_IN_REQUIRED; }
        }
        return Problem.NETWORK;
    }
}
