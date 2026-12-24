package com.jiran.app.data;

/**
 * E4.2: per-mode estimates from a Listing to the student's faculty. The server finds the faculty itself, so the app
 * sends no identity or location. The app uses {@link WorkerRoomCommuteGateway}; the emulator fixture is never shown as
 * a real estimate.
 */
public interface RoomCommuteGateway {
    interface Callback {
        void success(CommuteSummary summary);
        /** There is no estimate for this Listing; trying again does not help. */
        void unavailable();
        /** The request failed; trying again may help. */
        void failure();
    }

    void load(String listingId, String roomId, Callback callback);

    final class Unavailable implements RoomCommuteGateway {
        @Override public void load(String listingId, String roomId, Callback callback) { callback.unavailable(); }
    }
}
