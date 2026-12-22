package com.jiran.app.data;

import android.os.Handler;
import android.os.Looper;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.jiran.app.domain.rooms.ReportReason;
import com.jiran.app.domain.rooms.RoomDetails;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * E4.1 on Firestore. Reads {@code rooms/{roomId}}, its public {@code listings/{listingId}}, the other Rooms of the
 * Listing, the Host's public initials, the Area name, the student's faculty and saved state. Never reads
 * {@code listings/{id}/private/location}: the exact Unit stays hidden before a Connection.
 */
public final class FirestoreRoomDetailsRepository implements RoomDetailsRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public void load(String roomId, Callback<RoomDetails> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            post(callback, Problem.AUTH);
            return;
        }
        db.collection("rooms").document(roomId).get()
                .addOnSuccessListener(room -> {
                    String listingId = room.exists() ? room.getString("listingId") : null;
                    if (listingId == null || listingId.isEmpty()) {
                        post(callback, Problem.GONE);
                        return;
                    }
                    loadListing(user.getUid(), room, listingId, callback);
                })
                .addOnFailureListener(error -> post(callback, problem(error, Problem.GONE)));
    }

    private void loadListing(String me, DocumentSnapshot room, String listingId, Callback<RoomDetails> callback) {
        db.collection("listings").document(listingId).get()
                .addOnSuccessListener(listing -> {
                    String status = listing.exists() ? listing.getString("status") : null;
                    if (status == null || "draft".equals(status)) {
                        post(callback, Problem.GONE);
                        return;
                    }
                    String ownerUid = text(listing.getString("ownerUid"));
                    String areaId = text(listing.getString("areaId"));
                    Task<QuerySnapshot> rooms = db.collection("rooms").whereEqualTo("listingId", listingId).get();
                    Task<DocumentSnapshot> host = ownerUid.isEmpty() ? Tasks.forResult(null)
                            : db.collection("users").document(ownerUid).get();
                    Task<DocumentSnapshot> viewer = db.collection("users").document(me).get();
                    Task<DocumentSnapshot> saved = db.collection("users").document(me)
                            .collection("savedRooms").document(room.getId()).get();
                    Task<DocumentSnapshot> area = areaId.isEmpty() ? Tasks.forResult(null)
                            : db.collection("areas").document(areaId).get();
                    Tasks.whenAllComplete(rooms, host, viewer, saved, area).addOnCompleteListener(done -> {
                        if (!rooms.isSuccessful()) {
                            post(callback, problem(rooms.getException(), Problem.UNKNOWN));
                            return;
                        }
                        RoomDetails.Builder b = new RoomDetails.Builder();
                        b.roomId = room.getId();
                        b.listingId = listingId;
                        b.hostUid = ownerUid;
                        b.roomType = text(room.getString("type"));
                        b.priceSen = number(room.getLong("priceSen"));
                        b.vacant = "vacant".equals(room.getString("status"));
                        b.buildingName = text(listing.getString("buildingName"));
                        b.buildingAddress = text(listing.getString("buildingAddress"));
                        b.photoUrls = strings(listing.get("photoUrls"));
                        b.amenities = strings(listing.get("amenities"));
                        b.genderPref = text(listing.getString("genderPref"));
                        b.depositSen = number(listing.getLong("depositSen"));
                        b.totalRentSen = number(listing.getLong("totalRentSen"));
                        b.isSample = Boolean.TRUE.equals(listing.getBoolean("isSample"));
                        Timestamp created = listing.getTimestamp("createdAt");
                        b.listedAtMillis = created == null ? 0L : created.toDate().getTime();
                        b.listingStatus = status;
                        b.viewerIsHost = me.equals(ownerUid);
                        b.hostInitials = field(host, "initials");
                        b.faculty = field(viewer, "faculty");
                        b.saved = saved.isSuccessful() && saved.getResult() != null && saved.getResult().exists();
                        String areaName = field(area, "name");
                        b.areaName = areaName.isEmpty() ? areaId : areaName;
                        List<RoomDetails.UnitRoom> unit = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : rooms.getResult()) {
                            unit.add(new RoomDetails.UnitRoom(doc.getId(), text(doc.getString("type")),
                                    number(doc.getLong("priceSen")), "vacant".equals(doc.getString("status"))));
                        }
                        b.unitRooms = unit;
                        RoomDetails details = b.build();
                        main.post(() -> callback.success(details));
                    });
                })
                .addOnFailureListener(error -> post(callback, problem(error, Problem.GONE)));
    }

    @Override public void setSaved(String roomId, String listingId, boolean saved, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            post(callback, Problem.AUTH);
            return;
        }
        com.google.firebase.firestore.DocumentReference ref = db.collection("users").document(user.getUid())
                .collection("savedRooms").document(roomId);
        Task<Void> write;
        if (saved) {
            Map<String, Object> data = new HashMap<>();
            data.put("roomId", roomId);
            data.put("listingId", listingId);
            data.put("savedAt", FieldValue.serverTimestamp());
            write = ref.set(data);
        } else {
            write = ref.delete();
        }
        write.addOnSuccessListener(ignored -> main.post(() -> callback.success(null)))
                .addOnFailureListener(error -> post(callback, problem(error, Problem.UNKNOWN)));
    }

    @Override public void reportListing(String listingId, ReportReason reason, String note, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            post(callback, Problem.AUTH);
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("reporterUid", user.getUid());
        data.put("targetType", "listing");
        data.put("targetId", listingId);
        data.put("reason", reason.stored);
        String clean = ReportReason.cleanNote(note);
        if (clean != null) { data.put("note", clean); }
        data.put("resolved", false);
        data.put("createdAt", FieldValue.serverTimestamp());
        // Rules deny overwriting an existing report, so a second report by the same student fails as ALREADY.
        db.collection("reports").document(listingId + "_" + user.getUid()).set(data)
                .addOnSuccessListener(ignored -> main.post(() -> callback.success(null)))
                .addOnFailureListener(error -> post(callback, problem(error, Problem.ALREADY)));
    }

    private static String field(Task<DocumentSnapshot> task, String name) {
        if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) { return ""; }
        return text(task.getResult().getString(name));
    }

    private static List<String> strings(Object raw) {
        List<String> values = new ArrayList<>();
        if (raw instanceof List<?>) {
            for (Object item : (List<?>) raw) {
                if (item instanceof String) { values.add((String) item); }
            }
        }
        return values;
    }

    private static String text(String value) { return value == null ? "" : value.trim(); }

    private static long number(Long value) { return value == null ? 0L : value; }

    /** PERMISSION_DENIED means {@code denied}: a draft or missing Listing on load, a repeated report on report. */
    static Problem problem(Exception error, Problem denied) {
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.UNAUTHENTICATED) { return Problem.AUTH; }
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) { return denied; }
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return Problem.NETWORK;
            }
        }
        return Problem.UNKNOWN;
    }

    private <T> void post(Callback<T> callback, Problem problem) { main.post(() -> callback.failure(problem)); }
}
