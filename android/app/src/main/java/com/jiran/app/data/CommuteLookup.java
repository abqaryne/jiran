package com.jiran.app.data;

import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.List;
import java.util.Map;

/**
 * E3.2 / E3.3 bridge: resolves one-way travel time (in minutes) from candidate Listings
 * to the student's saved faculty without requiring a timetable or campus-day count.
 * All callbacks arrive on the main thread.
 */
public interface CommuteLookup {

    enum Problem { UNAVAILABLE, NETWORK }

    interface Callback {
        /** @param listingMinutes map of listingId to estimated one-way travel time in minutes. */
        void success(Map<String, Integer> listingMinutes);

        void failure(Problem problem);
    }

    void estimateOneWayMinutes(List<VacantRoomCard> rooms, String faculty, Callback callback);
}
