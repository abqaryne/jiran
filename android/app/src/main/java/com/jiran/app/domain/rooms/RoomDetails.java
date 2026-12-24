package com.jiran.app.domain.rooms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * E4.1 (FR2.2): one Room with its Listing, as a student sees it before a Connection.
 * Holds only public fields: the Building's street address, never the exact Unit (block, floor, door),
 * and the Host's initials, never a name, photo or phone (PRD section 5 stage table).
 */
public final class RoomDetails {
    public final String roomId;
    public final String listingId;
    public final String hostUid;
    public final String hostInitials;
    public final String roomType;
    public final long priceSen;
    public final boolean vacant;
    public final String buildingName;
    public final String buildingAddress;
    public final String areaName;
    public final List<String> photoUrls;
    public final List<String> amenities;
    public final String genderPref;
    public final long depositSen;
    public final long totalRentSen;
    public final boolean isSample;
    public final long listedAtMillis;
    /** Listing status: active, closed or expired (drafts never reach a student). */
    public final String listingStatus;
    public final boolean saved;
    public final boolean viewerIsHost;
    /** The student's faculty for the commute heading, or empty when not set. */
    public final String faculty;
    /** Every Room of the Unit, the viewed one included, in {@link #unitRows()} order. */
    public final List<UnitRoom> unitRooms;

    public RoomDetails(Builder b) {
        roomId = b.roomId;
        listingId = b.listingId;
        hostUid = b.hostUid;
        hostInitials = b.hostInitials == null ? "" : b.hostInitials;
        roomType = b.roomType;
        priceSen = b.priceSen;
        vacant = b.vacant;
        buildingName = b.buildingName;
        buildingAddress = b.buildingAddress == null ? "" : b.buildingAddress;
        areaName = b.areaName == null ? "" : b.areaName;
        photoUrls = Collections.unmodifiableList(new ArrayList<>(b.photoUrls));
        amenities = Collections.unmodifiableList(new ArrayList<>(b.amenities));
        genderPref = b.genderPref == null ? "any" : b.genderPref;
        depositSen = b.depositSen;
        totalRentSen = b.totalRentSen;
        isSample = b.isSample;
        listedAtMillis = b.listedAtMillis;
        listingStatus = b.listingStatus == null ? "" : b.listingStatus;
        saved = b.saved;
        viewerIsHost = b.viewerIsHost;
        faculty = b.faculty == null ? "" : b.faculty;
        unitRooms = Collections.unmodifiableList(new ArrayList<>(b.unitRooms));
    }

    public boolean listingActive() { return "active".equals(listingStatus); }

    /** A student may send a request only to an active Listing with this Room vacant, and never to their own. */
    public boolean canRequest() { return listingActive() && vacant && !viewerIsHost; }

    /** The Host does not report their own Listing. */
    public boolean canReport() { return !viewerIsHost; }

    /** The same copy with another saved state. */
    public RoomDetails withSaved(boolean value) {
        Builder b = toBuilder();
        b.saved = value;
        return new RoomDetails(b);
    }

    /**
     * Rows for "Rooms in this unit": master, medium, small, then by price. The viewed Room is marked;
     * another vacant Room opens its own details; an occupied Room opens nothing (Ary, 11 Nov 2026).
     */
    public List<UnitRow> unitRows() {
        List<UnitRoom> sorted = new ArrayList<>(unitRooms);
        Collections.sort(sorted, Comparator.comparingInt((UnitRoom room) -> typeOrder(room.type))
                .thenComparingLong(room -> room.priceSen).thenComparing(room -> room.roomId));
        List<UnitRow> rows = new ArrayList<>();
        for (UnitRoom room : sorted) {
            boolean current = room.roomId.equals(roomId);
            rows.add(new UnitRow(room, current, !current && room.vacant));
        }
        return rows;
    }

    static int typeOrder(String type) {
        if ("master".equals(type)) { return 0; }
        if ("medium".equals(type)) { return 1; }
        if ("small".equals(type)) { return 2; }
        return 3;
    }

    public Builder toBuilder() {
        Builder b = new Builder();
        b.roomId = roomId;
        b.listingId = listingId;
        b.hostUid = hostUid;
        b.hostInitials = hostInitials;
        b.roomType = roomType;
        b.priceSen = priceSen;
        b.vacant = vacant;
        b.buildingName = buildingName;
        b.buildingAddress = buildingAddress;
        b.areaName = areaName;
        b.photoUrls = new ArrayList<>(photoUrls);
        b.amenities = new ArrayList<>(amenities);
        b.genderPref = genderPref;
        b.depositSen = depositSen;
        b.totalRentSen = totalRentSen;
        b.isSample = isSample;
        b.listedAtMillis = listedAtMillis;
        b.listingStatus = listingStatus;
        b.saved = saved;
        b.viewerIsHost = viewerIsHost;
        b.faculty = faculty;
        b.unitRooms = new ArrayList<>(unitRooms);
        return b;
    }

    /** One Room of the Unit as stored in {@code rooms}. */
    public static final class UnitRoom {
        public final String roomId;
        public final String type;
        public final long priceSen;
        public final boolean vacant;

        public UnitRoom(String roomId, String type, long priceSen, boolean vacant) {
            this.roomId = roomId;
            this.type = type;
            this.priceSen = priceSen;
            this.vacant = vacant;
        }
    }

    /** A row of "Rooms in this unit". */
    public static final class UnitRow {
        public final UnitRoom room;
        public final boolean current;
        public final boolean opensDetails;

        UnitRow(UnitRoom room, boolean current, boolean opensDetails) {
            this.room = room;
            this.current = current;
            this.opensDetails = opensDetails;
        }
    }

    /** Mutable fields for building a {@link RoomDetails}. */
    public static final class Builder {
        public String roomId = "";
        public String listingId = "";
        public String hostUid = "";
        public String hostInitials = "";
        public String roomType = "";
        public long priceSen;
        public boolean vacant;
        public String buildingName = "";
        public String buildingAddress = "";
        public String areaName = "";
        public List<String> photoUrls = new ArrayList<>();
        public List<String> amenities = new ArrayList<>();
        public String genderPref = "any";
        public long depositSen;
        public long totalRentSen;
        public boolean isSample;
        public long listedAtMillis;
        public String listingStatus = "";
        public boolean saved;
        public boolean viewerIsHost;
        public String faculty = "";
        public List<UnitRoom> unitRooms = new ArrayList<>();

        public RoomDetails build() { return new RoomDetails(this); }
    }
}
