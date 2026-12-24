package com.jiran.app.data;

import android.os.Handler;
import android.os.Looper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.jiran.app.domain.ai.AiReport;
import java.util.HashMap;
import java.util.Map;

/**
 * Writes one {@code aiReports} document. Firestore stores a write on the phone before it goes out and retries it until
 * the server answers, also after a restart, so without a connection the task simply does not finish. After
 * {@link #QUEUED_AFTER_MS} without an answer the student is told that the report waits on the phone.
 */
public final class FirestoreAiReportRepository implements AiReportRepository {
    static final long QUEUED_AFTER_MS = 5000;

    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public String account() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user != null && user.isEmailVerified() ? user.getUid() : null;
    }

    @Override public String newId() {
        return FirebaseFirestore.getInstance().collection("aiReports").document().getId();
    }

    @Override public void send(AiReport report, Callback callback) {
        submit(newId(), report, callback);
    }

    @Override public void submit(String id, AiReport report, Callback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || !user.isEmailVerified()) {
            callback.failed(Problem.SIGN_IN);
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("feature", report.feature.stored);
        if (report.outputId != null) { data.put("outputId", report.outputId); }
        data.put("reason", report.reason);
        data.put("createdAt", FieldValue.serverTimestamp());
        Runnable queued = callback::queued;
        main.postDelayed(queued, QUEUED_AFTER_MS);
        FirebaseFirestore.getInstance().collection("aiReports").document(id).set(data)
                .addOnSuccessListener(ignored -> {
                    main.removeCallbacks(queued);
                    callback.sent();
                })
                .addOnFailureListener(error -> {
                    main.removeCallbacks(queued);
                    callback.failed(Problem.FAILED);
                });
    }
}
