package com.jiran.app.data;

/**
 * E7.3: per-mode estimates from a Household's Unit to the student's faculty, for its members only. The server checks
 * the membership and finds the place and the faculty itself, so the app sends only the Household ID. The app uses
 * {@link WorkerUnitCommuteGateway}.
 */
public interface UnitCommuteGateway {
    void load(String householdId, RoomCommuteGateway.Callback callback);

    final class Unavailable implements UnitCommuteGateway {
        @Override public void load(String householdId, RoomCommuteGateway.Callback callback) { callback.unavailable(); }
    }
}
