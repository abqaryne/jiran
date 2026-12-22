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
import com.jiran.app.domain.rooms.VacantRoomCard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Firestore-backed implementation of {@link RoomsRepository} for E3.1/E3.2.
 *
 * <p>Query vs. client-side split (E3.2):
 * <ul>
 *   <li><b>Firestore queries:</b> active, unexpired {@code listings}, {@code rooms} where
 *       {@code status == 'vacant'} in {@code whereIn('listingId', ...)} batches, {@code areas},
 *       student {@code faculty}, and {@code users/{uid}/savedRooms}.</li>
 *   <li><b>Client-side filtering ({@code RoomFilter}):</b> budget range in sen, room type,
 *       area, {@code genderPref}, {@code amenities} (AND), and {@code maxTravelMinutes} (E3.3),
 *       because Firestore cannot combine all of these in a single query.</li>
 * </ul>
 */
public final class FirestoreRoomsRepository implements RoomsRepository {

    private static final int WHERE_IN_LIMIT = 10;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public FirestoreRoomsRepository() {
        this(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance());
    }

    public FirestoreRoomsRepository(FirebaseAuth auth, FirebaseFirestore db) {
        this.auth = auth;
        this.db = db;
    }

    @Override
    public void loadVacantRooms(Callback<Loaded> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            mainHandler.post(() -> callback.failure(Problem.AUTH));
            return;
        }
        String uid = user.getUid();

        Task<DocumentSnapshot> userTask = db.collection("users").document(uid).get();
        Task<QuerySnapshot> savedTask = db.collection("users").document(uid)
                .collection("savedRooms").get();
        Task<QuerySnapshot> areasTask = db.collection("areas").get();
        Task<QuerySnapshot> listingsTask = db.collection("listings")
                .whereEqualTo("status", "active").get();

