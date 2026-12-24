package com.jiran.app.data;

import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.List;
import java.util.Map;

/**
 * E3.2 / E3.4 bridge: resolves the one-way commute from candidate Listings to the student's saved faculty
 * without requiring a timetable or campus-day count.
 * All callbacks arrive on the main thread.
 */
public interface CommuteLookup {

    enum Problem { UNAVAILABLE, NETWORK }

    /** One-way estimate for the selected mode, from the approximate Listing location. */
    final class Estimate {
        /** walking, transit, e_hailing or driving. */
        public final String mode;
        public final int minutes;
        public final int distanceMetres;
        /** One-way fare in sen, or null when it is unknown. */
        public final Long perTripCostSen;

        public Estimate(String mode, int minutes, int distanceMetres, Long perTripCostSen) {
            this.mode = mode;
            this.minutes = minutes;
            this.distanceMetres = distanceMetres;
            this.perTripCostSen = perTripCostSen;
        }
    }

    interface Callback {
        /** @param estimates by listingId; a Listing without a route is missing from the map. */
        void success(Map<String, Estimate> estimates);

        void failure(Problem problem);
    }

    void estimateOneWay(List<VacantRoomCard> rooms, String faculty, Callback callback);
}
