package com.jiran.app.domain.unit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** E9.1 (FR2.3): a private evaluation of any Unit. Immutable; the fields follow {@code unitEvaluations} in schema.md. */
public final class UnitEvaluation {
    public static final class Room {
        /** "master", "medium" or "small". */
        public final String type;
        public final long priceSen;
        /** The member who picked this room, or null. One room holds one member. */
        public final String assignedUid;

        public Room(String type, long priceSen, String assignedUid) {
            this.type = type;
            this.priceSen = priceSen;
            this.assignedUid = assignedUid;
        }
    }

    /** Empty until the Evaluation is saved. */
    public final String id;
    public final String buildingName;
    public final String areaId;
    public final long rentSen;
    /** Null when the student left the deposit empty. */
    public final Long depositSen;
    public final List<Room> rooms;

    public UnitEvaluation(String id, String buildingName, String areaId, long rentSen, Long depositSen,
            List<Room> rooms) {
        if (rentSen <= 0 || rooms.isEmpty() || (depositSen != null && depositSen < 0)) {
            throw new IllegalArgumentException("An Evaluation needs rent and at least one room");
        }
        this.id = id;
        this.buildingName = buildingName;
        this.areaId = areaId;
        this.rentSen = rentSen;
        this.depositSen = depositSen;
        this.rooms = Collections.unmodifiableList(new ArrayList<>(rooms));
    }

    public UnitEvaluation withId(String value) {
        return new UnitEvaluation(value, buildingName, areaId, rentSen, depositSen, rooms);
    }

    UnitEvaluation withRooms(List<Room> value) {
        return new UnitEvaluation(id, buildingName, areaId, rentSen, depositSen, value);
    }

    /** The room this member picked, or null. */
    public Room roomOf(String uid) {
        for (Room room : rooms) {
            if (uid.equals(room.assignedUid)) { return room; }
        }
        return null;
    }
}
