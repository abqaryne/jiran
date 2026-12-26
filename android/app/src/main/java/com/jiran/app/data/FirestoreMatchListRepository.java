package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.domain.match.MatchReasons;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the server-written {@code matches} where the student is uidA or uidB, and the other student's public
 * profile ({@code users/{uid}}: initials, faculty, year, tags). Writes only the student's own side
 * (statusA/messageA or statusB/messageB); Rules check every transition (E6.4). Never reads private data.
 */
public final class FirestoreMatchListRepository implements MatchListRepository {
    /** The function scores up to 100 candidates (E6.2); the list shows the top 20. */
    private static final int LIMIT = 100;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    @Override public void load(Callback<Loaded> callback) {
        MatchScores.shared().whenIdle(() -> read(new Callback<Loaded>() {
            @Override public void success(Loaded loaded) {
                if (!loaded.matches.isEmpty()) {
                    callback.success(loaded);
                    return;
                }
                // No Match yet: the answers may be older than the server, so ask for the scores once.
                MatchScores.shared().update(outcome -> {
                    if (outcome == MatchScores.Outcome.UPDATED) {
                        read(callback);
                    } else if (outcome == MatchScores.Outcome.FAILED) {
                        callback.failure(Problem.NETWORK);
                    } else {
                        callback.success(loaded);
                    }
                });
            }
            @Override public void failure(Problem problem) { callback.failure(problem); }
        }));
    }

