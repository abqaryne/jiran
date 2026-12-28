package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;
import com.jiran.app.domain.auth.VerifiedHostPolicy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Atomic solo claim and member-scoped persistence. No cached private reads are returned. */
public final class FirestoreHouseholdRepository implements HouseholdRepository {
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    private final String uid;

    public FirestoreHouseholdRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    public FirestoreHouseholdRepository(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
        FirebaseUser user = auth.getCurrentUser();
        uid = user == null ? "" : user.getUid();
    }

    private void session() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || !VerifiedHostPolicy.permits(uid, user.getUid(), user.getEmail(), user.isEmailVerified())) {
            throw new SecurityException("Verified UM session required");
        }
    }

    private DocumentReference ref(String collection, String id) {
        session();
        HouseholdData.id(id);
        return db.collection(collection).document(id);
    }

    private <T> Task<T> guarded(Task<T> task) {
        return task.continueWith(result -> {
            session();
            if (!result.isSuccessful()) {
                throw result.getException();
            }
            return result.getResult();
        });
    }

    @Override public Task<String> createStandalone(String name, String areaId) {
        try {
            session();
            DocumentReference household = db.collection("households").document();
            Map<String, Object> data = HouseholdData.standalone(household.getId(), uid, name, areaId);
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("updatedAt", FieldValue.serverTimestamp());
            Map<String, Object> membership = new HashMap<>();
            membership.put("householdId", household.getId());
            membership.put("updatedAt", FieldValue.serverTimestamp());
            WriteBatch batch = db.batch();
            batch.set(household, data);
            batch.set(db.document("users/" + uid + "/private/membership"), membership);
            return guarded(batch.commit().continueWithTask(done -> done.isSuccessful()
                    ? Tasks.forResult(household.getId()) : Tasks.forException(done.getException())));
        } catch (RuntimeException error) {
            return Tasks.forException(error);
        }
    }

    @Override public Task<Void> setArea(String householdId, String areaId) {
        HouseholdData.id(areaId);
        return guarded(ref("households", householdId).update("areaId", areaId,
                "updatedAt", FieldValue.serverTimestamp()));
    }

    @Override public Task<Household> load(String householdId) {
        return guarded(ref("households", householdId).get(Source.SERVER).continueWith(done -> {
            if (!done.isSuccessful()) {
                throw done.getException();
            }
            return done.getResult().toObject(Household.class);
        }));
    }

    @Override public Task<Void> close(String householdId) {
        return guarded(ref("households", householdId).update("status", "closed",
                "closedAt", FieldValue.serverTimestamp(), "updatedAt", FieldValue.serverTimestamp()));
    }

    @Override public Task<List<Expense>> expenses(String householdId) {
        session();
        HouseholdData.id(householdId);
        return guarded(db.collection("expenses").whereEqualTo("householdId", householdId).get(Source.SERVER)
                .continueWith(done -> {
                    if (!done.isSuccessful()) {
                        throw done.getException();
                    }
                    return done.getResult().toObjects(Expense.class);
                }));
    }

    @Override public Task<List<Chore>> chores(String householdId) {
        session();
        HouseholdData.id(householdId);
        return guarded(db.collection("chores").whereEqualTo("householdId", householdId).get(Source.SERVER)
                .continueWith(done -> {
                    if (!done.isSuccessful()) {
                        throw done.getException();
                    }
                    return done.getResult().toObjects(Chore.class);
                }));
    }

    private Task<Void> write(String collection, String id, Map<String, Object> data, boolean create) {
        DocumentReference document = ref(collection, id);
        if (create) {
            data.put("createdAt", FieldValue.serverTimestamp());
        }
        if ("chores".equals(collection)) {
            data.put("updatedAt", FieldValue.serverTimestamp());
        }
        // Rules reject an overwrite because createdAt must remain immutable on update.
        if (create) {
            return guarded(document.set(data));
        }
        return guarded(document.update(data));
    }

    @Override public Task<Void> createExpense(Expense value) {
        return write("expenses", value.expenseId, HouseholdData.expense(value), true);
    }

    @Override public Task<Void> updateExpense(Expense value) {
        return write("expenses", value.expenseId, HouseholdData.expense(value), false);
    }

    @Override public Task<Void> deleteExpense(String id) {
        return guarded(ref("expenses", id).delete());
    }

    @Override public Task<Void> createChore(Chore value) {
        return write("chores", value.choreId, HouseholdData.chore(value), true);
    }

    @Override public Task<Void> updateChore(Chore value) {
        return write("chores", value.choreId, HouseholdData.chore(value), false);
    }

    @Override public Task<Void> deleteChore(String id) {
        return guarded(ref("chores", id).delete());
    }

    @Override public Task<DocumentSnapshot> ownBalanceHistory(String householdId) {
        return guarded(ref("households", householdId).collection("balanceHistory").document(uid).get(Source.SERVER));
    }
}
