package com.jiran.app.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

/** Reads only what the Rules give the named occupant: their Room, the Listing, the exact Unit and the Host's name. */
public final class FirestoreMoveInRepository implements MoveInRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final WorkerHouseholdGateway householdGateway = new WorkerHouseholdGateway();

    @Override public void pending(RoomRepository.Callback<MoveIn> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.failure(RoomRepository.Problem.AUTH);
            return;
        }
        db.collection("rooms").whereEqualTo("occupiedByUid", user.getUid()).get(Source.SERVER)
                .addOnSuccessListener(rooms -> {
                    DocumentSnapshot mine = null;
                    for (DocumentSnapshot room : rooms) {
                        if (room.get("movedInAt") != null || !"occupied".equals(room.getString("status"))) { continue; }
                        if (mine == null || updated(room) > updated(mine)) { mine = room; }
                    }
                    if (mine == null) {
                        callback.success(null);
                    } else {
                        details(user.getUid(), mine, callback);
                    }
                }).addOnFailureListener(error -> callback.failure(problem(error)));
    }

    private void details(String me, DocumentSnapshot room, RoomRepository.Callback<MoveIn> callback) {
        DocumentReference parent = db.collection("listings").document(String.valueOf(room.getString("listingId")));
        Task<QuerySnapshot> rooms = db.collection("rooms").whereEqualTo("listingId", parent.getId()).get(Source.SERVER);
        Task<DocumentSnapshot> location = parent.collection("private").document("location").get(Source.SERVER);
        parent.get(Source.SERVER).addOnSuccessListener(listing -> {
            String host = listing.getString("ownerUid");
            if (host == null || host.isEmpty() || host.contains("/")) {
                callback.failure(RoomRepository.Problem.INVALID);
                return;
            }
            if (host.equals(me)) {
                // The Host's own Room needs no confirmation.
                callback.success(null);
                return;
            }
            Task<DocumentSnapshot> profile = db.collection("users").document(host).get();
            Task<DocumentSnapshot> contact = db.collection("users").document(host).collection("private")
                    .document("contact").get();
            Tasks.whenAllComplete(rooms, location, profile, contact).addOnSuccessListener(ignored -> {
                if (!rooms.isSuccessful()) {
                    callback.failure(problem(rooms.getException()));
                    return;
                }
                try {
                    RoomAllocation stored = RoomAllocation.fromFields(room.getId(), room.getData());
                    int occupied = 0;
                    for (DocumentSnapshot other : rooms.getResult()) {
                        if ("occupied".equals(other.getString("status"))) { occupied++; }
                    }
                    String name = text(contact, "firstName");
                    callback.success(new MoveIn(stored.id, stored.type, stored.priceSen,
                            listing.getString("buildingName"), text(location, "exactAddress"),
                            name == null ? text(profile, "initials") : name, occupied, rooms.getResult().size()));
                } catch (IllegalArgumentException | ClassCastException error) {
                    callback.failure(RoomRepository.Problem.INVALID);
                }
            });
        }).addOnFailureListener(error -> callback.failure(problem(error)));
    }

    @Override public void confirm(String roomId, RoomRepository.Callback<Void> callback) {
        if (auth.getCurrentUser() == null) {
            callback.failure(RoomRepository.Problem.AUTH);
            return;
        }
        // A transaction needs the server, so an offline tap fails instead of waiting in a queue.
        DocumentReference room = db.collection("rooms").document(roomId);
        db.runTransaction(tx -> {
            if (tx.get(room).get("movedInAt") == null) {
                tx.update(room, "movedInAt", FieldValue.serverTimestamp(), "updatedAt", FieldValue.serverTimestamp());
            }
            return null;
        }).addOnSuccessListener(ignored -> householdGateway.ensureHouseholdFromMoveIn(roomId,
                        new RoomRepository.Callback<String>() {
                            @Override
                            public void success(String householdId) {
                                callback.success(null);
                            }

                            @Override
                            public void failure(RoomRepository.Problem problem) {
                                // Move-in is already committed on rooms/{roomId}; do not surface a move-in failure.
                                callback.success(null);
                            }
                        }))
                .addOnFailureListener(error -> callback.failure(problem(error)));
    }

    private static String text(Task<DocumentSnapshot> task, String field) {
        Object value = task.isSuccessful() && task.getResult() != null ? task.getResult().get(field) : null;
        return value instanceof String && !((String) value).isEmpty() ? (String) value : null;
    }

    private static long updated(DocumentSnapshot room) {
        return room.getTimestamp("updatedAt") == null ? 0 : room.getTimestamp("updatedAt").toDate().getTime();
    }

    private static RoomRepository.Problem problem(Exception error) {
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) error).getCode()) {
                case UNAUTHENTICATED: return RoomRepository.Problem.AUTH;
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED: return RoomRepository.Problem.NETWORK;
                // The Host changed the Room, or the Connection ended, after this screen loaded.
                case PERMISSION_DENIED:
                case ABORTED: return RoomRepository.Problem.CONFLICT;
                default: break;
            }
        }
        return RoomRepository.Problem.INVALID;
    }
}
