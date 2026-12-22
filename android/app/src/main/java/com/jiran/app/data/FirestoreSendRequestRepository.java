package com.jiran.app.data;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import java.util.HashMap;
import java.util.Map;

/** Writes exactly the fields the E2.3 Rules require; the Rules check the Host, the Listing state and the times. */
public final class FirestoreSendRequestRepository implements SendRequestRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final NotificationsRepository notifications = new FirestoreNotificationsRepository();

    private DocumentReference ref(String listingId, FirebaseUser user) {
        return db.collection("listingRequests").document(listingId + "_" + user.getUid());
    }

    @Override public void load(String listingId, Callback<String> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        ref(listingId, user).get()
                .addOnSuccessListener(doc -> callback.success(doc.exists() ? doc.getString("status") : null))
                .addOnFailureListener(error -> {
                    // Reading a request that does not exist is denied by the Rules (no resource), so treat it as none.
                    if (error instanceof FirebaseFirestoreException && ((FirebaseFirestoreException) error).getCode()
                            == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        callback.success(null);
                    } else {
                        callback.failure(problem(error));
                    }
                });
    }

    @Override public void send(String listingId, String hostUid, String message, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("requestId", listingId + "_" + user.getUid());
        data.put("listingId", listingId);
        data.put("hostUid", hostUid);
        data.put("requesterUid", user.getUid());
        data.put("message", message);
        data.put("status", "pending");
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("updatedAt", FieldValue.serverTimestamp());
        ref(listingId, user).set(data).addOnSuccessListener(ignored -> notifications.writeNewRequestNotification(
                hostUid, listingId + "_" + user.getUid(), new NotificationsRepository.Callback<Void>() {
                    @Override public void success(Void value) { callback.success(null); }
                    @Override public void failure(NotificationsRepository.Problem problem) { callback.success(null); }
                }))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override public void cancel(String listingId, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        Map<String, Object> change = new HashMap<>();
        change.put("status", "cancelled");
        change.put("updatedAt", FieldValue.serverTimestamp());
        ref(listingId, user).update(change).addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    private static Problem problem(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) { return Problem.NOT_ACCEPTING; }
            if (code == FirebaseFirestoreException.Code.UNAUTHENTICATED) { return Problem.SIGN_IN_REQUIRED; }
        }
        return Problem.NETWORK;
    }
}