    private void read(Callback<Loaded> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        String me = user.getUid();
        Task<QuerySnapshot> asA = db.collection("matches").whereEqualTo("uidA", me).limit(LIMIT).get();
        Task<QuerySnapshot> asB = db.collection("matches").whereEqualTo("uidB", me).limit(LIMIT).get();
        Task<DocumentSnapshot> mine = db.collection("users").document(me).get();
        Tasks.whenAllSuccess(asA, asB).addOnSuccessListener(ignored -> {
            List<DocumentSnapshot> docs = new ArrayList<>(asA.getResult().getDocuments());
            docs.addAll(asB.getResult().getDocuments());
            Map<String, Task<DocumentSnapshot>> profiles = new HashMap<>();
            List<Task<DocumentSnapshot>> waits = new ArrayList<>();
            waits.add(mine);
            for (DocumentSnapshot doc : docs) {
                String other = me.equals(doc.getString("uidA")) ? doc.getString("uidB") : doc.getString("uidA");
                if (other != null && !other.contains("/") && !profiles.containsKey(other)) {
                    Task<DocumentSnapshot> task = db.collection("users").document(other).get();
                    profiles.put(other, task);
                    waits.add(task);
                }
            }
            Tasks.whenAllComplete(waits).addOnSuccessListener(done -> {
                List<MatchCandidate> matches = new ArrayList<>();
                for (DocumentSnapshot doc : docs) {
                    MatchCandidate candidate = candidate(me, doc, profiles);
                    if (candidate != null) { matches.add(candidate); }
                }
                DocumentSnapshot own = snapshot(mine);
                callback.success(new Loaded(own == null ? null : own.getString("faculty"), matches));
            });
        }).addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @SuppressWarnings("unchecked")
    private static MatchCandidate candidate(String me, DocumentSnapshot doc, Map<String, Task<DocumentSnapshot>> profiles) {
        try {
            boolean iAmA = me.equals(doc.getString("uidA"));
            String other = iAmA ? doc.getString("uidB") : doc.getString("uidA");
            DocumentSnapshot profile = snapshot(profiles.get(other));
            Long score = doc.getLong("scoreBasisPoints");
            List<MatchCandidate.Factor> factors = new ArrayList<>();
            if (doc.get("factors") instanceof List) {
                for (Object raw : (List<Object>) doc.get("factors")) {
                    Map<String, Object> entry = (Map<String, Object>) raw;
                    Object similarity = entry.get("similarityBasisPoints");
                    factors.add(new MatchCandidate.Factor((String) entry.get("factor"),
                            similarity instanceof Number ? ((Number) similarity).intValue() : null));
                }
            }
            List<MatchCandidate.Reason> reasons = new ArrayList<>();
            if (doc.get("reasons") instanceof List) {
                for (Object raw : (List<Object>) doc.get("reasons")) {
                    Map<String, Object> entry = (Map<String, Object>) raw;
                    reasons.add(new MatchCandidate.Reason((String) entry.get("factor"), (String) entry.get("code")));
                }
            }
            Long year = profile == null ? null : profile.getLong("year");
            List<String> tags = profile != null && profile.get("lifestyleTags") instanceof List
                    ? (List<String>) profile.get("lifestyleTags") : null;
            return new MatchCandidate(doc.getId(), other,
                    profile == null ? null : profile.getString("initials"),
                    profile == null ? null : profile.getString("faculty"), year == null ? 0 : year.intValue(), tags,
                    score == null ? null : score.intValue(), factors, reasons,
                    MatchCandidate.side(doc.getString(iAmA ? "statusA" : "statusB")),
                    MatchCandidate.side(doc.getString(iAmA ? "statusB" : "statusA")),
                    doc.getString(iAmA ? "messageB" : "messageA"),
                    doc.getTimestamp("updatedAt") == null ? 0 : doc.getTimestamp("updatedAt").toDate().getTime(),
                    MatchReasons.fromStored(doc.get("aiGenerated"), doc.get("fallbackUsed"), doc.get("aiReasons"),
                            reasons));
        } catch (IllegalArgumentException | ClassCastException | NullPointerException error) {
            // A malformed Match is skipped rather than shown with guessed fields.
            return null;
        }
    }

    @Override public void connect(MatchCandidate match, String message, Callback<Void> callback) {
        write(match, MatchCandidate.Side.REQUESTED, message, callback);
    }

    @Override public void pass(MatchCandidate match, Callback<Void> callback) {
        write(match, MatchCandidate.Side.REJECTED, null, callback);
    }

    /** Shared with the Requests inbox (E5.1): accept or decline a request from a Match. */
    static void writeSide(FirebaseFirestore db, String me, String matchId, MatchCandidate.Side side, String message,
            Callback<Void> callback) {
        // The ID is the two UIDs sorted and joined with "_", so the prefix says which side is mine.
        boolean sideA = matchId.startsWith(me + "_");
        if (!sideA && !matchId.endsWith("_" + me)) {
            callback.failure(Problem.DENIED);
            return;
        }
        String suffix = sideA ? "A" : "B";
        Map<String, Object> change = new HashMap<>();
        change.put("status" + suffix, MatchCandidate.stored(side));
        if (message != null) { change.put("message" + suffix, message); }
        change.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("matches").document(matchId).update(change)
                .addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    private void write(MatchCandidate match, MatchCandidate.Side side, String message, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        // Passing on somebody who never asked is private, so nobody is told.
        boolean tell = side == MatchCandidate.Side.REQUESTED || match.theirs == MatchCandidate.Side.REQUESTED;
        writeSide(db, user.getUid(), match.matchId, side, message, new Callback<Void>() {
            @Override public void success(Void value) {
                if (tell) { WorkerNotifier.match(match.matchId); }
                callback.success(null);
            }
            @Override public void failure(Problem problem) { callback.failure(problem); }
        });
    }

    private static DocumentSnapshot snapshot(Task<DocumentSnapshot> task) {
        return task != null && task.isSuccessful() && task.getResult() != null && task.getResult().exists()
                ? task.getResult() : null;
    }

    static Problem problem(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) { return Problem.CHANGED; }
            if (code == FirebaseFirestoreException.Code.UNAUTHENTICATED) { return Problem.SIGN_IN_REQUIRED; }
            if (code == FirebaseFirestoreException.Code.NOT_FOUND) { return Problem.CHANGED; }
        }
        return Problem.NETWORK;
    }
}
