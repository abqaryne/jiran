package com.jiran.app.data;

import com.jiran.app.domain.rooms.TransitRoute;
import java.util.HashMap;
import java.util.Map;

/**
 * E4.4: live {@link TransitRouteGateway} on {@code POST /transit-route} of the Worker, and for the student's own Unit
 * (E7.3) on {@code POST /commute/unit/transit-route}. Only IDs are sent.
 */
public final class WorkerTransitRouteGateway implements TransitRouteGateway {
    @Override
    public void load(String listingId, String roomId, Callback callback) {
        Map<String, Object> body = new HashMap<>();
        body.put("listingId", listingId);
        body.put("roomId", roomId);
        send("/transit-route", body, callback);
    }

    @Override
    public void loadForUnit(String householdId, Callback callback) {
        send("/commute/unit/transit-route", CommuteApi.unitBody(householdId), callback);
    }

    private static void send(String path, Map<String, Object> body, Callback callback) {
        WorkerApi.post(path, body, TransitRoute::from, new WorkerApi.Callback<TransitRoute>() {
            @Override
            public void success(TransitRoute value) {
                callback.success(value);
            }

            @Override
            public void failure(WorkerApi.Problem problem) {
                if (WorkerRoomCommuteGateway.canRetry(problem)) {
                    callback.failure();
                } else {
                    callback.unavailable();
                }
            }
        });
    }
}