        Tasks.whenAllComplete(userTask, savedTask, areasTask, listingsTask)
                .addOnSuccessListener(ignored -> {
                    if (!listingsTask.isSuccessful()) {
                        deliverError(callback, listingsTask.getException());
                        return;
                    }
                    String faculty = userTask.isSuccessful() && userTask.getResult() != null
                            ? userTask.getResult().getString("faculty")
                            : null;

                    Set<String> savedRoomIds = new HashSet<>();
                    if (savedTask.isSuccessful() && savedTask.getResult() != null) {
                        for (QueryDocumentSnapshot doc : savedTask.getResult()) {
                            savedRoomIds.add(doc.getId());
                        }
                    }

                    Map<String, String> areaNames = new HashMap<>();
                    if (areasTask.isSuccessful() && areasTask.getResult() != null) {
                        for (QueryDocumentSnapshot doc : areasTask.getResult()) {
                            String name = doc.getString("name");
                            if (name != null) {
                                areaNames.put(doc.getId(), name);
                            }
                        }
                    }

                    long nowMillis = System.currentTimeMillis();
                    Map<String, ListingMeta> activeListings = new HashMap<>();
                    for (QueryDocumentSnapshot doc : listingsTask.getResult()) {
                        Timestamp expiresAt = doc.getTimestamp("expiresAt");
                        if (expiresAt == null || expiresAt.toDate().getTime() <= nowMillis) {
                            continue;
                        }
                        ListingMeta meta = toListingMeta(doc, areaNames);
                        activeListings.put(meta.listingId, meta);
                    }

                    if (activeListings.isEmpty()) {
                        mainHandler.post(() -> callback.success(new Loaded(faculty, new ArrayList<>())));
                        return;
                    }

                    fetchVacantRooms(activeListings, savedRoomIds, faculty, callback);
                })
                .addOnFailureListener(error -> deliverError(callback, error));
    }

    private void fetchVacantRooms(
            Map<String, ListingMeta> activeListings,
            Set<String> savedRoomIds,
            String faculty,
            Callback<Loaded> callback) {
        List<String> listingIds = new ArrayList<>(activeListings.keySet());
        List<Task<QuerySnapshot>> roomTasks = new ArrayList<>();
        for (int i = 0; i < listingIds.size(); i += WHERE_IN_LIMIT) {
            List<String> chunk = listingIds.subList(i, Math.min(i + WHERE_IN_LIMIT, listingIds.size()));
            roomTasks.add(db.collection("rooms")
                    .whereEqualTo("status", "vacant")
                    .whereIn("listingId", chunk)
                    .get());
        }

        Tasks.whenAllSuccess(roomTasks)
                .addOnSuccessListener(results -> {
                    List<VacantRoomCard> cards = new ArrayList<>();
                    for (Object result : results) {
                        QuerySnapshot snapshot = (QuerySnapshot) result;
                        for (QueryDocumentSnapshot doc : snapshot) {
                            String listingId = doc.getString("listingId");
                            ListingMeta listing = listingId != null ? activeListings.get(listingId) : null;
                            if (listing == null) {
                                continue;
                            }
                            Long priceSen = doc.getLong("priceSen");
                            String type = doc.getString("type");
                            if (priceSen == null || type == null) {
                                continue;
                            }
                            String roomId = doc.getId();
                            Timestamp roomCreated = doc.getTimestamp("createdAt");
                            long listedAt = listing.createdAtMillis > 0L
                                    ? listing.createdAtMillis
                                    : (roomCreated != null ? roomCreated.toDate().getTime() : 0L);

                            cards.add(new VacantRoomCard(
                                    roomId,
                                    listingId,
                                    type,
                                    priceSen,
                                    listing.buildingName,
                                    listing.areaId,
                                    listing.areaName,
                                    listing.photoUrl,
                                    listing.isSample,
                                    listedAt,
                                    savedRoomIds.contains(roomId),
                                    listing.genderPref,
                                    listing.amenities,
                                    faculty,
                                    null,
                                    null));
                        }
                    }
                    List<VacantRoomCard> sorted = VacantRoomCard.sortNewestFirst(cards);
                    mainHandler.post(() -> callback.success(new Loaded(faculty, sorted)));
                })
                .addOnFailureListener(error -> deliverError(callback, error));
    }

    @Override
    public void saveRoom(String roomId, String listingId, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            mainHandler.post(() -> callback.failure(Problem.AUTH));
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("roomId", roomId);
        data.put("listingId", listingId);
        data.put("savedAt", FieldValue.serverTimestamp());
        db.collection("users").document(user.getUid())
                .collection("savedRooms").document(roomId)
                .set(data)
                .addOnSuccessListener(ignored -> mainHandler.post(() -> callback.success(null)))
                .addOnFailureListener(error -> deliverError(callback, error));
    }

    @Override
    public void unsaveRoom(String roomId, Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            mainHandler.post(() -> callback.failure(Problem.AUTH));
            return;
        }
        db.collection("users").document(user.getUid())
                .collection("savedRooms").document(roomId)
                .delete()
                .addOnSuccessListener(ignored -> mainHandler.post(() -> callback.success(null)))
                .addOnFailureListener(error -> deliverError(callback, error));
    }

    private ListingMeta toListingMeta(QueryDocumentSnapshot doc, Map<String, String> areaNames) {
        String listingId = doc.getId();
        String buildingName = nonEmpty(doc.getString("buildingName"), listingId);
        String areaId = nonEmpty(doc.getString("areaId"), "");
        String areaName = areaNames.containsKey(areaId) ? areaNames.get(areaId) : areaId;
        Boolean sampleFlag = doc.getBoolean("isSample");
        boolean isSample = sampleFlag != null && sampleFlag;
        Timestamp createdAt = doc.getTimestamp("createdAt");
        long createdAtMillis = createdAt != null ? createdAt.toDate().getTime() : 0L;
        String photoUrl = null;
        Object rawPhotos = doc.get("photoUrls");
        if (rawPhotos instanceof List<?>) {
            List<?> photos = (List<?>) rawPhotos;
            if (!photos.isEmpty() && photos.get(0) instanceof String) {
                photoUrl = (String) photos.get(0);
            }
        }
        String genderPref = nonEmpty(doc.getString("genderPref"), "any");
        List<String> amenities = new ArrayList<>();
        Object rawAmenities = doc.get("amenities");
        if (rawAmenities instanceof List<?>) {
            for (Object item : (List<?>) rawAmenities) {
                if (item instanceof String) {
                    amenities.add((String) item);
                }
            }
        }
        return new ListingMeta(listingId, buildingName, areaId, areaName, photoUrl, isSample,
                createdAtMillis, genderPref, amenities);
    }

    private static String nonEmpty(String value, String fallback) {
        return value != null && !value.trim().isEmpty() ? value : fallback;
    }

    private <T> void deliverError(Callback<T> callback, Exception error) {
        Problem problem = Problem.UNKNOWN;
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    || code == FirebaseFirestoreException.Code.UNAUTHENTICATED) {
                problem = Problem.AUTH;
            } else if (code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                problem = Problem.NETWORK;
            }
        }
        Problem finalProblem = problem;
        mainHandler.post(() -> callback.failure(finalProblem));
    }

    private static final class ListingMeta {
        final String listingId;
        final String buildingName;
        final String areaId;
        final String areaName;
        final String photoUrl;
        final boolean isSample;
        final long createdAtMillis;
        final String genderPref;
        final List<String> amenities;

        ListingMeta(String listingId, String buildingName, String areaId, String areaName,
                String photoUrl, boolean isSample, long createdAtMillis,
                String genderPref, List<String> amenities) {
            this.listingId = listingId;
            this.buildingName = buildingName;
            this.areaId = areaId;
            this.areaName = areaName;
            this.photoUrl = photoUrl;
            this.isSample = isSample;
            this.createdAtMillis = createdAtMillis;
            this.genderPref = genderPref;
            this.amenities = amenities;
        }
    }
}
