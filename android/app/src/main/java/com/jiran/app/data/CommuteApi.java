package com.jiran.app.data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;

/**
 * The read-only commute routes of the Worker. The server takes the faculty from the caller's profile and the origin
 * from the Listing, so only IDs are sent.
 */
final class CommuteApi {
    /** E4.2: every commute mode for one Room, with its one-way time, distance, fare and CO₂. */
    void options(String listingId, String roomId, WorkerApi.Callback<CommuteSummary> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("listingId", listingId);
        body.put("roomId", roomId);
        WorkerApi.post("/commute", body, CommuteSummary::from, callback);
    }

    /** E3.4: the selected mode for at most {@link CommuteCards#MAX_LISTINGS} Listings. */
    void cards(List<String> listingIds, WorkerApi.Callback<Map<String, CommuteLookup.Estimate>> callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("listingIds", new JSONArray(listingIds));
        WorkerApi.post("/commute/cards", body, CommuteCards::from, callback);
    }
}
