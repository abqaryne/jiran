package com.jiran.app.data;

/**
 * E7.3: per-mode estimates from a Household's Unit to the student's faculty, for its members only. The server must check
 * the membership and find the area and the faculty itself, so the app sends only the Household ID. That endpoint is
 * Aaron's part and does not exist yet; the app uses {@link Unavailable} until it lands.
 */
public interface UnitCommuteGateway {
    void load(String householdId, RoomCommuteGateway.Callback callback);

    final class Unavailable implements UnitCommuteGateway {
        @Override public void load(String householdId, RoomCommuteGateway.Callback callback) { callback.unavailable(); }
    }
}
