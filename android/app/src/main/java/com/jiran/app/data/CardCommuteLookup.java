package com.jiran.app.data;

import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline {@link CommuteLookup}; the app uses {@link WorkerCommuteLookup}. Reads any walking estimate already attached to a {@link VacantRoomCard},
 * and reports {@link Problem#UNAVAILABLE} rather than inventing travel times when none are present.
 */
public final class CardCommuteLookup implements CommuteLookup {

    @Override
    public void estimateOneWay(List<VacantRoomCard> rooms, String faculty, Callback callback) {
        if (faculty == null || faculty.trim().isEmpty()) {
            callback.failure(Problem.UNAVAILABLE);
            return;
        }
        Map<String, Estimate> durations = new HashMap<>();
        if (rooms != null) {
            for (VacantRoomCard room : rooms) {
                if (room.hasCommuteEstimate()) {
                    durations.put(room.listingId, new Estimate("walking", room.commuteDurationMin,
                            room.commuteDistanceMeters, 0L));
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
