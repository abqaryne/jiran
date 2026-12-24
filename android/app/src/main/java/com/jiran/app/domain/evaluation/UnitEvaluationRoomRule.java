package com.jiran.app.domain.evaluation;

import com.jiran.app.domain.listing.RoomPriceRule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** E9.1 room prices reuse the Listing split while requiring a complete, unique member allocation. */
public final class UnitEvaluationRoomRule {
    private final RoomPriceRule priceRule;

    public UnitEvaluationRoomRule() {
        this(new RoomPriceRule());
    }

    public UnitEvaluationRoomRule(RoomPriceRule priceRule) {
        if (priceRule == null) {
            throw new IllegalArgumentException("Room price rule is required");
        }
        this.priceRule = priceRule;
    }

    public Map<String, Long> defaultSplit(long totalRentSen, List<Room> rooms) {
        if (rooms == null) {
            throw new IllegalArgumentException("Rooms are required");
        }
        List<RoomPriceRule.Room> splitRooms = new ArrayList<>();
        for (Room room : rooms) {
            if (room == null) {
                throw new IllegalArgumentException("Rooms must not contain null");
            }
            splitRooms.add(new RoomPriceRule.Room(room.id, room.type));
        }
        return priceRule.splitRoomPrices(totalRentSen, splitRooms).pricesSen;
    }

    /** Rejects incomplete rent allocations and assigning one member to multiple rooms. */
    public static void validate(long totalRentSen, List<Room> rooms) {
        if (totalRentSen < 0 || rooms == null) {
            throw new IllegalArgumentException("Rent and rooms are required");
        }
        long remainingSen = totalRentSen;
        Set<String> roomIds = new HashSet<>();
        Set<String> assignedUids = new HashSet<>();
        for (Room room : rooms) {
            if (room == null || !roomIds.add(room.id)) {
                throw new IllegalArgumentException("Rooms must be non-null with unique ids");
            }
            if (room.priceSen > remainingSen) {
                throw new IllegalArgumentException("Room prices must equal total rent");
            }
            remainingSen -= room.priceSen;
            if (room.assignedUid != null && !room.assignedUid.trim().isEmpty()) {
                if (!room.assignedUid.equals(room.assignedUid.trim()) || !assignedUids.add(room.assignedUid)) {
                    throw new IllegalArgumentException("A member may be assigned to only one room");
                }
            }
        }
        if (remainingSen != 0) {
            throw new IllegalArgumentException("Room prices must equal total rent");
        }
    }

    public static final class Room {
        public final String id;
        public final String type;
        public final long priceSen;
        public final String assignedUid;

        public Room(String id, String type, long priceSen, String assignedUid) {
            new RoomPriceRule.Room(id, type);
            if (id.contains("/") || priceSen < 0) {
                throw new IllegalArgumentException("Invalid evaluation room");
            }
            this.id = id;
            this.type = type;
            this.priceSen = priceSen;
            this.assignedUid = assignedUid;
        }
    }
}
