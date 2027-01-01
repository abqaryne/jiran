package com.jiran.app.ui.gallery;

import android.os.Handler;
import android.os.Looper;
import com.jiran.app.data.RoomDetailsRepository;
import com.jiran.app.domain.rooms.ReportReason;
import com.jiran.app.domain.rooms.RoomDetails;
import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * E4.1 offline Room details: nine fictional Units and one closed Listing. No Firebase calls; resets when the preview opens.
 * "sample-closed-small" belongs to a closed fictional Listing; "sample-missing" is not listed.
 */
public final class SampleRoomDetailsRepository implements RoomDetailsRepository {
    public static final SampleRoomDetailsRepository INSTANCE = new SampleRoomDetailsRepository();
    private static final long DAY = 24L * 60L * 60L * 1000L;

    private final Set<String> saved = new HashSet<>();
    private final Set<String> reported = new HashSet<>();

    private SampleRoomDetailsRepository() { }

    /** Made when it is needed, so a unit test can read the sample Rooms. */
    private static Handler main() { return new Handler(Looper.getMainLooper()); }

    public void reset() {
        saved.clear();
        reported.clear();
    }

    @Override public void load(String roomId, Callback<RoomDetails> callback) {
        main().postDelayed(() -> {
            RoomDetails details = build(roomId);
            if (details == null) {
                callback.failure(Problem.GONE);
            } else {
                callback.success(details);
            }
        }, 400);
    }

    /** One fictional Unit: its Listing, place and Rooms. */
    private static final class Unit {
        final String listingId;
        final String building;
        final String address;
        final String areaId;
        final String area;
        final String gender;
        final int daysAgo;
        final int metres;
        final List<RoomDetails.UnitRoom> rooms;

        Unit(String listingId, String building, String address, String areaId, String area, String gender, int daysAgo,
                int metres, RoomDetails.UnitRoom... rooms) {
            this.listingId = listingId;
            this.building = building;
            this.address = address;
            this.areaId = areaId;
            this.area = area;
            this.gender = gender;
            this.daysAgo = daysAgo;
            this.metres = metres;
            this.rooms = Arrays.asList(rooms);
        }
    }

    private static RoomDetails.UnitRoom room(String id, String type, long priceSen, boolean vacant) {
        return new RoomDetails.UnitRoom(id, type, priceSen, vacant);
    }

    private static final List<Unit> UNITS = Arrays.asList(
            new Unit("sample-e41-listing", "Residensi Pantai", "8 Jalan Contoh Pantai, Kuala Lumpur",
                    "pantai_dalam", "Pantai Dalam", "female_only", 2, 4000,
                    room("sample-master", "master", 65000, false), room("sample-medium", "medium", 40000, true),
                    room("sample-small", "small", 45000, true)),
            new Unit("sample-kerinchi", "Kerinchi Heights", "3 Jalan Contoh Kerinchi, Kuala Lumpur",
                    "kerinchi", "Kerinchi", "any", 1, 2100,
                    room("sample-kerinchi-master", "master", 80000, true),
                    room("sample-kerinchi-medium", "medium", 60000, true)),
            new Unit("sample-bangsar", "Bangsar South Suites", "21 Jalan Contoh Selatan, Kuala Lumpur",
                    "bangsar_south", "Bangsar South", "any", 4, 2900,
                    room("sample-bangsar-master", "master", 95000, false),
                    room("sample-bangsar-small", "small", 55000, true)),
            new Unit("sample-s17", "Seksyen 17 House", "5 Jalan Contoh 17, Petaling Jaya",
                    "section_17_pj", "Section 17, PJ", "male_only", 6, 3400,
                    room("sample-s17-medium", "medium", 50000, true), room("sample-s17-small", "small", 38000, true)),
            new Unit("sample-anggerik", "Residensi Anggerik", "12 Jalan Contoh Pantai, Kuala Lumpur",
                    "pantai_dalam", "Pantai Dalam", "any", 7, 3700,
                    room("sample-anggerik-medium", "medium", 48000, true),
                    room("sample-anggerik-small", "small", 36000, true)),
            new Unit("sample-melati", "Pangsapuri Melati", "7 Jalan Contoh Kerinchi, Kuala Lumpur",
                    "kerinchi", "Kerinchi", "female_only", 8, 1800,
                    room("sample-melati-master", "master", 72000, true),
                    room("sample-melati-small", "small", 43000, false)),
            new Unit("sample-cempaka", "Cempaka Suites", "30 Jalan Contoh Selatan, Kuala Lumpur",
                    "bangsar_south", "Bangsar South", "any", 9, 2600,
                    room("sample-cempaka-master", "master", 90000, true),
                    room("sample-cempaka-small", "small", 52000, false)),
            new Unit("sample-kenanga", "Kenanga House", "14 Jalan Contoh 17, Petaling Jaya",
                    "section_17_pj", "Section 17, PJ", "any", 11, 3100,
                    room("sample-kenanga-master", "master", 62000, false),
                    room("sample-kenanga-medium", "medium", 47000, true)),
            new Unit("sample-dahlia", "Dahlia Court", "19 Jalan Contoh Pantai, Kuala Lumpur",
                    "pantai_dalam", "Pantai Dalam", "male_only", 13, 4300,
                    room("sample-dahlia-small", "small", 34000, true)),
            new Unit("sample-closed-listing", "Kerinchi Court", "1 Jalan Contoh Kerinchi, Kuala Lumpur",
                    "kerinchi", "Kerinchi", "female_only", 2, 2100, room("sample-closed-small", "small", 42000, true)));

