package com.jiran.app.ui.unit;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.jiran.app.data.Expense;
import com.jiran.app.data.FirestoreHouseholdRepository;
import com.jiran.app.data.Household;
import com.jiran.app.data.HouseholdRepository;
import java.util.List;

/** Firestore-backed {@link UnitDataSource} delegating Household/Expense operations to E7.2's repository. */
public final class FirestoreUnitDataSource implements UnitDataSource {
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final HouseholdRepository repository;

    public FirestoreUnitDataSource() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    public FirestoreUnitDataSource(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
        this.repository = new FirestoreHouseholdRepository(db, auth);
    }

    @Override
    public String currentUid() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? "" : user.getUid();
    }

    @Override
    public void loadMembership(Callback<String> callback) {
        String uid = currentUid();
        if (uid.isEmpty()) {
            callback.onError(new SecurityException("Sign in required"));
            return;
        }
        db.document("users/" + uid + "/private/membership")
                .get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    String householdId = snapshot != null && snapshot.exists()
                            ? snapshot.getString("householdId") : null;
                    callback.onSuccess(householdId != null && !householdId.trim().isEmpty() ? householdId : null);
                })
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void loadHousehold(String householdId, Callback<Household> callback) {
        repository.load(householdId)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void loadExpenses(String householdId, Callback<List<Expense>> callback) {
        repository.expenses(householdId)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void createStandalone(String name, Callback<String> callback) {
        repository.createStandalone(name, null)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void createExpense(Expense expense, Callback<Void> callback) {
        repository.createExpense(expense)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void updateExpense(Expense expense, Callback<Void> callback) {
        repository.updateExpense(expense)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void deleteExpense(String expenseId, Callback<Void> callback) {
        repository.deleteExpense(expenseId)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void closeHousehold(String householdId, Callback<Void> callback) {
        repository.close(householdId)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void redeemInviteCode(String inviteCode, Callback<String> callback) {
        // Server-side Worker endpoint (backend/worker/household-lifecycle.js) enforces
        // atomic membership and 7-day expiry; client code queries are denied by Rules.
        callback.onError(new UnsupportedOperationException(
                "Invite code redemption requires the deployed Worker endpoint (E7.2 Row 2)."));
    }
}
