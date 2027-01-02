package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseApp;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.jiran.app.domain.auth.VerifiedHostPolicy;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitComparison;
import com.jiran.app.domain.unit.UnitEvaluation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

/**
 * E9.1 and E9.3 on Firestore. It shows the student's own Evaluations and the one their Group chose as its Target Unit,
 * which comes with the Group. Listings in a comparison stay until the app closes.
 */
public final class FirestoreUnitEvaluationRepository implements UnitEvaluationRepository {
    private final GroupRepository groups;
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    private final ComparisonStore store;
    /** Changed prices that do not make the whole rent yet. They are written once they add up, as the schema asks. */
    private final Map<String, UnitEvaluation> unsaved = new HashMap<>();
    private final Map<String, TargetUnit> listings = new HashMap<>();
    /** The account that {@link #unsaved} and {@link #listings} belong to. */
    private String owner = "";

    public FirestoreUnitEvaluationRepository(GroupRepository groups) {
        this.groups = groups;
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        store = new ComparisonStore(FirebaseApp.getInstance().getApplicationContext());
    }

    @Override public AreaSource areas() { return new FirestoreAreaSource(); }

    /** The signed-in UM student, or an empty text. Another account never sees what the last one left in memory. */
    private String uid() {
        FirebaseUser user = auth.getCurrentUser();
        String uid = user != null && VerifiedHostPolicy.permits(user.getUid(), user.getUid(), user.getEmail(),
                user.isEmailVerified()) ? user.getUid() : "";
        if (!uid.equals(owner)) {
            unsaved.clear();
            listings.clear();
            owner = uid;
        }
        return uid;
    }

    @Override public void load(Callback<Loaded> callback) {
        String uid = uid();
        if (uid.isEmpty()) {
            callback.failure(Problem.UNAVAILABLE);
            return;
        }
        group(uid, (people, shared) -> db.collection("unitEvaluations").whereEqualTo("createdByUid", uid).get(Source.SERVER)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || !uid.equals(uid())) {
                        callback.failure(Problem.NETWORK);
                        return;
                    }
                    callback.success(loaded(uid, people, shared, task.getResult().getDocuments()));
                }));
    }

    /** Without a Group, or while Groups are not available, an Evaluation is only the student's. */
    private void group(String uid, BiConsumer<List<Person>, UnitEvaluation> then) {
        List<Person> people = new ArrayList<>(Collections.singletonList(new Person(uid, "", "")));
        groups.load(new GroupRepository.Callback<GroupRepository.Loaded>() {
            @Override public void success(GroupRepository.Loaded data) {
                if (data.group != null) {
                    for (RentGroup.Member member : data.group.members) {
                        if (!member.person.uid.equals(uid)) { people.add(member.person); }
                    }
                }
                then.accept(people, EvaluationRules.shared(data.group));
            }
            @Override public void failure(GroupRepository.Problem problem) { then.accept(people, null); }
        });
    }

    private Loaded loaded(String uid, List<Person> people, UnitEvaluation shared, List<DocumentSnapshot> documents) {
        List<DocumentSnapshot> ordered = new ArrayList<>(documents);
        ordered.sort((a, b) -> time(a).compareTo(time(b)));
        List<UnitEvaluation> evaluations = new ArrayList<>();
        List<String> known = new ArrayList<>(listings.keySet());
        for (DocumentSnapshot document : ordered) {
            try {
                UnitEvaluation saved = UnitEvaluationData.from(document.getId(), document.getData());
                UnitEvaluation shown = unsaved.getOrDefault(saved.id, saved);
                evaluations.add(shown);
                known.add(saved.id);
            } catch (IllegalArgumentException broken) {
                // One broken document must not hide the others.
            }
        }
        if (shared != null) { known.add(shared.id); }
        List<String> comparison = store.read(uid);
        comparison.retainAll(known);
        List<TargetUnit> compared = new ArrayList<>();
        for (String id : comparison) {
            if (listings.containsKey(id)) { compared.add(listings.get(id)); }
        }
        return new Loaded(uid, people, evaluations, shared, Collections.emptyMap(), comparison, compared);
    }

    private static Timestamp time(DocumentSnapshot document) {
        Object value = document.get("createdAt");
        return value instanceof Timestamp ? (Timestamp) value : new Timestamp(0, 0);
    }

    @Override public void create(UnitEvaluation unit, Callback<String> callback) {
        String uid = uid();
        if (uid.isEmpty()) {
            callback.failure(Problem.UNAVAILABLE);
            return;
        }
        DocumentReference target = db.collection("unitEvaluations").document();
        db.collection("areas").document(unit.areaId).get(Source.SERVER).continueWithTask(area -> {
            DocumentSnapshot found = area.getResult();
            Map<String, Object> data = UnitEvaluationData.create(target.getId(), uid, unit,
                    AreaOption.fromDocument(found.getId(), found.getData()));
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("expiresAt", new Timestamp(new Date(System.currentTimeMillis()
                    + TimeUnit.DAYS.toMillis(UnitEvaluationData.KEEP_DAYS))));
            return target.set(data);
        }).addOnCompleteListener(task -> {
            if (!task.isSuccessful() || !uid.equals(uid())) {
                callback.failure(Problem.NETWORK);
                return;
            }
            // A new Evaluation joins the comparison while there is room. It is saved, so a failure here changes nothing.
            compare(target.getId(), null, true, new Callback<Loaded>() {
                @Override public void success(Loaded ignored) { callback.success(target.getId()); }
                @Override public void failure(Problem ignored) { callback.success(target.getId()); }
            });
        });
    }

    @Override public void save(UnitEvaluation unit, Callback<Loaded> callback) {
        String uid = uid();
        if (uid.isEmpty()) {
            callback.failure(Problem.UNAVAILABLE);
            return;
        }
        if (!EvaluationRules.addsUp(unit)) {
            unsaved.put(unit.id, unit);
            load(callback);
            return;
        }
        List<Map<String, Object>> rooms = UnitEvaluationData.rooms(unit);
        DocumentReference target = db.collection("unitEvaluations").document(unit.id);
        // A transaction fails without a connection, where a plain update would wait without an answer.
        Task<Void> write = db.runTransaction(transaction -> {
            transaction.get(target);
            transaction.update(target, "rooms", rooms);
            return null;
        });
        write.addOnCompleteListener(task -> {
            if (!task.isSuccessful() || !uid.equals(uid())) {
                callback.failure(Problem.NETWORK);
                return;
            }
            unsaved.remove(unit.id);
            load(callback);
        });
    }

    @Override public void compare(String id, TargetUnit listing, boolean add, Callback<Loaded> callback) {
        load(new Callback<Loaded>() {
            @Override public void success(Loaded data) {
                List<String> ids = new ArrayList<>(data.comparison);
                if (!add) {
                    ids.remove(id);
                    listings.remove(id);
                } else if (!ids.contains(id) && ids.size() < UnitComparison.MAX_UNITS) {
                    ids.add(id);
                    if (listing != null) { listings.put(id, listing); }
                }
                store.write(data.myUid, ids);
                load(callback);
            }
            @Override public void failure(Problem problem) { callback.failure(problem); }
        });
    }

    @Override public void commute(String evaluationId, Callback<CommuteSummary> callback) {
        new CommuteApi().evaluationOptions(evaluationId, new WorkerApi.Callback<CommuteSummary>() {
            @Override public void success(CommuteSummary value) { callback.success(value); }
            @Override public void failure(WorkerApi.Problem problem) { callback.failure(Problem.UNAVAILABLE); }
        });
    }
}
