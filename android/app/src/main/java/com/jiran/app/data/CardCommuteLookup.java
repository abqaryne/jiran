package com.jiran.app.data;

import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Default {@link CommuteLookup} adapter until Aaron's production E3.3/E3.4 commute endpoint
 * is deployed to Android. Reads any commute duration already attached to a {@link VacantRoomCard},
 * and reports {@link Problem#UNAVAILABLE} rather than inventing travel times when none are present.
 */
public final class CardCommuteLookup implements CommuteLookup {

    @Override
    public void estimateOneWayMinutes(List<VacantRoomCard> rooms, String faculty, Callback callback) {
        if (faculty == null || faculty.trim().isEmpty()) {
            callback.failure(Problem.UNAVAILABLE);
            return;
        }
        Map<String, Integer> durations = new HashMap<>();
        if (rooms != null) {
            for (VacantRoomCard room : rooms) {
                if (room.commuteDurationMin != null && room.commuteDurationMin >= 0) {
                    durations.put(room.listingId, room.commuteDurationMin);
                }
            }
        }
        if (durations.isEmpty() && rooms != null && !rooms.isEmpty()) {
            callback.failure(Problem.UNAVAILABLE);
            return;
        }
        callback.success(durations);
    }
}
