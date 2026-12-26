package com.jiran.app.data;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Fictional one-way estimates. They are never real travel times and the commute card names the source as sample. */
public final class SampleCommutes {
    private SampleCommutes() { }

    public static CommuteSummary summary(int transitMinutes) {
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
        raw.put("options", Arrays.asList(option("walking", transitMinutes * 90, 0, 0),
                option("transit", transitMinutes * 60, 115, 300), option("e_hailing", transitMinutes * 30, 1300, 1100),
                driving));
        return CommuteSummary.from(raw);
    }

    private static Map<String, Object> option(String mode, int seconds, int fareSen, int grams) {
        Map<String, Object> option = new HashMap<>();
        option.put("mode", mode);
        option.put("status", "available");
        option.put("durationSeconds", seconds);
        option.put("distanceMetres", 4000);
        option.put("fareStatus", "known");
        option.put("perTripCostSen", fareSen);
        option.put("co2GramsPerTrip", grams);
        option.put("emissionSource", "Sample data, not real estimates");
        return option;
    }
}
