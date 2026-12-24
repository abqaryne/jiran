package com.jiran.app.data;

import com.jiran.app.domain.rooms.TransitRoute;

/**
 * E4.4: the step-by-step public transport trip of one Room, leaving now. The server ({@code POST /transit-route},
 * Aaron's part) finds the faculty itself, so the app sends no identity or location. The app uses
 * {@link WorkerTransitRouteGateway}.
 */
public interface TransitRouteGateway {
    interface Callback {
        /** The answer may also be "no trip" ({@link TransitRoute#available()} is false). */
        void success(TransitRoute route);
        void unavailable();
        /** The request failed; trying again may help. */
        void failure();
    }

    void load(String listingId, String roomId, Callback callback);

    /** E7.3: the same trip from the Unit of a Household the student is a member of. */
    default void loadForUnit(String householdId, Callback callback) { callback.unavailable(); }

    final class Unavailable implements TransitRouteGateway {
        @Override public void load(String listingId, String roomId, Callback callback) { callback.unavailable(); }
    }
}
