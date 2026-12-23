package com.jiran.app.data;

import java.util.List;

/** E5.3 checks that Security Rules cannot make, run inside the transaction that marks a Room occupied. */
public final class OccupancyChange {
    /** The Room was the last vacant one, so the listing closes with it. */
    public final boolean lastVacant;

    private OccupancyChange(boolean lastVacant) { this.lastVacant = lastVacant; }

    /** Null when the Room is gone or already occupied, or when the person already has a Room in this Unit. */
    public static OccupancyChange plan(List<RoomAllocation> rooms, String roomId, String occupantUid) {
        boolean found = false;
        int vacant = 0;
        for (RoomAllocation room : rooms) {
            if (!room.occupied) { vacant++; }
            if (room.id.equals(roomId)) {
                if (room.occupied) { return null; }
                found = true;
            } else if (occupantUid != null && occupantUid.equals(room.occupiedByUid)) {
                return null;
            }
        }
        return found ? new OccupancyChange(vacant == 1) : null;
    }
}
