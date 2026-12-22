package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.domain.request.ConnectionRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads {@code listingRequests} sent to and by the signed-in student, and the other person's public profile
 * ({@code users/{uid}}: initials, faculty, year, tags), plus requests from a Match ({@code matches}, E6.4).
 * Never reads private profiles, contacts or the exact address.
 */
public final class FirestoreRequestsRepository implements RequestsRepository {
    private static final int LIMIT = 100;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final MatchListRepository matches = new FirestoreMatchListRepository();
    private final NotificationsRepository notifications = new FirestoreNotificationsRepository();

    @Override public void load(Callback<Inbox> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        Task<QuerySnapshot> received = db.collection("listingRequests").whereEqualTo("hostUid", user.getUid())
                .limit(LIMIT).get();
        Task<QuerySnapshot> sent = db.collection("listingRequests").whereEqualTo("requesterUid", user.getUid())
                .limit(LIMIT).get();
        Tasks.whenAllSuccess(received, sent).addOnSuccessListener(ignored -> {
            List<DocumentSnapshot> in = received.getResult().getDocuments();
            List<DocumentSnapshot> out = sent.getResult().getDocuments();
            List<Task<DocumentSnapshot>> profiles = new ArrayList<>();
            Map<String, Task<DocumentSnapshot>> byUid = new HashMap<>();
            Map<String, Task<DocumentSnapshot>> byListing = new HashMap<>();
            for (DocumentSnapshot doc : in) { profile(byUid, profiles, doc.getString("requesterUid")); }
            for (DocumentSnapshot doc : out) {
                profile(byUid, profiles, doc.getString("hostUid"));
                String listingId = doc.getString("listingId");
                if (listingId != null && !byListing.containsKey(listingId)) {
                    Task<DocumentSnapshot> listing = db.collection("listings").document(listingId).get();
                    byListing.put(listingId, listing);
                    profiles.add(listing);
                }
            }
            Tasks.whenAllComplete(profiles).addOnSuccessListener(done -> {
                List<ConnectionRequest> receivedRequests = new ArrayList<>();
                List<ConnectionRequest> sentRequests = new ArrayList<>();
                for (DocumentSnapshot doc : in) {
                    add(receivedRequests, doc, ConnectionRequest.Direction.RECEIVED, doc.getString("requesterUid"), byUid, null);
                }
                for (DocumentSnapshot doc : out) {
                    add(sentRequests, doc, ConnectionRequest.Direction.SENT, doc.getString("hostUid"), byUid, byListing);
                }
                addMatchRequests(receivedRequests, sentRequests, callback);
            });
        }).addOnFailureListener(error -> callback.failure(problem(error)));
    }

    /** Requests from a Match (E6.4) join the same inbox, so both kinds use one accept and decline path. */
    private void addMatchRequests(List<ConnectionRequest> received, List<ConnectionRequest> sent,
            Callback<Inbox> callback) {
        matches.load(new MatchListRepository.Callback<MatchListRepository.Loaded>() {
            @Override public void success(MatchListRepository.Loaded value) {
                for (MatchCandidate match : value.matches) {
                    ConnectionRequest request = ConnectionRequest.fromMatch(match);
                    if (request == null) { continue; }
                    (request.direction == ConnectionRequest.Direction.RECEIVED ? received : sent).add(request);
                }
                callback.success(new Inbox(received, sent));
            }
            @Override public void failure(MatchListRepository.Problem problem) { callback.failure(convert(problem)); }
        });
    }

    private static Problem convert(MatchListRepository.Problem problem) {
        return Problem.valueOf(problem.name());
    }

    private void profile(Map<String, Task<DocumentSnapshot>> byUid, List<Task<DocumentSnapshot>> all, String uid) {
        if (uid == null || uid.contains("/") || byUid.containsKey(uid)) { return; }
        Task<DocumentSnapshot> task = db.collection("users").document(uid).get();
        byUid.put(uid, task);
        all.add(task);
    }

    private static void add(List<ConnectionRequest> into, DocumentSnapshot doc, ConnectionRequest.Direction direction,
            String otherUid, Map<String, Task<DocumentSnapshot>> byUid, Map<String, Task<DocumentSnapshot>> byListing) {
        try {
            DocumentSnapshot profile = snapshot(byUid.get(otherUid));
            String place = null;
            if (byListing != null) {
                DocumentSnapshot listing = snapshot(byListing.get(doc.getString("listingId")));
                place = listing == null ? null : listing.getString("buildingName");
            }
            Timestamp created = doc.getTimestamp("createdAt");
            @SuppressWarnings("unchecked")
            List<String> tags = profile != null && profile.get("lifestyleTags") instanceof List
                    ? (List<String>) profile.get("lifestyleTags") : null;
            Long year = profile == null ? null : profile.getLong("year");
            into.add(new ConnectionRequest(doc.getId(), ConnectionRequest.Source.LISTING, direction, otherUid,
                    profile == null ? null : profile.getString("initials"),
                    profile == null ? null : profile.getString("faculty"), year == null ? 0 : year.intValue(), tags,
                    null, null, place, doc.getString("message") == null ? "" : doc.getString("message"),
                    ConnectionRequest.fromStored(doc.getString("status")),
                    created == null ? 0 : created.toDate().getTime()));
        } catch (IllegalArgumentException | ClassCastException error) {
            // A malformed request is skipped rather than shown with guessed fields.
        }
    }

    private static DocumentSnapshot snapshot(Task<DocumentSnapshot> task) {
        return task != null && task.isSuccessful() && task.getResult() != null && task.getResult().exists()
                ? task.getResult() : null;
    }

    @Override public void decide(ConnectionRequest request, boolean accept, Callback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        if (request.source == ConnectionRequest.Source.MATCH) {
            // A request from a Match is answered on my side of matches/{id}; Rules allow it only while pending.
            FirestoreMatchListRepository.writeSide(db, auth.getCurrentUser().getUid(), request.id,
                    accept ? MatchCandidate.Side.ACCEPTED : MatchCandidate.Side.REJECTED, null,
                    new MatchListRepository.Callback<Void>() {
                        @Override public void success(Void value) {
                            notifyDecision(request, accept, callback);
                        }
                        @Override public void failure(MatchListRepository.Problem problem) {
                            callback.failure(convert(problem));
                        }
                    });
            return;
        }
        Map<String, Object> change = new HashMap<>();
        change.put("status", accept ? "accepted" : "rejected");
        change.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("listingRequests").document(request.id).update(change)
                .addOnSuccessListener(ignored -> notifyDecision(request, accept, callback))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    private void notifyDecision(ConnectionRequest request, boolean accept, Callback<Void> callback) {
        notifications.writeRequestDecisionNotification(request.otherUid, request.id, accept,
                new NotificationsRepository.Callback<Void>() {
                    @Override public void success(Void value) { callback.success(null); }
                    @Override public void failure(NotificationsRepository.Problem problem) { callback.success(null); }
                });
    }

    private static Problem problem(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) { return Problem.DENIED; }
            if (code == FirebaseFirestoreException.Code.UNAUTHENTICATED) { return Problem.SIGN_IN_REQUIRED; }
            if (code == FirebaseFirestoreException.Code.NOT_FOUND
                    || code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) { return Problem.CHANGED; }
        }
        return Problem.NETWORK;
    }
}
