package com.jiran.app.ui.gallery;

import android.os.Handler;
import android.os.Looper;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.data.RoomCommuteGateway;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Fictional estimates for the offline preview. The first load of the medium Room fails, to show Try again; the
 * closed Listing has no estimates.
 */
final class SampleRoomCommuteGateway implements RoomCommuteGateway {
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean failed;

    /** @param failOnce true in the gallery preview, to show Try again */
    SampleRoomCommuteGateway(boolean failOnce) { failed = !failOnce; }

    /** About 5 km/h. All numbers of this class are fixtures, labelled as sample data on screen. */
    static int walkingSeconds(int metres) { return metres * 18 / 25; }

    @Override public void load(String listingId, String roomId, Callback callback) {
        main.postDelayed(() -> {
            if (listingId.startsWith("sample-closed")) {
                callback.unavailable();
            } else if (roomId.equals("sample-medium") && !failed) {
                failed = true;
                callback.failure();
            } else {
                callback.success(summary(SampleRoomDetailsRepository.metres(listingId)));
            }
        }, 600);
    }

    private static CommuteSummary summary(int metres) {
        Map<String, Object> raw = new HashMap<>();
        raw.put("dataSource", "fixture");
        raw.put("scenarioId", "per-trip");
        raw.put("assumptionVersion", "fixture-v1");
        raw.put("isEstimate", true);
        raw.put("status", "ok");
        raw.put("selectedMode", "walking");
        raw.put("comparisonLimited", false);
        Map<String, Object> driving = new HashMap<>();
        driving.put("mode", "driving");
        driving.put("status", "unavailable");
        driving.put("reason", "vehicle_unavailable");
        raw.put("options", Arrays.asList(option("walking", metres, walkingSeconds(metres), 0, 0),
                option("transit", metres, 2040, 115, 300), option("e_hailing", metres, 1020, 1300, 1100), driving));
        return CommuteSummary.from(raw);
    }

    private static Map<String, Object> option(String mode, int metres, int seconds, int fareSen, int grams) {
        Map<String, Object> option = new HashMap<>();
        option.put("mode", mode);
        option.put("status", "available");
        option.put("durationSeconds", seconds);
        option.put("distanceMetres", metres);
        option.put("fareStatus", "known");
        option.put("perTripCostSen", fareSen);
        option.put("co2GramsPerTrip", grams);
        option.put("emissionSource", "Sample data, not real estimates");
        return option;
    }
}
