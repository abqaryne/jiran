package com.jiran.app.data;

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
import com.jiran.app.domain.notification.AppNotification;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Firestore-backed {@link NotificationsRepository} (E5.4).
 * Reads and marks {@code notifications} as read for the signed-in recipient, writes sanitized notification
 * payloads (type + target ID only), and manages {@code users/{uid}/fcmTokens/{tokenId}}.
 */
public final class FirestoreNotificationsRepository implements NotificationsRepository {
    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public FirestoreNotificationsRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    FirestoreNotificationsRepository(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    @Override
    public void listLatest(int limit, Callback<List<AppNotification>> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        latestQuery(user.getUid(), limit).get()
                .addOnSuccessListener(snapshot -> callback.success(parseAll(snapshot)))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override
    public ListenerHandle observeLatest(int limit, Callback<List<AppNotification>> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return () -> { };
        }
        ListenerRegistration registration = latestQuery(user.getUid(), limit)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.failure(problem(error));
                        return;
                    }
                    if (snapshot != null) {
                        callback.success(parseAll(snapshot));
                    }
                });
        return registration::remove;
    }

    @Override
    public void markAsRead(String notificationId, Callback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        try {
            NotificationData.validateId(notificationId, "notificationId");
        } catch (IllegalArgumentException error) {
            callback.failure(Problem.INVALID);
            return;
        }
        Map<String, Object> update = new HashMap<>();
        update.put("read", Boolean.TRUE);
        db.collection("notifications").document(notificationId).update(update)
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override
    public void writeNewRequestNotification(String recipientUid, String requestId, Callback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        DocumentReference ref = db.collection("notifications").document();
        Map<String, Object> payload;
        try {
            payload = NotificationData.forNewRequest(ref.getId(), recipientUid, requestId);
        } catch (IllegalArgumentException error) {
            callback.failure(Problem.INVALID);
            return;
        }
        payload.put("createdAt", FieldValue.serverTimestamp());
        ref.set(payload)
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override
    public void writeRequestDecisionNotification(String recipientUid, String requestId, boolean accepted,
            Callback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        DocumentReference ref = db.collection("notifications").document();
        Map<String, Object> payload;
        try {
            payload = NotificationData.forRequestDecision(ref.getId(), recipientUid, requestId, accepted);
        } catch (IllegalArgumentException error) {
            callback.failure(Problem.INVALID);
            return;
        }
        payload.put("createdAt", FieldValue.serverTimestamp());
        ref.set(payload)
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override
    public void writeNewChatMessageNotification(String recipientUid, String chatId, Callback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        DocumentReference ref = db.collection("notifications").document();
        Map<String, Object> payload;
        try {
            payload = NotificationData.forNewChatMessage(ref.getId(), recipientUid, chatId);
        } catch (IllegalArgumentException error) {
            callback.failure(Problem.INVALID);
            return;
        }
        payload.put("createdAt", FieldValue.serverTimestamp());
        ref.set(payload)
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override
    public void saveFcmToken(String token, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        String docId;
        Map<String, Object> payload;
        try {
            docId = NotificationData.tokenDocId(token);
            payload = NotificationData.fcmTokenPayload(token);
        } catch (IllegalArgumentException error) {
            callback.failure(Problem.INVALID);
            return;
        }
        payload.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("users").document(user.getUid()).collection("fcmTokens").document(docId)
                .set(payload)
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override
    public void removeFcmToken(String token, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        String docId;
        try {
            docId = NotificationData.tokenDocId(token);
        } catch (IllegalArgumentException error) {
            callback.failure(Problem.INVALID);
            return;
        }
        db.collection("users").document(user.getUid()).collection("fcmTokens").document(docId)
                .delete()
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override
    public void removeAllFcmTokens(Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        db.collection("users").document(user.getUid()).collection("fcmTokens").get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        callback.success(null);
                        return;
                    }
                    WriteBatch batch = db.batch();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        batch.delete(doc.getReference());
                    }
                    batch.commit()
                            .addOnSuccessListener(ignored -> callback.success(null))
                            .addOnFailureListener(error -> callback.failure(problem(error)));
                })
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    private Query latestQuery(String uid, int limit) {
        int safeLimit = limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        return db.collection("notifications")
                .whereEqualTo("recipientUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit);
    }

    private static List<AppNotification> parseAll(QuerySnapshot snapshot) {
        List<AppNotification> items = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Timestamp created = doc.getTimestamp("createdAt");
            Object dataObj = doc.get("data");
            Map<?, ?> dataMap = dataObj instanceof Map ? (Map<?, ?>) dataObj : null;
            AppNotification item = NotificationData.fromFields(
                    doc.getId(),
                    doc.getString("recipientUid"),
                    doc.getString("title"),
                    doc.getString("body"),
                    doc.getString("type"),
                    dataMap,
                    doc.getBoolean("read"),
                    created == null ? 0L : created.toDate().getTime());
            if (item != null) {
                items.add(item);
            }
        }
        return items;
    }

    private static Problem problem(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return Problem.DENIED;
            }
            if (code == FirebaseFirestoreException.Code.UNAUTHENTICATED) {
                return Problem.SIGN_IN_REQUIRED;
            }
            if (code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return Problem.NOT_FOUND;
            }
        }
        return Problem.NETWORK;
    }
}
