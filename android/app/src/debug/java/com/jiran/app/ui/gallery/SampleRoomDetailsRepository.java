package com.jiran.app.ui.gallery;

import android.os.Handler;
import android.os.Looper;
import com.jiran.app.data.RoomDetailsRepository;
import com.jiran.app.domain.rooms.ReportReason;
import com.jiran.app.domain.rooms.RoomDetails;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * E4.1 offline Room details: one fictional Unit with three Rooms. No Firebase calls; resets when the preview opens.
 * "sample-closed-small" belongs to a closed fictional Listing; "sample-missing" is not listed.
 */
public final class SampleRoomDetailsRepository implements RoomDetailsRepository {
    public static final SampleRoomDetailsRepository INSTANCE = new SampleRoomDetailsRepository();
    private static final long DAY = 24L * 60L * 60L * 1000L;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<String> saved = new HashSet<>();
    private final Set<String> reported = new HashSet<>();

    private SampleRoomDetailsRepository() { }

    public void reset() {
        saved.clear();
        reported.clear();
    }

    @Override public void load(String roomId, Callback<RoomDetails> callback) {
        main.postDelayed(() -> {
            RoomDetails details = build(roomId);
            if (details == null) {
                callback.failure(Problem.GONE);
            } else {
                callback.success(details);
            }
        }, 400);
    }

    private RoomDetails build(String roomId) {
        boolean closed = roomId.startsWith("sample-closed");
        List<RoomDetails.UnitRoom> unit = closed
                ? Arrays.asList(new RoomDetails.UnitRoom("sample-closed-small", "small", 42000, true))
                : Arrays.asList(new RoomDetails.UnitRoom("sample-master", "master", 65000, false),
                        new RoomDetails.UnitRoom("sample-medium", "medium", 40000, true),
                        new RoomDetails.UnitRoom("sample-small", "small", 45000, true));
        RoomDetails.UnitRoom room = null;
        for (RoomDetails.UnitRoom candidate : unit) {
            if (candidate.roomId.equals(roomId)) { room = candidate; }
        }
        if (room == null) { return null; }
        RoomDetails.Builder b = new RoomDetails.Builder();
        b.roomId = room.roomId;
        b.listingId = closed ? "sample-closed-listing" : "sample-e41-listing";
        b.hostUid = "sample-host";
        b.hostInitials = "A.R.";
        b.roomType = room.type;
        b.priceSen = room.priceSen;
        b.vacant = room.vacant;
        b.buildingName = closed ? "Fictional Kerinchi Court" : "Fictional Residensi Pantai";
        b.buildingAddress = closed ? "1 Jalan Contoh Kerinchi, Kuala Lumpur" : "8 Jalan Contoh Pantai, Kuala Lumpur";
        b.areaName = closed ? "Kerinchi" : "Pantai Dalam";
        b.photoUrls = new ArrayList<>();
        b.amenities = Arrays.asList("wifi", "aircon", "washing_machine");
        b.genderPref = "female_only";
        b.depositSen = 90000;
        b.totalRentSen = closed ? 42000 : 150000;
        b.isSample = true;
        b.listedAtMillis = System.currentTimeMillis() - 2 * DAY;
        b.listingStatus = closed ? "closed" : "active";
        b.saved = saved.contains(roomId);
        b.faculty = "FSKTM";
        b.unitRooms = unit;
        return b.build();
    }

    @Override public void setSaved(String roomId, String listingId, boolean value, Callback<Void> callback) {
        main.postDelayed(() -> {
            if (value) {
                saved.add(roomId);
            } else {
                saved.remove(roomId);
            }
            callback.success(null);
        }, 200);
    }

    @Override public void reportListing(String listingId, ReportReason reason, String note, Callback<Void> callback) {
        main.postDelayed(() -> {
            if (!reported.add(listingId)) {
                callback.failure(Problem.ALREADY);
            } else {
                callback.success(null);
            }
        }, 400);
    }
}