    private static boolean closed(Unit unit) { return unit.listingId.startsWith("sample-closed"); }

    /** Straight sample distance to the faculty, used for every sample commute number. */
    static int metres(String listingId) {
        for (Unit unit : UNITS) {
            if (unit.listingId.equals(listingId)) { return unit.metres; }
        }
        return 4000;
    }

    /** The first Room of a Listing, for a sent request. */
    RoomDetails firstOf(String listingId) {
        for (Unit unit : UNITS) {
            if (unit.listingId.equals(listingId)) { return build(unit.rooms.get(0).roomId); }
        }
        return build("sample-small");
    }

    /** The same vacant Rooms as cards for the Rooms tab and Home, newest Listing first. */
    List<VacantRoomCard> vacantRooms() {
        List<VacantRoomCard> cards = new ArrayList<>();
        for (Unit unit : UNITS) {
            if (closed(unit)) { continue; }
            for (RoomDetails.UnitRoom room : unit.rooms) {
                if (!room.vacant) { continue; }
                cards.add(new VacantRoomCard(room.roomId, unit.listingId, room.type, room.priceSen, unit.building,
                        unit.areaId, unit.area, photo(unit, room), false, System.currentTimeMillis() - unit.daysAgo * DAY,
                        saved.contains(room.roomId), unit.gender, Arrays.asList("wifi", "aircon", "washing_machine"),
                        "FSKTM", SampleRoomCommuteGateway.walkingSeconds(unit.metres) / 60, unit.metres));
            }
        }
        cards.sort((a, b) -> Long.compare(b.listedAtMillis, a.listedAtMillis));
        return cards;
    }

    /** Each vacant Room has its own picture, so the list does not look the same everywhere. */
    private static String photo(Unit unit, RoomDetails.UnitRoom room) {
        int index = unit.rooms.indexOf(room);
        for (Unit earlier : UNITS.subList(0, UNITS.indexOf(unit))) { index += earlier.rooms.size(); }
        return SamplePhotos.name(index);
    }

    void save(String roomId, boolean value) {
        if (value) {
            saved.add(roomId);
        } else {
            saved.remove(roomId);
        }
    }

    private RoomDetails build(String roomId) {
        for (Unit unit : UNITS) {
            for (RoomDetails.UnitRoom room : unit.rooms) {
                if (room.roomId.equals(roomId)) { return build(unit, room); }
            }
        }
        return null;
    }

    private RoomDetails build(Unit unit, RoomDetails.UnitRoom room) {
        long total = 0;
        for (RoomDetails.UnitRoom each : unit.rooms) { total += each.priceSen; }
        RoomDetails.Builder b = new RoomDetails.Builder();
        b.roomId = room.roomId;
        b.listingId = unit.listingId;
        b.hostUid = "sample-host";
        b.hostInitials = "A.R.";
        b.roomType = room.type;
        b.priceSen = room.priceSen;
        b.vacant = room.vacant;
        b.buildingName = unit.building;
        b.buildingAddress = unit.address;
        b.areaName = unit.area;
        b.photoUrls = Arrays.asList(photo(unit, room), SamplePhotos.LIVING_ROOM);
        b.amenities = Arrays.asList("wifi", "aircon", "washing_machine");
        b.genderPref = unit.gender;
        b.depositSen = 90000;
        b.totalRentSen = total;
        b.isSample = false;
        b.listedAtMillis = System.currentTimeMillis() - unit.daysAgo * DAY;
        b.listingStatus = closed(unit) ? "closed" : "active";
        b.saved = saved.contains(room.roomId);
        b.faculty = "FSKTM";
        b.unitRooms = unit.rooms;
        return b.build();
    }

    @Override public void setSaved(String roomId, String listingId, boolean value, Callback<Void> callback) {
        main().postDelayed(() -> {
            save(roomId, value);
            callback.success(null);
        }, 200);
    }

    @Override public void reportListing(String listingId, ReportReason reason, String note, Callback<Void> callback) {
        main().postDelayed(() -> {
            if (!reported.add(listingId)) {
                callback.failure(Problem.ALREADY);
            } else {
                callback.success(null);
            }
        }, 400);
    }
}
