package com.jiran.app.data;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.jiran.app.domain.match.MatchAnswers;
import java.util.HashMap;
import java.util.Map;

/** Reads and writes only the signed-in student's documents; the server reads all profiles with admin access. */
public final class FirestoreMatchProfileRepository implements MatchProfileRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    @Override public void load(Callback<Loaded> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        DocumentReference profile = db.collection("users").document(user.getUid()).collection("private").document("profile");
        profileRef(user).get().addOnSuccessListener(match -> profile.get().addOnSuccessListener(prof -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> answers = match.exists() && match.get("answers") instanceof Map
                    ? (Map<String, Object>) match.get("answers") : null;
            callback.success(new Loaded(MatchAnswers.fromFields(answers), match.exists(),
                    longOrNull(prof, "budgetMinSen"), longOrNull(prof, "budgetMaxSen")));
        }).addOnFailureListener(error -> callback.failure(problem(error))))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override public void save(MatchAnswers answers, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(Problem.SIGN_IN_REQUIRED);
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("uid", user.getUid());
        data.put("answers", answers.toFields());
        data.put("updatedAt", FieldValue.serverTimestamp());
        profileRef(user).set(data).addOnSuccessListener(ignored -> callback.success(null))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override public void answersFinished() { MatchScores.answersChanged(); }

    private DocumentReference profileRef(FirebaseUser user) {
        return db.collection("matchProfiles").document(user.getUid());
    }

    private static Long longOrNull(DocumentSnapshot snapshot, String field) {
        return snapshot.exists() && snapshot.get(field) instanceof Long ? snapshot.getLong(field) : null;
    }

    private static Problem problem(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) { return Problem.DENIED; }
            if (code == FirebaseFirestoreException.Code.UNAUTHENTICATED) { return Problem.SIGN_IN_REQUIRED; }
        }
        return Problem.NETWORK;
    }
}
