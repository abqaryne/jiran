package com.jiran.app.ui.unit;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.jiran.app.data.AreaOption;
import com.jiran.app.data.AreaSource;
import com.jiran.app.data.Expense;
import com.jiran.app.data.FirestoreAreaSource;
import com.jiran.app.data.FirestoreHouseholdRepository;
import com.jiran.app.data.Household;
import com.jiran.app.data.HouseholdRepository;
import com.jiran.app.data.RoomAllocation;
import com.jiran.app.data.RoomRepository;
import com.jiran.app.data.WorkerHouseholdGateway;
import java.util.ArrayList;
import java.util.List;

/** Firestore-backed {@link UnitDataSource} delegating Household/Expense operations to E7.2's repository. */
public final class FirestoreUnitDataSource implements UnitDataSource {
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final HouseholdRepository repository;
    private final WorkerHouseholdGateway householdGateway = new WorkerHouseholdGateway();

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
    public void loadAreas(Callback<List<AreaOption>> callback) {
        new FirestoreAreaSource().load(new AreaSource.Callback() {
            @Override
            public void onLoaded(List<AreaOption> areas) {
                callback.onSuccess(areas);
            }

            @Override
            public void onError(AreaSource.Problem problem) {
                callback.onError(problem == AreaSource.Problem.SIGN_IN_REQUIRED
                        ? new SecurityException("Sign in required") : new IllegalStateException(problem.name()));
            }
        });
    }

    @Override
    public void setArea(String householdId, String areaId, Callback<Void> callback) {
        repository.setArea(householdId, areaId)
                .addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void redeemInviteCode(String inviteCode, Callback<String> callback) {
        householdGateway.joinByInviteCode(inviteCode, callback);
    }

    @Override
    public void leaveHousehold(String householdId, String chosenHostUid, Callback<Void> callback) {
        householdGateway.leaveHousehold(householdId, chosenHostUid, callback);
    }

    @Override
    public void renewInviteCode(String householdId, Callback<String> callback) {
        householdGateway.renewInviteCode(householdId, callback);
    }

    @Override
    public void loadListingRooms(String listingId, Callback<List<RoomAllocation>> callback) {
        if (listingId == null || listingId.trim().isEmpty()) {
            callback.onSuccess(java.util.Collections.emptyList());
            return;
        }
        db.collection("rooms").whereEqualTo("listingId", listingId).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    List<RoomAllocation> rooms = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot) {
                            try {
                                rooms.add(RoomAllocation.fromFields(doc.getId(), doc.getData()));
                            } catch (IllegalArgumentException ignored) {
                                // Skip malformed room documents.
                            }
                        }
                    }
                    callback.onSuccess(rooms);
                })
                .addOnFailureListener(error -> callback.onSuccess(java.util.Collections.emptyList()));
    }

    @Override
    public void recoverConfirmedMoveIn(Callback<String> callback) {
        String uid = currentUid();
        if (uid.isEmpty()) {
            callback.onSuccess(null);
            return;
        }
        db.collection("rooms").whereEqualTo("occupiedByUid", uid).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    if (snapshot == null) {
                        callback.onSuccess(null);
                        return;
                    }
                    String roomId = null;
                    for (DocumentSnapshot doc : snapshot) {
                        if (doc.get("movedInAt") != null && "occupied".equals(doc.getString("status"))) {
                            roomId = doc.getId();
                            break;
                        }
                    }
                    if (roomId == null) {
                        callback.onSuccess(null);
                        return;
                    }
                    householdGateway.ensureHouseholdFromMoveIn(roomId, new RoomRepository.Callback<String>() {
                        @Override
                        public void success(String householdId) {
                            callback.onSuccess(householdId);
                        }

                        @Override
                        public void failure(RoomRepository.Problem problem) {
                            callback.onSuccess(null);
                        }
                    });
                })
                .addOnFailureListener(error -> callback.onSuccess(null));
    }
}
