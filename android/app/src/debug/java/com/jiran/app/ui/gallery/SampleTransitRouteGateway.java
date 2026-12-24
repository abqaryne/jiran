package com.jiran.app.ui.gallery;

import android.os.Handler;
import android.os.Looper;
import com.jiran.app.data.TransitRouteGateway;
import com.jiran.app.domain.rooms.TransitRoute;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A fictional trip in the format of {@code POST /transit-route}. Lines, stops, times and points are made up; the time
 * and fare equal the public transport row of {@link SampleRoomCommuteGateway}. The closed Listing has no trip.
 */
final class SampleTransitRouteGateway implements TransitRouteGateway {
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public void load(String listingId, String roomId, Callback callback) {
        Map<String, Object> raw = trip(Instant.now(), !listingId.startsWith("sample-closed"));
        main.postDelayed(() -> callback.success(TransitRoute.from(raw)), 600);
    }

    @Override public void loadForUnit(String householdId, Callback callback) { load(householdId, "", callback); }

    static Map<String, Object> trip(Instant leave, boolean available) {
        Map<String, Object> raw = new HashMap<>();
        raw.put("dataSource", "fixture");
        raw.put("isEstimate", true);
        raw.put("originPrecision", "area_center");
        raw.put("departTime", leave.toString());
        raw.put("origin", point(null, 3.108, 101.664));
        raw.put("destination", point(null, 3.128, 101.650));
        if (!available) {
            raw.put("status", "unavailable");
            raw.put("reason", "missing_schedule");
            raw.put("steps", Collections.emptyList());
            return raw;
        }
        raw.put("status", "available");
        raw.put("arriveTime", leave.plusSeconds(2040).toString());
        raw.put("durationSeconds", 2040);
        raw.put("distanceMetres", 3900);
        raw.put("fareStatus", "known");
        raw.put("perTripCostSen", 115);
        raw.put("transferCount", 1);
        raw.put("costSource", "Sample data, not real estimates");
        raw.put("routeSource", "Sample data, not real estimates");
        raw.put("warnings", Collections.emptyList());
        Map<String, Object> rail = ride("rail", "Sample Line", leave.plusSeconds(480), 480, 180, 1900, Arrays.asList(
                point("Sample Station A", 3.111, 101.665), point("Sample Station B", 3.116, 101.662),
                point("Sample Station C", 3.120, 101.660)));
        Map<String, Object> shuttle = ride("shuttle", "Sample Loop", leave.plusSeconds(1320), 480, 240, 1300,
                Arrays.asList(point("Sample Stop D", 3.121, 101.659), point("Sample Stop E", 3.125, 101.655),
                        point("Sample Stop F", 3.127, 101.651)));
        raw.put("steps", Arrays.asList(walk(null, "Sample Station A", 300, 350), rail,
                walk("Sample Station C", "Sample Stop D", 120, 150), shuttle, walk("Sample Stop F", null, 240, 200)));
        return raw;
    }

    private static Map<String, Object> walk(String from, String to, int seconds, int metres) {
        Map<String, Object> step = new HashMap<>();
        step.put("type", "walk");
        step.put("from", from);
        step.put("to", to);
        step.put("durationSeconds", seconds);
        step.put("distanceMetres", metres);
        return step;
    }

    private static Map<String, Object> ride(String type, String line, Instant leave, int seconds, int wait, int metres,
            List<Map<String, Object>> stops) {
        Map<String, Object> step = walk((String) stops.get(0).get("name"),
                (String) stops.get(stops.size() - 1).get("name"), seconds, metres);
        step.put("type", type);
        step.put("line", line);
        step.put("departTime", leave.toString());
        step.put("arriveTime", leave.plusSeconds(seconds).toString());
        step.put("waitSeconds", wait);
        step.put("isEstimated", false);
        step.put("stops", stops);
        return step;
    }

    private static Map<String, Object> point(String name, double latitude, double longitude) {
        Map<String, Object> point = new HashMap<>();
        if (name != null) { point.put("name", name); }
        point.put("latitude", latitude);
        point.put("longitude", longitude);
        return point;
    }
}
