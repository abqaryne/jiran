package com.jiran.app.ui.unit;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.jiran.app.data.Chore;
import com.jiran.app.data.ChoreStore;
import com.jiran.app.data.Household;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Never render a cached roster after membership has changed. */
public class ChoresViewModel extends ViewModel {
    enum State { LOADING, ERROR, READY }
    final MutableLiveData<State> state = new MutableLiveData<>(State.LOADING);
    final String uid;
    private ListenerRegistration roster;
    private ListenerRegistration rows;
    private ChoreStore store;
    Household home;
    List<Chore> chores;
    boolean saving;
    final Map<String, String> initials = new HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::fail;

    public ChoresViewModel() {
        this(FirebaseAuth.getInstance().getUid());
    }

    ChoresViewModel(String uid) {
        this.uid = uid;
    }

    boolean signedIn() {
        return uid != null && uid.equals(FirebaseAuth.getInstance().getUid());
    }

    void add(String task, String frequency, List<String> order, LocalDate due) {
        save(store.add(task, frequency, order, due));
    }

    void complete(Chore chore) {
        save(store.complete(chore));
    }

    void start(String id) {
        stop();
        state.setValue(State.LOADING);
        handler.postDelayed(timeout, 15000);
        store = new ChoreStore(id, uid);
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        roster = db.collection("households").document(id).addSnapshotListener(
                MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if (error != null || snapshot == null) {
                        fail();
                        return;
                    }
                    if (snapshot.getMetadata().isFromCache()) {
                        return;
                    }
                    try {
                        home = snapshot.toObject(Household.class);
                    } catch (RuntimeException invalid) {
                        fail();
                        return;
                    }
                    if (home == null || home.memberUids == null || !home.memberUids.contains(uid)) {
                        fail();
                        return;
                    }
                    for (String member : home.memberUids) {
                        if (!initials.containsKey(member)) {
                            initials.put(member, "");
                            db.collection("users").document(member).get().addOnSuccessListener(profile -> {
                                String name = profile.get("initials") instanceof String value ? value : null;
                                if (name != null && !name.trim().isEmpty() && home != null
                                        && home.memberUids.contains(member)) {
                                    initials.put(member, name.trim());
                                    if (chores != null) {
                                        state.setValue(State.READY);
                                    }
                                }
                            });
                        }
                    }
                    if (rows != null) {
                        if (chores != null) {
                            state.setValue(State.READY);
                        }
                        return;
                    }
                    rows = db.collection("chores").whereEqualTo("householdId", id)
                            .addSnapshotListener(MetadataChanges.INCLUDE, (data, e) -> {
                                if (e != null || data == null) {
                                    fail();
                                    return;
                                }
                                if (data.getMetadata().isFromCache() || data.getMetadata().hasPendingWrites()) {
                                    return;
                                }
                                handler.removeCallbacks(timeout);
                                try {
                                    chores = data.toObjects(Chore.class);
                                    for (Chore chore : chores) {
                                        ChoreStore.schedule(chore);
                                    }
                                } catch (RuntimeException invalid) {
                                    fail();
                                    return;
                                }
                                chores.sort(Comparator.comparing(Chore::displayDate));
                                state.setValue(State.READY);
                            });
                });
    }

    private void save(Task<Void> task) {
        saving = true;
        state.setValue(State.READY);
        task.addOnCompleteListener(result -> {
            saving = false;
            if (!result.isSuccessful()) {
                fail();
            } else if (chores != null) {
                state.setValue(State.READY);
            }
        });
    }

    void fail() {
        stop();
        state.setValue(State.ERROR);
    }

    void stop() {
        if (roster != null) {
            roster.remove();
            roster = null;
        }
        if (rows != null) {
            rows.remove();
            rows = null;
        }
        initials.clear();
        handler.removeCallbacks(timeout);
        home = null;
        chores = null;
    }

    @Override protected void onCleared() {
        stop();
    }
}
