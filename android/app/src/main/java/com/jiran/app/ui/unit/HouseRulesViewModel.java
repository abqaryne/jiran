package com.jiran.app.ui.unit;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.jiran.app.data.HouseRuleWriter;
import com.jiran.app.domain.household.HouseRules;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HouseRulesViewModel extends ViewModel {
    final MutableLiveData<Boolean> changes = new MutableLiveData<>();
    final Map<String, String> initials = new HashMap<>();
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    private ListenerRegistration subscription;
    private final FirebaseAuth.AuthStateListener account = current -> {
        if (!java.util.Objects.equals(current.getUid(), this.uid)) {
            fail();
        }
    };
    private String home;
    String uid;
    List<String> members;
    HouseRules snapshot;
    int selected;
    boolean active;
    boolean error;
    boolean saving;
    int writeError;

    public HouseRulesViewModel() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    HouseRulesViewModel(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    void watch(String id) {
        stop();
        home = id;
        uid = auth.getUid();
        error = false;
        changes.setValue(true);
        if (uid == null || home == null || !home.matches("[A-Za-z0-9_-]{1,128}")) {
            fail();
            return;
        }
        auth.addAuthStateListener(account);
        timer.postDelayed(this::fail, 15000);
        subscription = db.collection("households").document(home)
                .addSnapshotListener(MetadataChanges.INCLUDE, (doc, failure) -> {
                    if (failure != null || doc == null) {
                        fail();
                    } else if (!doc.getMetadata().isFromCache() && !doc.getMetadata().hasPendingWrites()) {
                        timer.removeCallbacksAndMessages(null);
                        try {
                            update(doc);
                        } catch (RuntimeException invalid) {
                            fail();
                        }
                    }
                });
    }

    @SuppressWarnings("unchecked")
    private void update(DocumentSnapshot doc) {
        members = (List<String>) doc.get("memberUids");
        if (members == null || !members.contains(uid)) {
            fail();
            return;
        }
        active = "active".equals(doc.getString("status"));
        snapshot = new HouseRules(members, (List<Map<String, Object>>) doc.get("rules"));
        selected = Math.max(0, Math.min(selected, snapshot.rules.size() - 1));
        initials.keySet().retainAll(members);
        for (String member : members) {
            if (member.equals(uid) || initials.containsKey(member)) {
                continue;
            }
            initials.put(member, "");
            db.collection("users").document(member).get().addOnSuccessListener(profile -> {
                Object value = profile.get("initials");
                if (initials.containsKey(member) && value instanceof String name && !name.trim().isEmpty()) {
                    initials.put(member, name.trim());
                    changes.setValue(true);
                }
            });
        }
        changes.setValue(true);
    }

    void write(String action, int index, String previous, String text) {
        FirebaseUser user = auth.getCurrentUser();
        if (saving || snapshot == null || !active || user == null || !user.getUid().equals(uid)) {
            return;
        }
        saving = true;
        changes.setValue(true);
        HouseRuleWriter.send(user, home, action, index, previous, text).addOnCompleteListener(result -> {
            saving = false;
            int status = result.isSuccessful() ? result.getResult() : 503;
            writeError = status == 200 ? 0 : status;
            changes.setValue(true);
        });
    }

    private void fail() {
        stop();
        error = true;
        changes.setValue(true);
    }

    void stop() {
        auth.removeAuthStateListener(account);
        timer.removeCallbacksAndMessages(null);
        if (subscription != null) {
            subscription.remove();
            subscription = null;
        }
        snapshot = null;
        members = null;
        initials.clear();
    }

    @Override protected void onCleared() {
        stop();
    }
}
